package org.rsmod.content.minigames.mixology

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import kotlin.math.max
import org.rsmod.api.player.output.UpdateInventory
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfModalDrag
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.interfaces.bank.BankHook
import org.rsmod.content.interfaces.bank.QuantityMode
import org.rsmod.content.interfaces.bank.bankCloseGaps
import org.rsmod.content.interfaces.bank.lastQtyInput
import org.rsmod.content.interfaces.bank.leftClickQtyMode
import org.rsmod.game.entity.Player
import org.rsmod.plugin.module.PluginModule
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal object BarrelBankside {
    const val VIEW = "varbit.bank_viewcontainer"
    const val VIEW_OBJ = "varp.bank_viewcontainer_obj"
    const val VIEW_BARREL = 5
    const val NO_VIEW_OBJ = -1

    const val CONTENTS = "component.bankside:prepot_device_contents"
    const val DEPOSIT_ALL = "component.bankside:prepot_device_bankall"
    const val FILL_ALL = "component.bankside:prepot_device_fill"
    const val DISMISS = "component.bankside:prepot_device_dismiss"

    val LOADOUTS =
        listOf(
            "component.bankside:prepot_device_loadout_0",
            "component.bankside:prepot_device_loadout_1",
            "component.bankside:prepot_device_loadout_2",
            "component.bankside:prepot_device_loadout_3",
        )
    val LOADOUT_CONTENTS =
        listOf(
            "component.bankside:prepot_device_loadout_0_contents",
            "component.bankside:prepot_device_loadout_1_contents",
            "component.bankside:prepot_device_loadout_2_contents",
            "component.bankside:prepot_device_loadout_3_contents",
        )
    val LOADS =
        listOf(
            "component.bankside:prepot_device_loadout_0_load",
            "component.bankside:prepot_device_loadout_1_load",
            "component.bankside:prepot_device_loadout_2_load",
            "component.bankside:prepot_device_loadout_3_load",
        )
    val SAVES =
        listOf(
            "component.bankside:prepot_device_loadout_0_save",
            "component.bankside:prepot_device_loadout_1_save",
            "component.bankside:prepot_device_loadout_2_save",
            "component.bankside:prepot_device_loadout_3_save",
        )
}

