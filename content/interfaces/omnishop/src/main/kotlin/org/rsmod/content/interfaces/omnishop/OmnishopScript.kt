package org.rsmod.content.interfaces.omnishop

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.IfScriptArgs
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfScriptTrigger
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class OmnishopScript @Inject constructor(
    private val hooks: Set<@JvmSuppressWildcards OmnishopBuyHook>,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onIfClose("interface.omnishop_main") { player.omnishopLastShop = -1 }
        onIfScriptTrigger<InfoArgs>("component.omnishop_main:trigger_request_info") {
            sendInfo(it.shop, it.index)
        }
        onIfScriptTrigger<BuyArgs>("component.omnishop_main:trigger_buy") {
            val handler = OmnishopStockHandlers[it.shop]
            if (handler != null) buyHandled(handler, it.shop, it.index) else buy(it.shop, it.index, it.option)
        }
        onIfScriptTrigger<ExamineArgs>("component.omnishop_main:trigger_examine") {
            val obj = ServerCacheManager.getItem(it.obj) ?: return@onIfScriptTrigger
            mes(obj.examine)
        }
        onIfModalButton("component.omnishop_side:items") { button ->
            val obj = button.obj ?: return@onIfModalButton
            when (button.op) {
                IfButtonOp.Op2 -> sell(obj, 1)
                IfButtonOp.Op3 -> sell(obj, 5)
                IfButtonOp.Op4 -> sell(obj, 10)
                IfButtonOp.Op5 -> sell(obj, 50)
                IfButtonOp.Op10 -> mes(obj.examine)
                else -> Unit
            }
        }
    }

    internal fun ProtectedAccess.sendInfo(shop: Int, index: Int) {
        if (shop != player.omnishopLastShop) return
        val stock = OmnishopStock.find(shop, index) ?: return
        // The client redraws and asks again whenever it receives this, even if it did not change.
        if (player.omnishopSelectedId != index) {
            player.omnishopSelectedId = index
        }
        val text = OmnishopStockHandlers[shop]?.describe(this, stock.row) ?: stock.description()
        runClientScript(INFO_UPDATE.asRSCM(RSCMType.CLIENTSCRIPT), shop, -1, index, text, 1, 0, 1)
    }

    /** A purchase from a shop whose [handler] delivers the stock: one at a time, paid, then handed over. */
    private suspend fun ProtectedAccess.buyHandled(handler: OmnishopStockHandler, shop: Int, index: Int) {
        if (shop != player.omnishopLastShop) return
        val stock = OmnishopStock.find(shop, index) ?: return
        if (!stock.buyable || !handler.canBuy(this, stock.row)) return
        val costs = stock.buyCosts()
        val payments = costs.map { (currency, price) -> OmnishopPayment(currency.objs, price) }
        for ((costIndex, payment) in payments.withIndex()) {
            if (payment.balance(player) < payment.price) {
                mes(handler.cannotAfford(stock.row) ?: "You don't have enough ${costs[costIndex].first.pluralName}.")
                return
            }
        }
        if (!payOmnishopCosts(player, payments)) return
        handler.deliver(this, stock.row)
    }

    internal fun ProtectedAccess.buy(shop: Int, index: Int, option: Int) {
        if (shop != player.omnishopLastShop) return
        val stock = OmnishopStock.find(shop, index) ?: return
        if (!stock.buyable || stock.restrictedFor(player)) return
        val requested = stock.buyQuantity(option) ?: return
        if (requested > (stock.purchaseCap ?: Int.MAX_VALUE)) return
        for (hook in hooks) {
            val denial = hook.denial(player, stock.row)
            if (denial != null) {
                mes(denial)
                return
            }
        }
        val costs = stock.buyCosts()
        val varPayments = costs.mapNotNull { (currency, price) ->
            currency.variable?.let { OmnishopVarPayment(it, price) }
        }
        val payments = costs.filter { it.first.variable == null }.map { (currency, price) ->
            OmnishopPayment(currency.objs, price)
        }
        for ((currency, price) in costs) {
            val balance = currency.variable
                ?.let { OmnishopVarPayment(it, price).balance(player) }
                ?: OmnishopPayment(currency.objs, price).balance(player)
            if (balance < price) {
                mes("You don't have enough ${currency.pluralName}.")
                return
            }
        }
        val replaced = stock.zeroMultiplier && hooks.any { it.replacesObj(stock.row) }
        val quantity = buyOmnishopStock(player, payments, stock.obj.takeUnless { replaced },
            stock.multiplier, requested, cert = stock.soldNoted, varPayments = varPayments)
        if (quantity == 0) {
            mes("You don't have enough inventory space.")
            return
        }
        hooks.forEach { it.purchased(player, shop, stock.row, stock.obj.id, quantity) }
        redraw()
    }

    internal fun ProtectedAccess.sell(obj: ItemServerType, requested: Int) {
        val shop = player.omnishopLastShop
        val stock = OmnishopStock.all(shop).firstOrNull { it.obj.id == obj.id }
        if (stock == null || !stock.sellable) {
            mes("You can't sell this item to this shop.")
            return
        }
        val quantity = minOf(requested, inv.count(obj.internalName))
        if (quantity == 0) return
        val costs = stock.sellCosts()
        if (costs.any { (currency, price) ->
                currency.variable == null && currency.objs.isEmpty() || price * quantity > Int.MAX_VALUE
            }
        ) return
        val credits = costs.mapNotNull { (currency, price) ->
            currency.variable?.let { OmnishopVarPayment(it, price) }
        }
        if (credits.any { it.price > 0 && !it.canCredit(player, quantity) }) return
        val result = player.invTransaction(inv, autoCommit = false) {
            val inventory = select(inv)
            delete(inventory, obj.id, quantity)
            for ((currency, price) in costs) {
                if (price > 0 && currency.variable == null) {
                    add(inventory, currency.objs.first().id, (price * quantity).toInt())
                }
            }
        }
        if (result.failure) {
            mes("You don't have enough inventory space.")
            return
        }
        result.commitAll()
        credits.forEach { if (it.price > 0) it.credit(player, quantity) }
        redraw()
    }

    private fun ProtectedAccess.redraw() {
        val redraw = "varp.omnishop_redraw"
        VarPlayerIntMapSetter.set(player, redraw, player.vars[redraw] xor 1)
    }

    internal data class InfoArgs(val shop: Int, val index: Int) : IfScriptArgs

    internal data class BuyArgs(val shop: Int, val index: Int, val option: Int) : IfScriptArgs

    internal data class ExamineArgs(val obj: Int) : IfScriptArgs

    private companion object {
        const val INFO_UPDATE = "clientscript.omnishop_info_update"
    }
}
