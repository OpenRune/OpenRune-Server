package org.rsmod.content.minigames.mixology

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.max
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.interfaces.bank.BankHook
import org.rsmod.content.interfaces.bank.QuantityMode
import org.rsmod.content.interfaces.bank.lastQtyInput
import org.rsmod.content.interfaces.bank.leftClickQtyMode
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.game.type.uncert
import org.rsmod.plugin.module.PluginModule
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class PotionStorageState @Inject constructor() {
    internal lateinit var store: PotionStore
}

class PotionStorageScript @Inject constructor(private val state: PotionStorageState) :
    PluginScript() {
    override fun ScriptContext.startup() {
        state.store = PotionStore.load()

        onPlayerLogin { player.clearUnsetFavourites() }
        onIfModalButton("component.bankmain:potionstore_button") { toggleTab() }
        onIfModalButton("component.bankmain:potionstore_items") { itemOp(it.comsub, it.op) }
    }

    private fun ProtectedAccess.toggleTab() {
        if (vars[PotionStore.UNLOCKED] == 0) return
        val current = vars[PotionStore.CURRENT_TAB]
        if (current == PotionStore.TAB) {
            vars[PotionStore.CURRENT_TAB] = vars[PotionStore.PREVIOUS_TAB]
            return
        }
        vars[PotionStore.PREVIOUS_TAB] = current
        vars[PotionStore.CURRENT_TAB] = PotionStore.TAB
    }

    private suspend fun ProtectedAccess.itemOp(comsub: Int, op: IfButtonOp) {
        if (vars[PotionStore.UNLOCKED] == 0) return
        val potion = state.store.at(comsub / PotionStore.COMPONENTS_PER_POTION) ?: return
        when (comsub % PotionStore.COMPONENTS_PER_POTION) {
            BACKGROUND -> withdraw(potion, op)
            OBJ -> chooseVialSize(potion, op)
            FAVOURITE -> if (op == IfButtonOp.Op1) player.toggleFavourite(potion)
        }
    }

    private suspend fun ProtectedAccess.withdraw(potion: PotionStoreEntry, op: IfButtonOp) {
        val requested =
            when (op) {
                IfButtonOp.Op1 -> leftClickQty()
                IfButtonOp.Op2 -> 1
                IfButtonOp.Op3 -> 5
                IfButtonOp.Op4 -> 10
                IfButtonOp.Op5 -> max(1, lastQtyInput)
                IfButtonOp.Op6 -> countDialog().also { lastQtyInput = it }
                IfButtonOp.Op7 -> Int.MAX_VALUE
                IfButtonOp.Op8 -> player.storedPotionCount(potion) - 1
                else -> return
            }
        when (player.withdrawPotion(state.store, potion, requested)) {
            WithdrawResult.NoVials -> mes("You don't have any vials.")
            WithdrawResult.NoSpace -> mes("You don't have enough inventory space.")
            WithdrawResult.PartlyWithdrawn ->
                mes("You don't have enough inventory space to withdraw that many.")
            WithdrawResult.Withdrawn,
            WithdrawResult.NothingStored -> Unit
        }
    }

    private fun ProtectedAccess.chooseVialSize(potion: PotionStoreEntry, op: IfButtonOp) {
        val dose =
            when (op) {
                IfButtonOp.Op6 -> 1
                IfButtonOp.Op7 -> 2
                IfButtonOp.Op8 -> 3
                IfButtonOp.Op9 -> 4
                else -> return
            }
        player.setVialSize(potion, dose)
    }

    private fun ProtectedAccess.leftClickQty(): Int =
        when (leftClickQtyMode) {
            QuantityMode.One -> 1
            QuantityMode.Five -> 5
            QuantityMode.Ten -> 10
            QuantityMode.X -> max(1, lastQtyInput)
            QuantityMode.All -> Int.MAX_VALUE
        }

    private companion object {
        const val BACKGROUND = 0
        const val OBJ = 1
        const val FAVOURITE = 4
    }
}

class PotionStorageBankHook @Inject constructor(private val state: PotionStorageState) : BankHook {
    override fun opened(player: Player) {
        if (player.vars[PotionStore.UNLOCKED] == 0) return
        player.ifSetEvents(
            "component.bankmain:potionstore_items",
            0 until state.store.potions.size * PotionStore.COMPONENTS_PER_POTION,
            IfEvent.Op1,
            IfEvent.Op2,
            IfEvent.Op3,
            IfEvent.Op4,
            IfEvent.Op5,
            IfEvent.Op6,
            IfEvent.Op7,
            IfEvent.Op8,
            IfEvent.Op9,
        )
    }

    override fun deposit(
        access: ProtectedAccess,
        from: Inventory,
        slot: Int,
        count: Int,
        lockedSlots: Set<Int>,
    ): Boolean {
        val player = access.player
        if (from !== player.inv || player.vars[PotionStore.UNLOCKED] == 0) return false
        val obj = from[slot] ?: return false
        val onTab = player.vars[PotionStore.CURRENT_TAB] == PotionStore.TAB
        val isVial = uncert(getInvObj(obj)).id == state.store.vial
        if (!onTab && (isVial || player.vars[PotionStore.DEPOSIT_SETTING] == 0)) return false
        return player.storePotion(state.store, from, slot, count, lockedSlots)
    }
}

class PotionStorageModule : PluginModule() {
    override fun bind() {
        addSetBinding<BankHook>(PotionStorageBankHook::class.java)
    }
}