class ChuggingBarrelBankScript @Inject constructor(private val storage: PotionStorageState) :
    PluginScript() {
    private lateinit var families: PotionFamilies

    override fun ScriptContext.startup() {
        families = PotionFamilies.load()

        onPlayerLogin { player.clearUnsetLoadoutPotions() }
        onIfModalButton(BarrelBankside.DISMISS) { player.closeBarrelView() }
        onIfModalButton(BarrelBankside.DEPOSIT_ALL) { depositAll() }
        onIfModalButton(BarrelBankside.FILL_ALL) { fillAll() }
        onIfModalButton(BarrelBankside.CONTENTS) { contentsOp(it.comsub, it.op) }
        onIfModalDrag(BarrelBankside.CONTENTS) { drag ->
            val from = drag.selectedSlot ?: return@onIfModalDrag
            val into = drag.targetSlot ?: return@onIfModalDrag
            if (from in 0 until ChuggingBarrel.SLOTS && into in 0 until ChuggingBarrel.SLOTS) {
                invMoveToSlot(player.chuggingBarrel(), player.chuggingBarrel(), from, into)
            }
        }

        for (loadout in 0 until BarrelLoadouts.COUNT) {
            val contents = BarrelBankside.LOADOUT_CONTENTS[loadout]
            onIfModalButton(contents) { loadoutSlotOp(loadout, it.comsub, it.op) }
            onIfModalButton(BarrelBankside.LOADS[loadout]) { load(loadout) }
            onIfModalButton(BarrelBankside.SAVES[loadout]) { player.saveLoadout(loadout) }
            onIfModalDrag(contents) { drag ->
                val from = drag.selectedSlot ?: return@onIfModalDrag
                val into = drag.targetSlot ?: return@onIfModalDrag
                if (from in 0 until ChuggingBarrel.SLOTS && into in 0 until ChuggingBarrel.SLOTS) {
                    player.swapLoadoutSlots(loadout, from, into)
                }
            }
            onIfModalDrag(BarrelBankside.CONTENTS, contents) { drag ->
                val from = drag.selectedSlot ?: return@onIfModalDrag
                val into = drag.targetSlot ?: return@onIfModalDrag
                if (into !in 0 until ChuggingBarrel.SLOTS) return@onIfModalDrag
                val obj = player.chuggingBarrel()[from] ?: return@onIfModalDrag
                player.setLoadoutSlot(loadout, into, obj.id, obj.count)
            }
        }
    }

    private fun ProtectedAccess.source(): PotionStore? {
        val onPotionTab = vars[PotionStore.CURRENT_TAB] == PotionStore.TAB
        return if (onPotionTab && vars[PotionStore.UNLOCKED] == 1) storage.store else null
    }

    private suspend fun ProtectedAccess.contentsOp(slot: Int, op: IfButtonOp) {
        val barrel = player.chuggingBarrel()
        val obj = barrel[slot] ?: return
        val family = families.of(obj.id)?.family ?: return
        val doses =
            when (op) {
                IfButtonOp.Op1 -> leftClickQty()
                IfButtonOp.Op2 -> 1
                IfButtonOp.Op3 -> 5
                IfButtonOp.Op4 -> 10
                IfButtonOp.Op5 -> max(1, lastQtyInput)
                IfButtonOp.Op6 -> countDialog("Enter amount of doses:").also { lastQtyInput = it }
                IfButtonOp.Op7 -> Int.MAX_VALUE
                IfButtonOp.Op8 -> {
                    val requested = countDialog("Enter amount of doses:")
                    if (requested > 0) fill(family, requested)
                    return
                }
                IfButtonOp.Op9 -> {
                    fill(family, Int.MAX_VALUE)
                    return
                }
                IfButtonOp.Op10 -> {
                    objExamine(barrel, slot)
                    return
                }
                else -> return
            }
        if (doses <= 0) return
        deposit(slot, doses)
    }

    private fun ProtectedAccess.deposit(slot: Int, doses: Int) {
        val obj = player.chuggingBarrel()[slot] ?: return
        val name = potionName(obj.id)
        val moved = player.depositFromBarrel(families, source(), slot, doses)
        if (moved <= 0) {
            mes("You don't have enough space in your bank account.")
            return
        }
        mes("Deposited $moved ${if (moved == 1) "dose" else "doses"} of $name.")
        UpdateInventory.updateInvFull(player, player.chuggingBarrel())
    }

    private fun ProtectedAccess.depositAll() {
        val barrel = player.chuggingBarrel()
        for (slot in barrel.indices) {
            val obj = barrel[slot] ?: continue
            if (player.depositFromBarrel(families, source(), slot, obj.count) < obj.count) {
                mes("You don't have enough space in your bank account.")
                break
            }
        }
        UpdateInventory.updateInvFull(player, barrel)
    }

    private fun ProtectedAccess.fillAll() {
        val barrel = player.chuggingBarrel()
        val stored = barrel.mapNotNull { obj -> obj?.let { families.of(it.id)?.family } }.distinct()
        for (family in stored) fill(family, Int.MAX_VALUE)
    }

    private fun ProtectedAccess.fill(family: PotionFamily, doses: Int) {
        val name = potionName(family.oneDose)
        val result = player.fillBarrel(families, source(), family, doses)
        bankCloseGaps()
        when (result.outcome) {
            FillOutcome.BarrelFull ->
                mes("Your chugging barrel doesn't have space to store any more $name.")
            FillOutcome.NoneStored -> mes("You don't have any more doses of $name in storage.")
            FillOutcome.Filled -> {
                val unit = if (result.moved == 1) "dose" else "doses"
                mes("Your chugging barrel has been filled with ${result.moved} $unit of $name from your bank.")
            }
        }
        UpdateInventory.updateInvFull(player, player.chuggingBarrel())
    }

    private suspend fun ProtectedAccess.loadoutSlotOp(loadout: Int, slot: Int, op: IfButtonOp) {
        if (slot !in 0 until ChuggingBarrel.SLOTS) return
        val current = player.loadoutSlot(loadout, slot)
        when (op) {
            IfButtonOp.Op1 -> {
                val chosen = objDialog("Choose a potion:", stockMarketRestriction = false)
                val family = families.of(chosen.id)?.family
                if (family == null) {
                    mes(if (chosen.id == ChuggingBarrel.ASSEMBLED.asRSCM(RSCMType.OBJ)) "Don't be silly." else CANNOT_STORE)
                    return
                }
                val cap = if (current.potion == BarrelLoadouts.NO_POTION) BarrelLoadouts.FULL else current.cap
                player.setLoadoutSlot(loadout, slot, family.oneDose, cap)
            }
            IfButtonOp.Op2 -> player.setLoadoutSlot(loadout, slot, BarrelLoadouts.NO_POTION, 0)
            IfButtonOp.Op3 -> {
                if (current.potion == BarrelLoadouts.NO_POTION) return
                val doses = countDialog("Enter amount of doses:")
                if (doses <= 0) return
                player.setLoadoutSlot(loadout, slot, current.potion, doses)
            }
            else -> return
        }
    }

    private fun ProtectedAccess.load(loadout: Int) {
        val short = player.loadLoadout(families, source(), loadout)
        bankCloseGaps()
        UpdateInventory.updateInvFull(player, player.chuggingBarrel())
        if (short == null) {
            mes("You don't have enough space in your bank account.")
            return
        }
        for (family in short) mes("You don't have any more doses of ${potionName(family.oneDose)} in storage.")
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
        const val CANNOT_STORE = "You can't store that in the chugging barrel."
    }
}

