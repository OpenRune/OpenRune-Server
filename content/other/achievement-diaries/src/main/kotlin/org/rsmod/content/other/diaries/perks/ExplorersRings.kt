package org.rsmod.content.other.diaries.perks

import org.rsmod.api.player.output.UpdateRun
import org.rsmod.api.player.protect.ProtectedAccess

internal object ExplorersRings {
    const val ELITE = "obj.lumbridge_ring_elite"
    const val ENERGY_USES = "varbit.lumbridge_energy_restore"
    const val ALCHEMY_USES = "varbit.lumbridge_free_alchs"
    const val DAILY_ALCHEMY = 30
    val WITH_FUNCTIONS_MENU = listOf("obj.lumbridge_ring_medium", "obj.lumbridge_ring_hard", ELITE)
    val ALL = listOf("obj.lumbridge_ring_easy") + WITH_FUNCTIONS_MENU

    private const val ENERGY_PER_PERCENT = 100
    private const val MAX_ENERGY = 10_000

    fun ProtectedAccess.checkEnergy(ring: String) {
        val left = (dailyUses(ring) - DiaryDailies.used(player, ENERGY_USES)).coerceAtLeast(0)
        mes("You have $left energy restores left today.")
    }

    fun ProtectedAccess.checkRing(ring: String) {
        checkEnergy(ring)
        val casts = DAILY_ALCHEMY - DiaryDailies.used(player, ALCHEMY_USES)
        mes("You have $casts free casts left today.")
    }

    fun ProtectedAccess.restoreEnergy(ring: String) {
        if (player.runEnergy >= MAX_ENERGY) {
            mes("You are already at full run energy.")
            return
        }
        if (DiaryDailies.used(player, ENERGY_USES) >= dailyUses(ring)) {
            mes("You have already used all of today's charges.")
            return
        }
        DiaryDailies.use(player, ENERGY_USES)
        val percent = if (ring == ELITE) 100 else 50
        player.runEnergy = (player.runEnergy + percent * ENERGY_PER_PERCENT).coerceAtMost(MAX_ENERGY)
        UpdateRun.energy(player, player.runEnergy)
        checkEnergy(ring)
    }

    private fun dailyUses(ring: String): Int =
        when (ring) {
            "obj.lumbridge_ring_easy" -> 2
            "obj.lumbridge_ring_hard" -> 4
            else -> 3
        }
}
