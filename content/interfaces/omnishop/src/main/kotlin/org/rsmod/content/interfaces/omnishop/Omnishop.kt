package org.rsmod.content.interfaces.omnishop

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.dbcol.DbHelper
import dev.openrune.types.enums.enum
import org.rsmod.api.player.ironman.isUltimateIronman
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player

internal var Player.omnishopSelectedId by intVarp("varp.omnishop_selected_id")
internal var Player.omnishopSelectedSideId by intVarp("varp.omnishop_selected_side_id")
internal var Player.omnishopLastShop by intVarp("varp.omnishop_lastshop")

/** Opens the data-driven omnishop interface for the `dbrow.<shop>` row of `omnishop_shop_data`. */
public fun ProtectedAccess.openOmnishop(shopRow: String) {
    val row = shopRow.asRSCM(RSCMType.DBROW)
    player.omnishopSelectedSideId = -1
    player.omnishopSelectedId = -1
    ifOpenMainSidePair(main = "interface.omnishop_main", side = "interface.omnishop_side")
    player.omnishopLastShop = row
    runClientScript("clientscript.[clientscript,omnishop_main_init]".asRSCM(RSCMType.CLIENTSCRIPT), row, -1, -1)
    runClientScript("clientscript.[clientscript,omnishop_side_init]".asRSCM(RSCMType.CLIENTSCRIPT), row)
    ifSetEvents(
        "component.omnishop_main:list",
        0..LIST_SLOTS,
        IfEvent.Op1,
        IfEvent.Op2,
        IfEvent.Op3,
        IfEvent.Op4,
        IfEvent.Op5,
        IfEvent.Op6,
        IfEvent.Op10,
    )
    ifSetEvents(
        "component.omnishop_side:items",
        0..SIDE_SLOTS,
        IfEvent.Op1,
        IfEvent.Op2,
        IfEvent.Op3,
        IfEvent.Op4,
        IfEvent.Op5,
        IfEvent.Op6,
        IfEvent.Op10,
        IfEvent.Depth1,
        IfEvent.DragTarget,
    )
    ifSetEvents("component.omnishop_side:info_layer", 0..0, IfEvent.Op1)
    ifSetEvents("component.omnishop_main:trigger_buy", -1..-1, IfEvent.ScriptTrigger)
    ifSetEvents("component.omnishop_main:trigger_examine", -1..-1, IfEvent.ScriptTrigger)
    ifSetEvents("component.omnishop_main:trigger_request_info", -1..-1, IfEvent.ScriptTrigger)
    ifSetEvents("component.omnishop_main:dropdown_content", 0..DROPDOWN_SLOTS, IfEvent.Op1)
}

/**
 * Reads omnishop rows straight from the raw column values: several stock columns are typed
 * `namedobj` in the cache, which the generated table classes reject as a literal mismatch.
 */
internal class RawDbRow(val id: Int) {
    private val helper = DbHelper.row(id)

    fun ints(column: String): List<Int> {
        val values = runCatching { helper.getColumn(column).column.values }.getOrNull()
            ?: ServerCacheManager.getDbtable(helper.tableId)
                ?.columns?.get(column.asRSCM() and 0xFFFF)?.values
        return values?.map { (it as Number).toInt() } ?: emptyList()
    }

    fun int(column: String): Int? = ints(column).firstOrNull()

    fun bool(column: String): Boolean? = int(column)?.let { it == 1 }
}

internal class OmnishopCurrency(val row: Int) {
    private val raw = RawDbRow(row)

    val variable: String? = OmnishopVarCurrencies.of(row)

    val objs: List<ItemServerType>
        get() = raw.ints(CURRENCY_OBJ).mapNotNull { ServerCacheManager.getItem(it) }

    val pluralName: String
        get() = runCatching { DbHelper.row(row).getColumn(CURRENCY_PLURAL).column.values }
            .getOrNull()
            ?.firstOrNull() as? String ?: "currency"
}

internal class OmnishopStock(private val shop: RawDbRow, private val stock: RawDbRow, val row: Int) {
    val obj: ItemServerType =
        ServerCacheManager.getItem(stock.int(STOCK_OBJ) ?: -1) ?: error("Omnishop stock has no obj")

    val row: Int
        get() = stock.id

    val multiplier: Int
        get() = stock.int(STOCK_MULTIPLIER)?.takeIf { it > 0 } ?: 1

    val zeroMultiplier: Boolean
        get() = stock.int(STOCK_MULTIPLIER) == 0

    val purchaseCap: Int?
        get() {
            val restricted = stock.int(STOCK_RESTRICTED) ?: 0
            val category = stock.int(STOCK_RESTRICTED_CATEGORY) ?: 0
            val maxPurchase = stock.int(STOCK_MAX_PURCHASE) ?: 0
            val cap = when {
                restricted != 0 -> if (category != 0 && category < restricted) category else restricted
                category != 0 -> category
                else -> maxPurchase
            }
            return cap.takeIf { it > 0 }
        }

    val buyable: Boolean
        get() = stock.bool(STOCK_BUYABLE) ?: true

    fun restrictedFor(player: Player): Boolean =
        when (stock.int(STOCK_RESTRICTED_UIM) ?: 0) {
            UIM_ONLY_HIDDEN -> player.isUltimateIronman
            UIM_ONLY_SHOWN -> !player.isUltimateIronman
            else -> false
        }

