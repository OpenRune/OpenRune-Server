package org.rsmod.api.shops

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.InvScope
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import org.rsmod.api.player.output.ClientScripts.interfaceInvInit
import org.rsmod.api.player.output.ClientScripts.shopMainInit
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.player.ui.ifOpenMainSidePair
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.shops.config.ShopParams
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.shop.Shop

private val STANDARD_ITEM_EVENTS =
    arrayOf(IfEvent.Op1, IfEvent.Op2, IfEvent.Op3, IfEvent.Op4, IfEvent.Op5, IfEvent.Op6, IfEvent.Op10)

public class Shops @Inject constructor(private val eventBus: EventBus) {
    public val globalInvs: MutableMap<String, Inventory> = mutableMapOf()

    public fun open(
        player: Player,
        activeNpc: Npc,
        currency: String = "currency.standard_gp",
        type: NpcServerType = activeNpc.type,
    ) {
        val inventoryID = type.paramOrNull(ShopParams.shop_invetnory) ?: return
        val title =
            type.paramOrNull(ShopParams.shop_name)
                ?: ServerCacheManager.getInventory(inventoryID)?.name?.ifEmpty { null }
                ?: "${activeNpc.name} Shop"

        open(
            player = player,
            activeNpc = activeNpc,
            title = title,
            shopInv = RSCM.getReverseMapping(RSCMType.INV, inventoryID),
            currency = currency,
            type = type,
        )
    }

    public fun open(
        player: Player,
        activeNpc: Npc,
        title: String,
        shopInv: String,
        currency: String = "currency.standard_gp",
        type: NpcServerType = activeNpc.type,
    ) {
        val stock = SkillcapeShops.stockFor(player, shopInv)
        val inv = ServerCacheManager.getInventory(stock)?.takeIf { it.sellMultiplier > 0 }
        val buy = type.paramOrNull(ShopParams.shop_buy_percentage) ?: inv?.buyMultiplier
        val sell = type.paramOrNull(ShopParams.shop_sell_percentage) ?: inv?.sellMultiplier
        val change = type.paramOrNull(ShopParams.shop_change_percentage) ?: inv?.delta
        open(
            player = player,
            title = title,
            shopInv = stock,
            buyPercentage = (buy ?: type.param(ShopParams.shop_buy_percentage)) / 10.0,
            sellPercentage = (sell ?: type.param(ShopParams.shop_sell_percentage)) / 10.0,
            changePercentage = (change ?: type.param(ShopParams.shop_change_percentage)) / 10.0,
            currency = currency,
        )
    }

    public fun open(
        player: Player,
        title: String,
        shopInv: String,
        buyPercentage: Double,
        sellPercentage: Double,
        changePercentage: Double,
        currency: String = "currency.standard_gp",
        refundable: Set<String> = emptySet(),
        refusalMessages: Map<String, String> = emptyMap(),
        itemEvents: Array<out IfEvent> = STANDARD_ITEM_EVENTS,
    ) {
        val inv = shopInv.toInventory(player)
        open(
            player = player,
            title = title,
            shopInv = inv,
            sideInv = player.inv,
            currency = currency,
            buyPercentage = buyPercentage,
            sellPercentage = sellPercentage,
            changePercentage = changePercentage,
            refundable = refundable,
            refusalMessages = refusalMessages,
            itemEvents = itemEvents,
        )
    }

