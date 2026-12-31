package org.rsmod.content.bosses.vardorvis

import org.rsmod.game.entity.Npc

internal object VardorvisScaling {
    private const val AWAKENED_ATTACK = 420

    // Strength rises and defence falls in a line with the health lost.
    fun apply(npc: Npc) {
        val hp = (npc.hitpoints.toDouble() / npc.baseHitpointsLvl).coerceIn(0.0, 1.0)
        if (npc.vars["varn.awakened_state"] == 1) {
            npc.attackLvl = AWAKENED_ATTACK
            npc.strengthLvl = lerp(empty = 522, full = 391, hp)
            npc.defenceLvl = lerp(empty = 181, full = 268, hp)
        } else {
            npc.strengthLvl = lerp(empty = 360, full = 270, hp)
            npc.defenceLvl = lerp(empty = 145, full = 215, hp)
        }
    }

    private fun lerp(empty: Int, full: Int, hp: Double): Int = (empty + (full - empty) * hp).toInt()
}
