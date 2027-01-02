package org.rsmod.content.other.gravestones

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.output.UpdateInventory
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Holds what a player lost to one activity until they pay [fee] to have it back. */
interface RetrievalService {
    /** `varp.if1` while the items are locked: the client picks the title and the fee by it. */
    val lockedType: Int

    /** `varp.if1` once the fee is paid. */
    val unlockedType: Int

    fun storage(player: Player): Inventory

    fun isLocked(player: Player): Boolean

    fun setLocked(player: Player, locked: Boolean)

    fun fee(player: Player): Int

    /** Any unsafe death, wherever it happens, costs the player what is still stored. */
    fun loseItems(player: Player) {
        storage(player).fillNulls()
        setLocked(player, false)
    }
}

private var Player.shownType by intVarp("varp.if1")
private var Player.shownCoffer by intVarp("varp.if2")
private var Player.showBankAll by intVarp("varp.if3")
private var Player.payWithoutAsking by boolVarBit("varbit.gravestone_disable_warning")

/** The item retrieval interface, shared by every [RetrievalService]. */
class ItemRetrieval @Inject constructor(private val prices: MarketPrices) {
    fun ProtectedAccess.open(service: RetrievalService) {
        val fee = if (service.isLocked(player)) service.fee(player) else 0
        if (fee == 0) {
            service.setLocked(player, false)
        }
        transmitFee(fee)
        player.shownType = if (fee > 0) service.lockedType else service.unlockedType
        player.showBankAll = 0
        val storage = service.storage(player)
        sendItems(storage)
        ifOpenMainModal(INTERFACE)
        ifSetEvents(ITEMS, storage.indices, IfEvent.Op2, IfEvent.Op9, IfEvent.Op10)
        sendInfo(storage)
    }

    suspend fun ProtectedAccess.unlock(service: RetrievalService) {
        if (player.payWithoutAsking) {
            pay(service)
            return
        }
        val price = "${service.fee(player).formatAmount} x Coins"
        ifClose()
        val choice =
            choice3(
                "Yes, pay $price.",
                UnlockChoice.Pay,
                "Yes, pay $price and don't ask me again..",
                UnlockChoice.PayAndStopAsking,
                "No, don't pay.",
                UnlockChoice.Decline,
                title = "Pay $price?",
            )
        if (choice == UnlockChoice.PayAndStopAsking) {
            player.payWithoutAsking = true
        }
        if (choice != UnlockChoice.Decline) {
            pay(service)
        }
        // UNVERIFIED: that declining opens the interface again too.
        open(service)
    }

    fun ProtectedAccess.pay(service: RetrievalService) {
        if (!service.isLocked(player)) {
            return
        }
        val fee = service.fee(player)
        val storage = service.storage(player)
        if (!payRetrievalFee(fee, storage)) {
            // UNVERIFIED: the message when nothing can cover the fee.
            mes("You need at least ${fee.formatAmount} coins to unlock your retrieval service.")
            return
        }
        service.setLocked(player, false)
        mes("Death charges you ${fee.formatAmount} x Coins.")
        player.shownType = service.unlockedType
        transmitFee(fee)
        sendItems(storage)
        sendInfo(storage)
    }

    fun ProtectedAccess.takeAll(service: RetrievalService) {
        val storage = service.storage(player)
        val slots =
            storage.indices
                .filter { storage[it] != null }
                .sortedByDescending { slot -> storage[slot]?.let { getInvObj(it).isEquipable } }
        val moved = slots.count { takeSlot(storage, it) }
        invCompress(storage)
        afterTaking(service, moved > 0)
    }

    fun ProtectedAccess.itemOp(service: RetrievalService, slot: Int, op: IfButtonOp) {
        val storage = service.storage(player)
        val obj = storage[slot] ?: return
        when (op) {
            IfButtonOp.Op2 -> {
                if (service.isLocked(player)) {
                    mes(LOCKED_MESSAGE)
                    return
                }
                val same = storage.indices.filter { storage[it]?.id == obj.id }
                val moved = same.count { takeSlot(storage, it) }
                afterTaking(service, moved > 0)
            }
            IfButtonOp.Op9 -> showValue(obj)
            IfButtonOp.Op10 -> objExamine(storage, slot)
            else -> Unit
        }
    }

    suspend fun ProtectedAccess.discardAll(service: RetrievalService) {
        ifClose()
        val discard =
            choice2(
                "Yes, discard them all.",
                true,
                "No, keep them.",
                false,
                title = "Are you sure you wish to discard all the items?",
            )
        if (!discard) {
            open(service)
            return
        }
        invClear(service.storage(player))
        service.setLocked(player, false)
        mes("All the contents of the retrieval service have been discarded.")
    }

