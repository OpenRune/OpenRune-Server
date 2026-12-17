package org.rsmod.content.bosses.royaltitans

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

internal object TwinflameStaffRefs {
    const val STAFF = "obj.twinflame_staff"
    const val BATTLESTAFF = "obj.battlestaff"
    const val ICE_CROWN = "obj.twinflame_piece_1"
    const val FIRE_CROWN = "obj.twinflame_piece_2"
    const val INSPECT_TEXT =
        "A powerful staff that can cast two bolt, blast or wave spells at once. Prioritises " +
            "casting spells that match your foe's elemental weakness and gives a 10% accuracy " +
            "and damage bonus for Standard Spellbook spells."
}

internal class TwinflameStaffCreation(
    battlestaffName: String = TwinflameStaffRefs.BATTLESTAFF,
    fireCrownName: String = TwinflameStaffRefs.FIRE_CROWN,
    iceCrownName: String = TwinflameStaffRefs.ICE_CROWN,
    staffName: String = TwinflameStaffRefs.STAFF,
) {
    private val ingredientIds =
        listOf(
            battlestaffName.asRSCM(RSCMType.OBJ),
            fireCrownName.asRSCM(RSCMType.OBJ),
            iceCrownName.asRSCM(RSCMType.OBJ),
        )
    private val staffObj = InvObj(staffName, 1)

    fun canCreate(inv: Inventory): Boolean = plan(inv) != null

    fun create(inv: Inventory): Boolean {
        val plan = plan(inv) ?: return false
        for ((slot, remaining) in plan.removals) {
            val obj = inv[slot] ?: continue
            inv[slot] = if (remaining <= 0) null else obj.copy(count = remaining)
        }
        inv[plan.outputSlot] = staffObj
        return true
    }

    private fun plan(inv: Inventory): CreationPlan? {
        val chosenSlots = IntArray(ingredientIds.size) { -1 }
        for ((index, id) in ingredientIds.withIndex()) {
            var singleSlot = -1
            var anySlot = -1
            for (slot in 0 until inv.size) {
                val obj = inv[slot] ?: continue
                if (obj.id != id || obj.count <= 0) continue
                if (anySlot < 0) {
                    anySlot = slot
                }
                if (obj.count == 1) {
                    singleSlot = slot
                    break
                }
            }
            val slot = if (singleSlot >= 0) singleSlot else anySlot
            if (slot < 0) {
                return null
            }
            chosenSlots[index] = slot
        }
        val removals =
            chosenSlots.map { slot ->
                val count = inv[slot]?.count ?: 0
                slot to (count - 1)
            }
        val freedSlot = removals.firstOrNull { (_, remaining) -> remaining <= 0 }?.first
        val outputSlot = freedSlot ?: inv.indexOfFirst { it == null }
        if (outputSlot < 0) {
            return null
        }
        return CreationPlan(removals, outputSlot)
    }

    private data class CreationPlan(
        val removals: List<Pair<Int, Int>>,
        val outputSlot: Int,
    )
}
