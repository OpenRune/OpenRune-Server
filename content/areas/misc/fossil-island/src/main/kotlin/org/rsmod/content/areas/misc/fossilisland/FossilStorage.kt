package org.rsmod.content.areas.misc.fossilisland

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.table.FossilIslandFossilRow
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The fossil storage crates. The client draws the list by itself from the storage varbits. */
class FossilStorage : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.fossil_storage_crate1") { openStorage() }
        onOpLoc1("loc.fossil_storage_crate2") { openStorage() }
        onIfModalButton("component.fossil_storage:list") { button ->
            val fossil = Fossils.all.getOrNull(button.comsub) ?: return@onIfModalButton
            if (button.op == IfButtonOp.Op10) {
                mes(fossil.fossil.examine)
            } else {
                withdraw(fossil, amount(button.op) ?: return@onIfModalButton)
            }
        }
        onIfModalButton("component.fossil_storage_inv:inv") { button ->
            val obj = inv[button.comsub] ?: return@onIfModalButton
            if (button.op == IfButtonOp.Op10) {
                mes(getInvObj(obj).examine)
                return@onIfModalButton
            }
            val fossil = Fossils.of(obj) ?: return@onIfModalButton
            deposit(fossil, amount(button.op) ?: return@onIfModalButton)
        }
        onIfModalButton("component.fossil_storage:inv2chest") { depositAll() }
        onIfModalButton("component.fossil_storage:chest2inv") { withdrawAll() }
    }

    private fun ProtectedAccess.openStorage() {
        soundSynth("synth.pillory_success")
        ifOpenMainSidePair("interface.fossil_storage", "interface.fossil_storage_inv")
        ifSetEvents("component.fossil_storage:list", 0 until Fossils.all.size, *ITEM_OPS)
        ifSetEvents("component.fossil_storage_inv:inv", inv.indices, *ITEM_OPS)
        interfaceInvInit(
            inv = inv,
            target = "component.fossil_storage_inv:inv",
            objRowCount = 4,
            objColCount = 7,
            op1 = "Deposit 1",
            op2 = "Deposit 5",
            op3 = "Deposit 10",
            op4 = "Deposit All",
            op5 = "Deposit X",
        )
    }

    private suspend fun ProtectedAccess.amount(op: IfButtonOp): Int? =
        when (op) {
            IfButtonOp.Op1 -> 1
            IfButtonOp.Op2 -> 5
            IfButtonOp.Op3 -> 10
            IfButtonOp.Op4 -> Int.MAX_VALUE
            IfButtonOp.Op5 -> countDialog()
            else -> null
        }

    fun ProtectedAccess.withdraw(fossil: FossilIslandFossilRow, amount: Int) {
        val moved = takeOut(fossil, amount)
        if (moved > 0) {
            mes("You withdraw ${fossil.fossil.name} x $moved.")
        }
    }

    fun ProtectedAccess.deposit(fossil: FossilIslandFossilRow, amount: Int) {
        val moved = putIn(fossil, amount)
        if (moved > 0) {
            mes("You store ${fossil.fossil.name} x $moved.")
        }
    }

    fun ProtectedAccess.withdrawAll() {
        for (fossil in Fossils.all) {
            takeOut(fossil, Int.MAX_VALUE)
        }
    }

    fun ProtectedAccess.depositAll() {
        for (fossil in Fossils.all) {
            putIn(fossil, Int.MAX_VALUE)
        }
    }

    private fun ProtectedAccess.takeOut(fossil: FossilIslandFossilRow, amount: Int): Int {
        val stored = vars[fossil.storageVarbit]
        val moved = minOf(amount, stored, inv.freeSpace())
        if (moved <= 0 || invAdd(inv, fossil.fossilGameval, moved).failure) {
            return 0
        }
        vars[fossil.storageVarbit] = stored - moved
        return moved
    }

    private fun ProtectedAccess.putIn(fossil: FossilIslandFossilRow, amount: Int): Int {
        val stored = vars[fossil.storageVarbit]
        val moved = minOf(amount, inv.count(fossil.fossilGameval), STORAGE_LIMIT - stored)
        if (moved <= 0 || invDel(inv, fossil.fossilGameval, moved).failure) {
            return 0
        }
        vars[fossil.storageVarbit] = stored + moved
        return moved
    }

    private companion object {
        const val STORAGE_LIMIT = 1023

        val ITEM_OPS =
            arrayOf(
                IfEvent.Op1,
                IfEvent.Op2,
                IfEvent.Op3,
                IfEvent.Op4,
                IfEvent.Op5,
                IfEvent.Op10,
            )
    }
}
