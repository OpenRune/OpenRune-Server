package org.rsmod.content.interfaces.trade

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.account.AccountManager
import org.rsmod.api.analytics.TradeCompletedEvent
import org.rsmod.api.config.constants
import org.rsmod.api.invtx.invMoveAll
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.invtx.transfer
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.ironman.IronmanRestrictions
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.ClientScripts.interfaceInvInit
import org.rsmod.api.player.output.GameMessage
import org.rsmod.api.player.output.UpdateInventory
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.objExamine
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.clearPendingAction
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.player.ui.ifCloseModal
import org.rsmod.api.player.ui.ifOpenMainModal
import org.rsmod.api.player.ui.ifOpenMainSidePair
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.ui.ifSetText
import org.rsmod.api.script.advanced.onOpPlayer4
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.game.type.untransform
import org.rsmod.objtx.TransactionResultList
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TradeScript
@Inject
constructor(
    private val eventBus: EventBus,
    private val playerList: PlayerList,
    private val marketPrices: MarketPrices,
    private val accountManager: AccountManager,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogin { player.returnOffer() }
        onOpPlayer4 { requestTrade(it.target) }

        onIfModalButton("component.tradeside:side_layer") { moveObj(inv, player.tradeOffer, it.comsub, it.op) }
        onIfModalButton("component.trademain:your_offer") { moveObj(player.tradeOffer, inv, it.comsub, it.op) }
        onIfModalButton("component.trademain:other_offer") { examinePartnerOffer(it.comsub) }
        onIfModalButton("component.trademain:accept") { player.acceptOffer() }
        onIfModalButton("component.trademain:decline") { ifClose() }
        onIfModalButton("component.tradeconfirm:trade2accept") { player.acceptConfirm() }
        onIfModalButton("component.tradeconfirm:trade2decline") { ifClose() }

        onIfClose("interface.trademain") { player.cancelTrade(TradeStage.Offer) }
        onIfClose("interface.tradeconfirm") { player.cancelTrade(TradeStage.Confirm) }

        onPlayerSoftTimer(ACCEPT_DELAY_TIMER) { player.countDownAcceptDelay() }
    }

    private fun ProtectedAccess.requestTrade(target: Player) {
        if (IronmanRestrictions.blockTrade(player, target)) {
            return
        }
        if (player.worldType != target.worldType) {
            mes("Other player is playing a different game mode.")
            return
        }
        if (player.tradeStage == TradeStage.None) {
            player.returnOffer()
            if (!player.tradeOffer.isEmpty()) {
                return
            }
        }
        if (accountManager.isSaverRejectingExchanges()) {
            mes(TRADING_UNAVAILABLE)
            return
        }
        if (target.isAccessProtected) {
            mes("Other player is busy at the moment.")
            return
        }
        if (target.tradeRequest == player.uid) {
            target.clearPendingAction(eventBus)
            target.abortRoute()
            target.returnOffer()
            if (!target.tradeOffer.isEmpty()) {
                mes("Other player doesn't have enough inventory space for this trade.")
                return
            }
            player.openOffer(target)
            target.openOffer(player)
            return
        }
        player.tradeRequest = target.uid
        mes("Sending trade offer...", ChatType.TradeSent)
        GameMessage.requestMes(
            player = target,
            text = "${player.tradeName} wishes to trade with you.",
            name = player.tradeName,
            type = ChatType.TradeReq,
        )
    }

    private fun Player.openOffer(partner: Player) {
        resetTradeVars()
        tradeRequest = PlayerUid.NULL
        tradePartner = partner.uid
        tradeStage = TradeStage.Offer

        runClientScript(PARTNER_SET.asRSCM(RSCMType.CLIENTSCRIPT), partner.tradeName)
        startInvTransmit(tradeOffer)
        UpdateInventory.updateInvFullOther(this, partner.tradeOffer)
        ifOpenMainSidePair(
            main = "interface.trademain",
            side = "interface.tradeside",
            colour = -1,
            transparency = -1,
            eventBus = eventBus,
        )
        interfaceInvInit(
            player = this,
            inv = inv,
            target = "component.tradeside:side_layer",
            objRowCount = 4,
            objColCount = 7,
            op1 = "Offer",
            op2 = "Offer-5",
            op3 = "Offer-10",
            op4 = "Offer-All",
            op5 = "Offer-X",
        )
        for (target in OFFER_COMPONENTS) {
            ifSetEvents(
                target,
                inv.indices,
                IfEvent.Op1,
                IfEvent.Op2,
                IfEvent.Op3,
                IfEvent.Op4,
                IfEvent.Op5,
                IfEvent.Op10,
            )
        }
        ifSetEvents("component.trademain:other_offer", inv.indices, IfEvent.Op10)
        ifSetText("component.trademain:title", "Trading With: ${partner.tradeName}")
        updateOffer(partner)
    }

    private fun Player.updateOffer(partner: Player) {
        val prices = tradeOffer.prices()
        val partnerPrices = partner.tradeOffer.prices()
        runClientScript(PRICES_YOURS.asRSCM(RSCMType.CLIENTSCRIPT), prices)
        runClientScript(PRICES_OTHER.asRSCM(RSCMType.CLIENTSCRIPT), partnerPrices)
        ifSetText("component.trademain:your_offer_header", "You offer:<br>${tradeOffer.valueText(prices)}")
        ifSetText(
            "component.trademain:other_offer_header",
            "${partner.tradeName} offers:<br>${partner.tradeOffer.valueText(partnerPrices)}",
        )
        ifSetText(
            "component.trademain:free_space_text",
            "${partner.tradeName} has ${partner.inv.freeSpace()} free inventory slots.",
        )
        ifSetText("component.trademain:status", "")
    }

    private suspend fun ProtectedAccess.moveObj(
        from: Inventory,
        into: Inventory,
        slot: Int,
        op: IfButtonOp,
    ) {
        val obj = from[slot] ?: return
        if (op == IfButtonOp.Op10) {
            player.examine(obj)
            return
        }
        if (!untransform(getInvObj(obj)).tradeable) {
            mes("You cannot trade that item.")
            return
        }
        val count = resolveCount(op) ?: return
        if (count == 0 || from[slot]?.id != obj.id) {
            return
        }
        val before = player.tradeOffer.objs.copyOf()
        val moved = invMoveFromSlot(from, into, slot, count, strict = false, untransform = true)
        if (moved.failure) {
            mes(constants.dm_invspace)
            return
        }
        offerChanged(before)
    }

    private suspend fun ProtectedAccess.resolveCount(op: IfButtonOp): Int? =
        when (op) {
            IfButtonOp.Op1 -> 1
            IfButtonOp.Op2 -> 5
            IfButtonOp.Op3 -> 10
            IfButtonOp.Op4 -> Int.MAX_VALUE
            IfButtonOp.Op5 -> countDialog()
            else -> null
        }

    private fun ProtectedAccess.offerChanged(before: Array<InvObj?>) {
        val partner = player.resolvePartner() ?: return
        player.tradeAccepted = false
        partner.tradeAccepted = false

        val offer = player.tradeOffer
        val reduced = offer.indices.filter { (before[it]?.count ?: 0) > (offer[it]?.count ?: 0) }
        if (reduced.isNotEmpty()) {
            player.offerReduced = true
            partner.partnerOfferReduced = true
        }
        if (!partner.acceptDelayDisabled) {
            partner.acceptDelay = ACCEPT_DELAY_TICKS
            partner.softTimer(ACCEPT_DELAY_TIMER, cycles = 1)
        }

        UpdateInventory.updateInvFullOther(partner, offer)
        for (slot in reduced) {
            player.runClientScript(SLOT_CHANGED.asRSCM(RSCMType.CLIENTSCRIPT), 0, slot)
            partner.runClientScript(SLOT_CHANGED.asRSCM(RSCMType.CLIENTSCRIPT), 1, slot)
        }
        player.updateOffer(partner)
        partner.updateOffer(player)
    }

    private fun Player.countDownAcceptDelay() {
        if (acceptDelay > 0) {
            acceptDelay--
        }
        if (acceptDelay == 0) {
            clearSoftTimer(ACCEPT_DELAY_TIMER)
        }
    }

    private fun ProtectedAccess.examinePartnerOffer(slot: Int) {
        val obj = player.resolvePartner()?.tradeOffer?.get(slot) ?: return
        player.examine(obj)
    }

    private fun Player.examine(obj: InvObj) {
        objExamine(getInvObj(obj), obj.count, obj.price)
    }

    private fun Player.acceptOffer() {
        val partner = resolvePartner() ?: return
        if (cancelIfLeaving(partner)) {
            return
        }
        if (acceptDelay > 0 || !checkSpace(partner)) {
            return
        }
        tradeAccepted = true
        if (partner.tradeAccepted) {
            openConfirm(partner)
            partner.openConfirm(this)
            return
        }
        ifSetText("component.trademain:status", "Waiting for other player...")
        partner.ifSetText("component.trademain:status", "Other player has accepted.")
    }

    private fun Player.openConfirm(partner: Player) {
        tradeStage = TradeStage.Confirm
        tradeAccepted = false
        clearAcceptDelay()
        ifClose(eventBus)

        ifOpenMainModal("interface.tradeconfirm", eventBus)
        ifSetText("component.tradeconfirm:title", "Are you sure you want to make this trade?")
        ifSetText("component.tradeconfirm:tradeopponent", "Trading with:<br>${partner.tradeName}")
        ifSetText(
            "component.tradeconfirm:you_will_give",
            "You are about to give:<br>${tradeOffer.valueText(tradeOffer.prices())}",
        )
        ifSetText(
            "component.tradeconfirm:you_will_receive",
            "In return you will receive:<br>${partner.tradeOffer.valueText(partner.tradeOffer.prices())}",
        )
    }

    private fun Player.acceptConfirm() {
        val partner = resolvePartner() ?: return
        if (cancelIfLeaving(partner)) {
            return
        }
        tradeAccepted = true
        if (partner.tradeAccepted) {
            completeTrade(partner)
            return
        }
        ifSetText("component.tradeconfirm:title", "Waiting for other player...")
        partner.ifSetText("component.tradeconfirm:title", "Other player has accepted.")
    }

    /** Input is read before a lost connection closes the trade, so an accept can still arrive. */
    @OptIn(InternalApi::class)
    private fun Player.cancelIfLeaving(partner: Player): Boolean {
        val leaving = listOf(this, partner).firstOrNull { it.isPendingLogout() } ?: return false
        leaving.ifClose(eventBus)
        return true
    }

    private fun Player.completeTrade(partner: Player) {
        val received = receive(partner.tradeOffer)
        val given = partner.receive(tradeOffer)
        val rejected = accountManager.isSaverRejectingExchanges()
        val success = !rejected && received.err == null && given.err == null
        if (success) {
            val givenItems = tradeOffer.filterNotNull()
            val receivedItems = partner.tradeOffer.filterNotNull()
            received.commitAll()
            given.commitAll()
            eventBus.publish(
                TradeCompletedEvent(this, partner, givenItems, receivedItems),
            )
            eventBus.publish(
                TradeCompletedEvent(partner, this, receivedItems, givenItems),
            )
            mes("Accepted trade.", ChatType.Trade)
            partner.mes("Accepted trade.", ChatType.Trade)
        } else if (rejected) {
            mes(TRADING_UNAVAILABLE)
            partner.mes(TRADING_UNAVAILABLE)
        } else {
            checkSpace(partner)
            partner.checkSpace(this)
        }
        endTrade()
        partner.endTrade()
        if (success) {
            accountManager.saveExchange(this, partner)
        }
        ifClose(eventBus)
        partner.ifClose(eventBus)
    }

    private fun Player.receive(offer: Inventory): TransactionResultList<InvObj> =
        invTransaction(offer, inv, autoCommit = false) {
            val from = select(offer)
            val into = select(inv)
            for (slot in offer.indices) {
                val obj = offer[slot] ?: continue
                transfer(from, slot, obj.count, into)
            }
        }

    private fun Player.checkSpace(partner: Player): Boolean {
        if (receive(partner.tradeOffer).err != null) {
            mes("You don't have enough inventory space for this trade.")
            return false
        }
        if (partner.receive(tradeOffer).err != null) {
            mes("Other player doesn't have enough inventory space for this trade.")
            return false
        }
        return true
    }

    private fun Player.cancelTrade(closedStage: TradeStage) {
        if (tradeStage != closedStage) {
            return
        }
        val partner = resolvePartner()
        endTrade()
        ifCloseModal("interface.tradeside", eventBus)
        if (partner != null) {
            partner.endTrade()
            partner.ifClose(eventBus)
            partner.mes("Other player declined trade.", ChatType.Trade)
        }
    }

    private fun Player.endTrade() {
        resetTradeVars()
        runClientScript(PARTNER_SET.asRSCM(RSCMType.CLIENTSCRIPT), "")
        returnOffer()
    }

    private fun Player.resetTradeVars() {
        tradeStage = TradeStage.None
        tradePartner = PlayerUid.NULL
        tradeAccepted = false
        offerReduced = false
        partnerOfferReduced = false
        clearAcceptDelay()
    }

    private fun Player.clearAcceptDelay() {
        acceptDelay = 0
        clearSoftTimer(ACCEPT_DELAY_TIMER)
    }

    /** What does not fit stays in the saved offer, to be returned on login or the next request. */
    private fun Player.returnOffer() {
        val offer = invMap["inv.tradeoffer"] ?: return
        if (offer.isEmpty()) {
            return
        }
        invMoveAll(from = offer, into = inv)
        if (!offer.isEmpty()) {
            mes("You don't have enough inventory space to take back all of your trade offer.")
            mes("Make some space, then request a trade or log in again to get the rest.")
        }
    }

    private fun Player.resolvePartner(): Player? = tradePartner?.resolve(playerList)

    private val Player.tradeName: String
        get() = displayName.ifBlank { username }

    private val InvObj.price: Int
        get() = marketPrices[getInvObj(this)] ?: 1

    private fun Inventory.prices(): List<Long> = map { it?.price?.toLong() ?: 0L }

    private fun Inventory.valueText(prices: List<Long>): String {
        val value = indices.sumOf { slot -> prices[slot] * (this[slot]?.count ?: 0) }
        return "(Value: <col=ffffff>${value.formatAmount}</col> coins)"
    }

    private companion object {
        const val ACCEPT_DELAY_TIMER = "timer.trade_accept_delay"
        const val ACCEPT_DELAY_TICKS = 5

        const val TRADING_UNAVAILABLE = "Trading is temporarily unavailable. Please try again later."

        const val PARTNER_SET = "clientscript.[clientscript,trade_partner_set]"
        const val PRICES_YOURS = "clientscript.[clientscript,script1216]"
        const val PRICES_OTHER = "clientscript.[clientscript,script1217]"
        const val SLOT_CHANGED = "clientscript.[clientscript,trade_slot_changed]"

        val OFFER_COMPONENTS = listOf("component.tradeside:side_layer", "component.trademain:your_offer")
    }
}