    public fun open(
        player: Player,
        title: String,
        shopInv: Inventory,
        sideInv: Inventory,
        currency: String = "currency.standard_gp",
        buyPercentage: Double,
        sellPercentage: Double,
        changePercentage: Double,
        refundable: Set<String> = emptySet(),
        refusalMessages: Map<String, String> = emptyMap(),
        itemEvents: Array<out IfEvent> = STANDARD_ITEM_EVENTS,
    ) {
        val refundableIds = refundable.mapTo(mutableSetOf()) { it.asRSCM(RSCMType.OBJ) }
        val refusalIds = refusalMessages.entries.associate { it.key.asRSCM(RSCMType.OBJ) to it.value }
        player.openedShop =
            Shop(
                shopInv,
                currency,
                buyPercentage,
                sellPercentage,
                changePercentage,
                refundable = refundableIds,
                refusalMessages = refusalIds,
            )
        VarPlayerIntMapSetter.set(player, "varbit.shop_quantity", 0)

        player.startInvTransmit(shopInv)
        player.startInvTransmit(sideInv)
        player.ifOpenMainSidePair(
            main = "interface.shopmain",
            side = "interface.shopside",
            colour = -1,
            transparency = -1,
            eventBus = eventBus,
        )
        shopMainInit(player, shopInv.type, title)
        player.ifSetEvents(
            "component.shopmain:items",
            1..shopInv.size,
            *itemEvents,
        )

        player.initShopSideInv(sideInv)
    }

    private fun String.toInventory(observer: Player): Inventory {
        val unpacked = ServerCacheManager.getInventory(this) ?: error("Error getting inv")
        return if (unpacked.scope == InvScope.Shared) {
            sharedInv()
        } else {
            privateInv(observer)
        }
    }

    private fun String.sharedInv(): Inventory =
        globalInvs.getOrPut(this) { createSharedInv() }

    private fun String.createSharedInv(): Inventory {
        val unpacked = ServerCacheManager.getInventory(this) ?: error("Error getting inv")
        check(unpacked.scope == InvScope.Shared) {
            "`shopInv` must have shared scope. (shopInv=$unpacked)"
        }
        return Inventory.create(this)
    }

    private fun String.privateInv(player: Player): Inventory {
        val unpacked = ServerCacheManager.getInventory(this) ?: error("Error getting inv")
        check(unpacked.scope != InvScope.Shared) {
            "`shopInv` must not have shared scope. (shopInv=$unpacked)"
        }
        return player.invMap.getOrPut(this)
    }
}

internal fun Player.initShopSideInv(sideInv: Inventory) {
    val selectedOp =
        when (vars["varbit.shop_quantity"]) {
            1 -> "Sell 1"
            2 -> "Sell 5"
            3 -> "Sell 10"
            4 -> "Sell 50"
            else -> null
        }
    if (selectedOp == null) {
        interfaceInvInit(
            player = this,
            inv = sideInv,
            target = "component.shopside:items",
            objRowCount = 4,
            objColCount = 7,
            op1 = "Value<col=ff9040>",
            op2 = "Sell 1<col=ff9040>",
            op3 = "Sell 5<col=ff9040>",
            op4 = "Sell 10<col=ff9040>",
            op5 = "Sell 50<col=ff9040>",
        )
        ifSetEvents(
            "component.shopside:items",
            0 until sideInv.size,
            IfEvent.Op1,
            IfEvent.Op2,
            IfEvent.Op3,
            IfEvent.Op4,
            IfEvent.Op5,
            IfEvent.Op10,
        )
        return
    }
    runClientScript(
        "clientscript.[clientscript,interface_inv_init_big]".asRSCM(RSCMType.CLIENTSCRIPT),
        "component.shopside:items".asRSCM(RSCMType.COMPONENT),
        sideInv.type.id,
        4,
        7,
        0,
        -1,
        "$selectedOp<col=ff9040>",
        "Sell 1<col=ff9040>",
        "Sell 5<col=ff9040>",
        "Sell 10<col=ff9040>",
        "Sell 50<col=ff9040>",
        "Value<col=ff9040>",
        "",
        "",
        "",
    )
    ifSetEvents(
        "component.shopside:items",
        0 until sideInv.size,
        IfEvent.Op1,
        IfEvent.Op2,
        IfEvent.Op3,
        IfEvent.Op4,
        IfEvent.Op5,
        IfEvent.Op6,
        IfEvent.Op10,
    )
}