    private fun ProtectedAccess.takeSlot(storage: Inventory, slot: Int): Boolean {
        val held = storage[slot] ?: return false
        while (true) {
            val obj = storage[slot] ?: break
            val result =
                invMoveFromSlot(
                    from = storage,
                    into = inv,
                    fromSlot = slot,
                    count = transferCount(obj),
                    strict = false,
                )
            if (result.failure) {
                break
            }
        }
        return storage[slot]?.count != held.count
    }

    private fun ProtectedAccess.afterTaking(service: RetrievalService, moved: Boolean) {
        val storage = service.storage(player)
        if (storage.isEmpty()) {
            service.setLocked(player, false)
            player.shownType = EMPTIED_TYPE
        } else if (!moved) {
            // UNVERIFIED: the message when nothing fits. Live says nothing when only some does.
            mes("Not enough space in your inventory to reclaim all of the items.")
        }
        sendItems(storage)
        sendInfo(storage)
    }

    private fun ProtectedAccess.showValue(obj: InvObj) {
        val type = getInvObj(obj)
        if (!type.tradeable) {
            mes("This item is untradeable.")
            return
        }
        mes("The value of ${type.name} x ${obj.count} is ${value(obj).formatAmount} coins.")
    }

    private fun ProtectedAccess.transmitFee(fee: Int) {
        val script = "clientscript.[clientscript,gravestone_transmit_data]"
        player.runClientScript(
            script.asRSCM(RSCMType.CLIENTSCRIPT),
            fee,
            player.deathCoffer,
        )
        player.shownCoffer = player.deathCoffer
    }

    /**
     * The interface's clientscripts only read the client's `gravestone` inv, which the player's own
     * grave also uses, so the items are stored apart from it and sent under its id.
     */
    private fun clientView(objs: Array<InvObj?>): Inventory {
        val type = checkNotNull(ServerCacheManager.getInventory(CLIENT_INV.asRSCM(RSCMType.INV)))
        return Inventory(type, objs)
    }

    private fun ProtectedAccess.sendItems(storage: Inventory) {
        UpdateInventory.updateInvFull(player, clientView(storage.objs.copyOf()))
    }

    private fun ProtectedAccess.sendInfo(storage: Inventory) {
        val stacks = storage.filterNotNull { true }
        val total = stacks.sumOf(::value).formatAmount
        // UNVERIFIED: when live calls the value approximate; it didn't for untradeables alone.
        val priced = stacks.any { prices[getInvObj(it)] != null }
        val suffix = if (priced) " (approximately)" else ""
        ifSetText(
            INFO,
            "Stack count: <col=ffffff>${stacks.size}</col><br>" +
                "Guide value: <col=ffffff>$total</col>$suffix",
        )
    }

    private fun value(obj: InvObj): Long {
        val type = getInvObj(obj)
        return (prices[type] ?: type.cost).toLong() * obj.count
    }

    fun stopTransmit(player: Player) {
        UpdateInventory.updateInvStopTransmit(player, clientView(arrayOfNulls(0)))
    }

    private enum class UnlockChoice {
        Pay,
        PayAndStopAsking,
        Decline,
    }

    companion object {
        const val INTERFACE = "interface.gravestone_retrieval"
        const val ITEMS = "component.gravestone_retrieval:items"
        const val BUTTON = "component.gravestone_retrieval:button"
        const val DISCARD = "component.gravestone_retrieval:discard"
        private const val INFO = "component.gravestone_retrieval:info"
        private const val CLIENT_INV = "inv.gravestone"
        private const val EMPTIED_TYPE = -1
        private const val LOCKED_MESSAGE =
            "You must first pay to unlock the items. Click the <col=ff0000>padlock</col> button."
    }
}

class ItemRetrievalScript
@Inject
constructor(
    private val retrieval: ItemRetrieval,
    private val services: Set<@JvmSuppressWildcards RetrievalService>,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onIfClose(ItemRetrieval.INTERFACE) { retrieval.stopTransmit(player) }
        onIfModalButton(ItemRetrieval.BUTTON) {
            withShown("There's nothing to take.") { service ->
                if (service.isLocked(player)) unlock(service) else takeAll(service)
            }
        }
        onIfModalButton(ItemRetrieval.DISCARD) { withShown { discardAll(it) } }
        onIfModalButton(ItemRetrieval.ITEMS) { button ->
            withShown { itemOp(it, button.comsub, button.op) }
        }
    }

    /** Runs [action] on the service whose items are shown, or says [none] once they're all taken. */
    private suspend fun ProtectedAccess.withShown(
        none: String? = null,
        action: suspend ItemRetrieval.(RetrievalService) -> Unit,
    ) {
        val shown = player.shownType
        val service = services.firstOrNull { shown == it.lockedType || shown == it.unlockedType }
        if (service == null) {
            none?.let { mes(it) }
            return
        }
        retrieval.action(service)
    }
}