    val sellable: Boolean
        get() = stock.bool(STOCK_SELLABLE) ?: false

    val soldNoted: Boolean
        get() = stock.bool(STOCK_SOLD_NOTED) ?: false

    fun buyQuantity(option: Int): Int? {
        if ((1..4).none { shop.int("dbcol.omnishop_shop_data:omnishop_buy_q$it") == option }) return null
        return enum<Int, Int>("omnishop_buy_quantities")[option]?.takeIf { it > 0 }
    }

    fun buyCosts(): List<Pair<OmnishopCurrency, Long>> =
        costs(stock.int(STOCK_MOD_BUY)?.takeUnless { it == Int.MIN_VALUE }
            ?: shop.int(SHOP_MOD_BUY) ?: DEFAULT_MOD, minimum = 1)

    fun sellCosts(): List<Pair<OmnishopCurrency, Long>> =
        costs(stock.int(STOCK_MOD_SELL)?.takeUnless { it == Int.MIN_VALUE }
            ?: shop.int(SHOP_MOD_SELL) ?: DEFAULT_SELL_MOD, minimum = 0)

    private fun costs(mod: Int, minimum: Int): List<Pair<OmnishopCurrency, Long>> {
        val values = stock.ints(STOCK_COST)
        check(values.size % 2 == 0 && mod >= 0)
        return values.chunked(2).groupBy({ it[0] }, { base ->
            check(base[1] >= 0)
            val scaled = base[1].toLong() * mod.coerceAtLeast(MIN_MOD) / DEFAULT_MOD
            if (base[1] == 0) 0L else scaled.coerceAtLeast(minimum.toLong())
        }).map { (currency, prices) -> OmnishopCurrency(currency) to prices.sum() }
    }

    fun description(): String {
        val param = ServerCacheManager.getParam("param.omnishop_item_info")
        val text = param?.let { obj.paramOrNull<String>(it) }
        // An obj with other params returns the param's empty default instead of null.
        return if (text.isNullOrEmpty()) obj.examine else text
    }

    companion object {
        fun find(shopRow: Int, index: Int): OmnishopStock? {
            val shop = runCatching { RawDbRow(shopRow) }.getOrNull() ?: return null
            val stockRow = shop.ints(SHOP_STOCK).getOrNull(index) ?: return null
            return runCatching { OmnishopStock(shop, RawDbRow(stockRow), stockRow) }.getOrNull()
        }

        fun all(shopRow: Int): List<OmnishopStock> {
            val shop = runCatching { RawDbRow(shopRow) }.getOrNull() ?: return emptyList()
            return shop.ints(SHOP_STOCK).mapNotNull { runCatching { OmnishopStock(shop, RawDbRow(it), it) }.getOrNull() }
        }
    }
}

private const val LIST_SLOTS = 288
private const val SIDE_SLOTS = 28
private const val DROPDOWN_SLOTS = 8
private const val DEFAULT_MOD = 1000
private const val DEFAULT_SELL_MOD = 400
private const val MIN_MOD = 100

private const val SHOP_STOCK = "dbcol.omnishop_shop_data:omnishop_shop_stock"
private const val SHOP_MOD_BUY = "dbcol.omnishop_shop_data:omnishop_shop_cost_mod_buy"
private const val SHOP_MOD_SELL = "dbcol.omnishop_shop_data:omnishop_shop_cost_mod_sell"
private const val STOCK_OBJ = "dbcol.omnishop_stock_data:omnishop_stock_obj"
private const val STOCK_COST = "dbcol.omnishop_stock_data:omnishop_stock_cost"
private const val STOCK_MOD_BUY = "dbcol.omnishop_stock_data:omnishop_stock_cost_mod_buy"
private const val STOCK_MOD_SELL = "dbcol.omnishop_stock_data:omnishop_stock_cost_mod_sell"
private const val STOCK_MULTIPLIER = "dbcol.omnishop_stock_data:omnishop_stock_transaction_multiplier"
private const val STOCK_RESTRICTED = "dbcol.omnishop_stock_data:omnishop_stock_restricted"
private const val STOCK_RESTRICTED_CATEGORY =
    "dbcol.omnishop_stock_data:omnishop_stock_restricted_category"
private const val STOCK_MAX_PURCHASE = "dbcol.omnishop_stock_data:omnishop_stock_max_purchase"
private const val STOCK_RESTRICTED_UIM = "dbcol.omnishop_stock_data:omnishop_stock_restricted_uim"
private const val UIM_ONLY_HIDDEN = 1
private const val UIM_ONLY_SHOWN = 2
private const val STOCK_BUYABLE = "dbcol.omnishop_stock_data:omnishop_stock_buyable"
private const val STOCK_SELLABLE = "dbcol.omnishop_stock_data:omnishop_stock_sellable"
private const val STOCK_SOLD_NOTED = "dbcol.omnishop_stock_data:omnishop_stock_sold_noted"
private const val CURRENCY_OBJ = "dbcol.omnishop_currency_data:omnishop_currency_obj"
private const val CURRENCY_PLURAL = "dbcol.omnishop_currency_data:omnishop_currency_name_plural"
