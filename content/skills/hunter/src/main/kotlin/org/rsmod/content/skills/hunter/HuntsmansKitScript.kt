package org.rsmod.content.skills.hunter

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.enums.enum
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.ui.IfModalDrag
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfModalDrag
import org.rsmod.api.script.onIfOpen
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpHeldU
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HuntsmansKitScript : PluginScript() {
    private val storable: Set<Int> =
        enum<Int, ItemServerType>("huntsmans_kit_storable").values.filterNotNull().mapTo(HashSet()) { it.id }

    private val Player.kit: Inventory
        get() = invMap.getOrPut(INV)

    private var ProtectedAccess.quantity: Int by intVarBit("varbit.ii_elnock_storage_selectedquantity")

    override fun ScriptContext.startup() {
        onOpHeld1(KIT) { view() }
        onOpHeld2(KIT) { fill() }
        onOpHeld3(KIT) { empty() }
        onOpHeld5(KIT) { destroy(it) }
        onOpHeldU(KIT) { store(it.second) }
        onIfOpen(MAIN) { player.startInvTransmit(player.kit) }
        onIfClose(MAIN) { player.stopInvTransmit(player.kit) }
        onIfModalButton(MAIN_ITEMS) { withdrawButton(it) }
        onIfModalButton(SIDE_ITEMS) { depositButton(it) }
        onIfModalDrag(MAIN_ITEMS) { rearrange(player.kit, it) }
        onIfModalDrag(SIDE_ITEMS) { rearrange(inv, it) }
        onIfModalButton("component.huntsmans_kit:fill") { fill() }
        onIfModalButton("component.huntsmans_kit:empty") { empty() }
        onIfModalButton("component.huntsmans_kit:1") { quantity = 0 }
        onIfModalButton("component.huntsmans_kit:5") { quantity = 1 }
        onIfModalButton("component.huntsmans_kit:all") { quantity = 2 }
        onIfModalButton("component.huntsmans_kit:x") { quantity = 3 }
    }

    // UNVERIFIED: how the kit opens and its events (Leagues captures only)
    private fun ProtectedAccess.view() {
        player.startInvTransmit(player.kit)
        ifOpenMainSidePair(MAIN, SIDE)
        ifSetEvents(MAIN_ITEMS, 0 until player.kit.size, *ITEM_EVENTS)
        ifSetEvents(SIDE_ITEMS, inv.indices, *ITEM_EVENTS)
    }

    private fun ProtectedAccess.store(type: ItemServerType) {
        if (type.id == KIT.asRSCM(RSCMType.OBJ)) {
            mes("The Huntsman's Kit cannot hold itself! How weird would that be?")
            return
        }
        // UNVERIFIED: every item like the one used goes in (Leagues captures only)
        deposit(type.id, Int.MAX_VALUE)
    }

    private fun ProtectedAccess.fill() {
        val kept = inv.mapNotNull { it?.id }.distinct().filter { it in storable }
        if (kept.isEmpty()) {
            // UNVERIFIED: the line (guess)
            mes("You have nothing that can be stored in the huntsman's kit.")
            return
        }
        // UNVERIFIED: the line (guess)
        if (kept.sumOf { move(inv, player.kit, it, Int.MAX_VALUE) } == 0) mes("Your huntsman's kit is full.")
    }

    private fun ProtectedAccess.empty() {
        val kit = player.kit
        if (kit.isEmpty()) {
            // UNVERIFIED: the line (guess)
            mes("Your huntsman's kit is empty.")
            return
        }
        for (slot in kit.indices.reversed()) {
            val obj = kit[slot] ?: continue
            move(kit, inv, obj.id, obj.count)
        }
    }

    private suspend fun ProtectedAccess.withdrawButton(event: IfModalButton) {
        val obj = player.kit[event.comsub] ?: return
        if (event.op == IfButtonOp.Op10) {
            objExamine(player.kit, event.comsub)
            return
        }
        move(player.kit, inv, obj.id, count(event.op))
    }

    private suspend fun ProtectedAccess.depositButton(event: IfModalButton) {
        val obj = inv[event.comsub] ?: return
        if (event.op == IfButtonOp.Op10) {
            objExamine(inv, event.comsub)
            return
        }
        deposit(obj.id, count(event.op))
    }

    private fun ProtectedAccess.deposit(obj: Int, count: Int): Int {
        if (obj !in storable) {
            // UNVERIFIED: the line (guess)
            mes("You can't store that in the huntsman's kit.")
            return 0
        }
        val moved = move(inv, player.kit, obj, count)
        // UNVERIFIED: the line (guess)
        if (moved == 0) mes("Your huntsman's kit is full.")
        return moved
    }

    private suspend fun ProtectedAccess.destroy(event: HeldObjEvents.Op5) {
        val header = event.type.param(params.destroy_note_title)
        val text = if (player.kit.isEmpty()) DESTROY_EMPTY else event.type.param(params.destroy_note_desc)
        if (!confirmDestroy(KIT, event.obj.count, header, text)) return
        if (invDel(event.inventory, KIT, count = event.obj.count, slot = event.slot).failure) return
        player.kit.fillNulls()
    }

    private fun ProtectedAccess.rearrange(items: Inventory, drag: IfModalDrag) {
        val from = drag.selectedSlot ?: return
        val into = drag.targetSlot ?: return
        if (from !in items.indices || into !in items.indices || items[from] == null) return
        invMoveToSlot(items, items, from, into)
    }

    private fun Inventory.held(id: Int): Int = sumOf { obj -> obj?.takeIf { it.id == id }?.count ?: 0 }

    private fun ProtectedAccess.move(from: Inventory, into: Inventory, id: Int, count: Int): Int {
        val before = from.held(id)
        for (slot in from.indices.reversed()) {
            val moved = before - from.held(id)
            if (moved >= count) break
            val held = from[slot] ?: continue
            if (held.id != id) continue
            invMoveFromSlot(from = from, into = into, fromSlot = slot, count = minOf(count - moved, held.count), strict = false)
        }
        return before - from.held(id)
    }

    // UNVERIFIED: the amount of each option (Leagues captures only)
    private suspend fun ProtectedAccess.count(op: IfButtonOp): Int =
        when (op) {
            IfButtonOp.Op1 ->
                when (quantity) {
                    1 -> 5
                    2 -> Int.MAX_VALUE
                    3 -> countDialog()
                    else -> 1
                }
            IfButtonOp.Op3 -> 5
            IfButtonOp.Op4 -> countDialog()
            IfButtonOp.Op5 -> Int.MAX_VALUE
            else -> 1
        }

    private companion object {
        const val KIT = "obj.huntsmans_kit"
        const val INV = "inv.huntsmans_kit"
        const val MAIN = "interface.huntsmans_kit"
        const val SIDE = "interface.huntsmans_kit_side"
        const val MAIN_ITEMS = "component.huntsmans_kit:items"
        const val SIDE_ITEMS = "component.huntsmans_kit_side:items"
        const val DESTROY_EMPTY = "Your Huntsman's Kit is currently empty, but it can be hard to replace."
        val ITEM_EVENTS =
            arrayOf(
                IfEvent.Op1,
                IfEvent.Op2,
                IfEvent.Op3,
                IfEvent.Op4,
                IfEvent.Op5,
                IfEvent.Op10,
                IfEvent.Depth1,
                IfEvent.DragTarget,
            )
    }
}
