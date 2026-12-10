package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import kotlin.math.min
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.events.PlayerConsumeEvents
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.output.UpdateInventory
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfModalDrag
import org.rsmod.api.script.onIfOpen
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.table.PotionRow
import org.rsmod.content.interfaces.bank.bankCloseGaps
import org.rsmod.content.other.consumables.ConsumableDelayState
import org.rsmod.content.other.consumables.ConsumableType
import org.rsmod.content.other.consumables.potion.PotionDrinking
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal fun Player.chuggingBarrel(): Inventory = invMap.getOrPut(ChuggingBarrel.INV)

internal object ChuggingBarrel {
    const val ASSEMBLED = "obj.mm_prepot_device"
    const val DISASSEMBLED = "obj.mm_prepot_device_disassembled"
    const val INV = "inv.prepot_device_inv"
    const val SLOTS = 5
    const val MAX_DOSES = 100
}

class ChuggingBarrelScript
@Inject
constructor(private val banks: BankProximity, private val drinking: PotionDrinking) :
    PluginScript() {
    private lateinit var families: PotionFamilies
    private var rowByDoseObj: Map<Int, PotionRow> = emptyMap()

    override fun ScriptContext.startup() {
        families = PotionFamilies.load()
        rowByDoseObj =
            PotionRow.all().flatMap { row -> row.items.map { it.id to row } }.toMap()

        onOpHeld1(ChuggingBarrel.DISASSEMBLED) { assemble(it.slot) }
        onOpHeld1(ChuggingBarrel.ASSEMBLED) { drink() }
        onOpHeld2(ChuggingBarrel.ASSEMBLED) { open() }
        onOpHeld3(ChuggingBarrel.ASSEMBLED) { dismantle(it.slot) }
        for (potion in families.objs) {
            val name = RSCM.getReverseMapping(RSCMType.OBJ, potion)
            onOpHeldU(name, ChuggingBarrel.ASSEMBLED) { storeUsed(it.firstSlot) }
        }

        onIfOpen(INTERFACE) { player.startInvTransmit(player.chuggingBarrel()) }
        onIfClose(INTERFACE) { player.stopInvTransmit(player.chuggingBarrel()) }

        onIfModalButton(CONTENTS) { contentsOp(it) }
        onIfModalButton(INVENTORY) { inventoryOp(it) }
        onIfModalDrag(CONTENTS) { drag ->
            val from = drag.selectedSlot ?: return@onIfModalDrag
            val into = drag.targetSlot ?: return@onIfModalDrag
            if (from in 0 until ChuggingBarrel.SLOTS && into in 0 until ChuggingBarrel.SLOTS) {
                invMoveToSlot(player.chuggingBarrel(), player.chuggingBarrel(), from, into)
            }
        }
        onIfModalDrag(INVENTORY) { drag ->
            val from = drag.selectedSlot ?: return@onIfModalDrag
            val into = drag.targetSlot ?: return@onIfModalDrag
            invMoveToSlot(inv, inv, from, into)
        }
    }

    private suspend fun ProtectedAccess.nearBank(): Boolean {
        if (banks.isNear(player)) return true
        mes(NEAR_BANK)
        objbox(ChuggingBarrel.ASSEMBLED, NEAR_BANK)
        return false
    }

    private suspend fun ProtectedAccess.storeUsed(slot: Int) {
        if (!nearBank()) return
        store(slot, 1)
    }

    private suspend fun ProtectedAccess.assemble(slot: Int) {
        swap(slot, ChuggingBarrel.DISASSEMBLED, ChuggingBarrel.ASSEMBLED)
        anim(GRIND_ANIM)
        soundSynth(GRIND_SOUND, delay = 25)
        doubleobjbox(ChuggingBarrel.DISASSEMBLED, ChuggingBarrel.ASSEMBLED, ASSEMBLE)
    }

    private suspend fun ProtectedAccess.dismantle(slot: Int) {
        val barrel = player.chuggingBarrel()
        if (barrel.indices.any { barrel[it] != null }) {
            objbox(ChuggingBarrel.ASSEMBLED, CONTAINS_POTIONS)
            if (!confirmDestroy(ChuggingBarrel.ASSEMBLED, 1, DISMANTLE_QUESTION, DISMANTLE_NOTE)) {
                return
            }
            if (inv[slot]?.id != ChuggingBarrel.ASSEMBLED.asRSCM(RSCMType.OBJ)) return
            clearBarrel(barrel)
        }
        swap(slot, ChuggingBarrel.ASSEMBLED, ChuggingBarrel.DISASSEMBLED)
        anim(GRIND_ANIM)
        soundSynth(GRIND_SOUND, delay = 25)
        doubleobjbox(ChuggingBarrel.ASSEMBLED, ChuggingBarrel.DISASSEMBLED, DISASSEMBLE)
    }

    private fun ProtectedAccess.clearBarrel(barrel: Inventory) {
        for (slot in barrel.indices) {
            val obj = barrel[slot] ?: continue
            player.invTransaction(barrel) { delete(select(barrel), obj.id, obj.count, slot) }
        }
    }

    private fun ProtectedAccess.swap(slot: Int, from: String, to: String) {
        val fromId = from.asRSCM(RSCMType.OBJ)
        if (inv[slot]?.id != fromId) return
        player.invTransaction(inv) {
            val target = select(inv)
            delete(target, fromId, 1, slot)
            add(target, to.asRSCM(RSCMType.OBJ), 1, slot = slot)
        }
    }

    private suspend fun ProtectedAccess.open() {
        if (!nearBank()) return
        ifOpenMainModal(INTERFACE)
        ifSetEvents(CONTENTS, 0 until ChuggingBarrel.SLOTS, *SLOT_EVENTS)
        ifSetEvents(INVENTORY, 0..27, *SLOT_EVENTS)
        runClientScript(
            INIT_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT),
            ChuggingBarrel.ASSEMBLED.asRSCM(RSCMType.OBJ),
        )
    }

    private suspend fun ProtectedAccess.drink() {
        if (!nearBank()) return
        val barrel = player.chuggingBarrel()
        val stored = barrel.indices.filter { rowByDoseObj.containsKey(barrel[it]?.id) }
        if (stored.isEmpty()) {
            mes(NO_POTIONS)
            return
        }
        val potionReady = ConsumableDelayState.canConsume(this, ConsumableType.POTION)
        val mixReady = ConsumableDelayState.canConsume(this, ConsumableType.FOOD)
        var started = false
        for (slot in stored) {
            val obj = barrel[slot] ?: continue
            val row = rowByDoseObj[obj.id] ?: continue
            if (!(if (row.mix) mixReady else potionReady)) continue
            if (!drinking.canDrink(this, row)) continue
            val type = ServerCacheManager.getItem(obj.id) ?: continue
            val prepare = PlayerConsumeEvents.Prepare(player, type, potion = true, heal = row.heal)
            publish(prepare)
            if (barrel[slot]?.id != obj.id) continue
            if (prepare.consumed) {
                val result = player.invTransaction(barrel) { delete(select(barrel), obj.id, 1, slot) }
                if (!result.success) continue
            }
            if (!started) {
                started = true
                anim(DRINK_ANIM)
                soundSynth(DRINK_SOUND, delay = 30)
            }
            spam("You drink some of your ${row.name.lowercase()}.")
            drinking.applyDose(this, row, prepare.heal)
            publish(SkillingActionCompleteEvent(player, SkillingActionContext.Consumed(type, potion = true)))
        }
        UpdateInventory.updateInvFull(player, barrel)
    }

    private suspend fun ProtectedAccess.contentsOp(event: IfModalButton) {
        val barrel = player.chuggingBarrel()
        val obj = barrel[event.comsub] ?: return
        val dose = families.of(obj.id) ?: return
        val family = dose.family
        val stored = obj.count
        when (event.op) {
            IfButtonOp.Op10 -> objExamine(barrel, event.comsub)
            IfButtonOp.Op1 -> withdraw(event.comsub, family.maxDoses)
            IfButtonOp.Op2 -> withdraw(event.comsub, 1)
            IfButtonOp.Op3 -> withdraw(event.comsub, stored)
            IfButtonOp.Op4 -> countDialog().takeIf { it > 0 }?.let { withdraw(event.comsub, it) }
            else -> fillOp(family, event.op)
        }
    }

    private suspend fun ProtectedAccess.inventoryOp(event: IfModalButton) {
        val obj = inv[event.comsub] ?: return
        if (event.op == IfButtonOp.Op10) {
            objExamine(inv, event.comsub)
            return
        }
        val dose = families.of(obj.id)
        if (dose == null) {
            val barrelItem =
                obj.id == ChuggingBarrel.ASSEMBLED.asRSCM(RSCMType.OBJ) ||
                    obj.id == ChuggingBarrel.DISASSEMBLED.asRSCM(RSCMType.OBJ)
            mes(if (barrelItem) DONT_BE_SILLY else CANNOT_STORE)
            return
        }
        when (event.op) {
            IfButtonOp.Op1 -> store(event.comsub, 1)
            IfButtonOp.Op2 -> store(event.comsub, 5)
            IfButtonOp.Op3 -> store(event.comsub, Int.MAX_VALUE)
            IfButtonOp.Op4 -> countDialog().takeIf { it > 0 }?.let { store(event.comsub, it) }
            else -> fillOp(dose.family, event.op)
        }
    }

    private suspend fun ProtectedAccess.fillOp(family: PotionFamily, op: IfButtonOp) {
        val doses =
            when (op) {
                IfButtonOp.Op5 -> 1
                IfButtonOp.Op6 -> 5
                IfButtonOp.Op7 -> Int.MAX_VALUE
                IfButtonOp.Op8 -> countDialog().takeIf { it > 0 } ?: return
                else -> return
            }
        fill(family, doses)
    }

    private fun ProtectedAccess.storedSlot(barrel: Inventory, family: PotionFamily): Int? =
        barrel.indices.firstOrNull { slot ->
            barrel[slot]?.let { families.of(it.id)?.family === family } == true
        }

    private fun ProtectedAccess.store(slot: Int, vials: Int) {
        val clicked = inv[slot] ?: return
        val first = families.of(clicked.id) ?: return
        val family = first.family
        val barrel = player.chuggingBarrel()
        val target = storedSlot(barrel, family)
        if (target == null && barrel.indices.none { barrel[it] == null }) {
            mes(full(itemName(clicked.id)))
            return
        }
        var stored = target?.let { barrel[it]?.count } ?: 0
        var movedDoses = 0
        var left = vials
        for (source in inv.indices) {
            if (left <= 0) break
            val obj = inv[source] ?: continue
            if (obj.id != clicked.id) continue
            if (stored + first.doses > ChuggingBarrel.MAX_DOSES) break
            val result =
                player.invTransaction(inv, barrel) {
                    val from = select(inv)
                    delete(from, obj.id, 1, source)
                    emptyVialBack(family)?.let { add(from, it, 1, slot = source) }
                    add(select(barrel), family.oneDose, first.doses)
                }
            if (!result.success) break
            stored += first.doses
            movedDoses += first.doses
            left--
        }
        if (movedDoses == 0) {
            mes(full(itemName(family.oneDose)))
            return
        }
        mes(filled(movedDoses, itemName(family.oneDose)))
        UpdateInventory.updateInvFull(player, barrel)
    }

    private fun ProtectedAccess.fill(family: PotionFamily, requested: Int) {
        val barrel = player.chuggingBarrel()
        val target = storedSlot(barrel, family)
        val name = itemName(family.oneDose)
        if (target == null && barrel.indices.none { barrel[it] == null }) {
            mes(full(name))
            return
        }
        var stored = target?.let { barrel[it]?.count } ?: 0
        var room = min(requested, ChuggingBarrel.MAX_DOSES - stored)
        if (room <= 0) {
            mes(full(name))
            return
        }
        var moved = 0
        for (slot in inv.indices) {
            if (room <= 0) break
            val obj = inv[slot] ?: continue
            val held = families.of(obj.id) ?: continue
            if (held.family !== family) continue
            val take = min(room, held.doses)
            val remaining = held.doses - take
            val leftover = if (remaining > 0) family.obj(remaining) else emptyVialBack(family)
            val result =
                player.invTransaction(inv, barrel) {
                    val from = select(inv)
                    delete(from, obj.id, 1, slot)
                    leftover?.let { add(from, it, 1, slot = slot) }
                    add(select(barrel), family.oneDose, take)
                }
            if (!result.success) continue
            room -= take
            moved += take
            stored += take
        }
        if (room > 0) {
            moved += player.fillBarrel(families, null, family, room).moved
            bankCloseGaps()
        }
        if (moved == 0) {
            mes("You don't have any more doses of $name in storage.")
            return
        }
        mes("${filled(moved, name)} from your bank.")
        UpdateInventory.updateInvFull(player, barrel)
    }

    private fun ProtectedAccess.withdraw(slot: Int, requested: Int) {
        val barrel = player.chuggingBarrel()
        val stored = barrel[slot] ?: return
        val family = families.of(stored.id)?.family ?: return
        val name = itemName(family.oneDose)
        var left = min(requested, stored.count)
        val changes = ArrayList<Triple<Int, Int?, Int>>()
        for (target in inv.indices) {
            if (left <= 0) break
            val held = inv[target]?.let { families.of(it.id) } ?: continue
            if (held.family !== family || held.doses >= family.maxDoses) continue
            val take = min(left, family.maxDoses - held.doses)
            changes += Triple(target, inv[target]!!.id, family.obj(held.doses + take))
            left -= take
        }
        for (target in inv.indices) {
            if (left <= 0) break
            if (inv[target] != null) continue
            val take = min(left, family.maxDoses)
            changes += Triple(target, null, family.obj(take))
            left -= take
        }
        val moved = min(requested, stored.count) - left
        if (moved <= 0) {
            mes("You don't have space to deposit any doses of $name.")
            return
        }
        val result =
            player.invTransaction(barrel, inv) {
                delete(select(barrel), stored.id, moved, slot)
                val into = select(inv)
                for ((target, removed, added) in changes) {
                    removed?.let { delete(into, it, 1, target) }
                    add(into, added, 1, slot = target)
                }
            }
        if (!result.success) {
            mes("You don't have space to deposit any doses of $name.")
            return
        }
        mes("Deposited $moved ${if (moved == 1) "dose" else "doses"} of $name.")
        UpdateInventory.updateInvFull(player, barrel)
    }

    private fun ProtectedAccess.emptyVialBack(family: PotionFamily): Int? =
        if (vars[AUTO_SMASH_VIALS] == 1) null else family.vial

    private fun itemName(objId: Int): String = ServerCacheManager.getItem(objId)?.name ?: "potion"

    private fun filled(doses: Int, name: String) =
        "Your chugging barrel has been filled with $doses ${if (doses == 1) "dose" else "doses"} of $name."

    private fun full(name: String) = "Your chugging barrel doesn't have space to store any more $name."

    private companion object {
        const val INTERFACE = "interface.prepot_device"
        const val CONTENTS = "component.prepot_device:device_contents"
        const val INVENTORY = "component.prepot_device:inventory_contents"
        const val INIT_SCRIPT = "clientscript.[clientscript,prepot_device_init]"
        const val AUTO_SMASH_VIALS = "varbit.auto_smash_vials"

        const val GRIND_ANIM = "seq.human_grind"
        const val GRIND_SOUND = "synth.grind"
        const val DRINK_ANIM = "seq.prepot_device_drink_full"
        const val DRINK_SOUND = "synth.herblore_pre_pot_drink_01"

        const val ASSEMBLE = "You assemble the Chugging barrel."
        const val DISASSEMBLE = "You disassemble the Chugging barrel."
        const val NEAR_BANK = "You must be near a bank to use that barrel."
        const val NO_POTIONS = "You have no potions in your barrel that you can drink."
        const val CANNOT_STORE = "You can't store that in the chugging barrel."
        const val DONT_BE_SILLY = "Don't be silly."
        const val CONTAINS_POTIONS =
            "Your barrel contains potions.<br>If you disassemble it without emptying it first, " +
                "they'll be<br>lost."
        const val DISMANTLE_QUESTION = "Are you sure you want to disassemble the barrel?"
        const val DISMANTLE_NOTE = "The potions stored will be lost."

        val SLOT_EVENTS =
            arrayOf(
                IfEvent.Op1,
                IfEvent.Op2,
                IfEvent.Op3,
                IfEvent.Op4,
                IfEvent.Op5,
                IfEvent.Op6,
                IfEvent.Op7,
                IfEvent.Op8,
                IfEvent.Op10,
                IfEvent.Depth3,
                IfEvent.DragTarget,
            )
    }
}