internal fun Player.closeBarrelView() {
    if (vars[BarrelBankside.VIEW] != BarrelBankside.VIEW_BARREL) return
    VarPlayerIntMapSetter.set(this, BarrelBankside.VIEW, 0)
    VarPlayerIntMapSetter.set(this, BarrelBankside.VIEW_OBJ, BarrelBankside.NO_VIEW_OBJ)
}

class ChuggingBarrelBankHook @Inject constructor() : BankHook {
    override fun opened(player: Player) {
        player.startInvTransmit(player.chuggingBarrel())
    }

    override fun closed(player: Player) {
        player.stopInvTransmit(player.chuggingBarrel())
        player.closeBarrelView()
    }

    override fun banksideView(access: ProtectedAccess, slot: Int): Boolean {
        val player = access.player
        val obj = player.inv[slot] ?: return false
        if (obj.id != ChuggingBarrel.ASSEMBLED.asRSCM(RSCMType.OBJ)) return false
        VarPlayerIntMapSetter.set(player, BarrelBankside.VIEW, BarrelBankside.VIEW_BARREL)
        VarPlayerIntMapSetter.set(player, BarrelBankside.VIEW_OBJ, obj.id)
        player.ifSetEvents(BarrelBankside.CONTENTS, 0 until ChuggingBarrel.SLOTS, *CONTENTS_EVENTS)
        for (loadout in BarrelLoadouts.COUNT - 1 downTo 0) {
            player.ifSetEvents(BarrelBankside.LOADOUTS[loadout], 0..1, IfEvent.Op1)
            player.ifSetEvents(
                BarrelBankside.LOADOUT_CONTENTS[loadout],
                0 until ChuggingBarrel.SLOTS,
                *LOADOUT_EVENTS,
            )
        }
        return true
    }

    private companion object {
        val CONTENTS_EVENTS =
            arrayOf(
                IfEvent.Op1,
                IfEvent.Op2,
                IfEvent.Op3,
                IfEvent.Op4,
                IfEvent.Op5,
                IfEvent.Op6,
                IfEvent.Op7,
                IfEvent.Op8,
                IfEvent.Op9,
                IfEvent.Op10,
                IfEvent.Depth2,
                IfEvent.DragTarget,
            )
        val LOADOUT_EVENTS =
            arrayOf(
                IfEvent.Op1,
                IfEvent.Op2,
                IfEvent.Op3,
                IfEvent.Op10,
                IfEvent.Depth1,
                IfEvent.DragTarget,
            )
    }
}

class ChuggingBarrelBankModule : PluginModule() {
    override fun bind() {
        addSetBinding<BankHook>(ChuggingBarrelBankHook::class.java)
    }
}
