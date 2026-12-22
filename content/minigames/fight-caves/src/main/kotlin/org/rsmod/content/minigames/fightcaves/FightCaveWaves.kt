package org.rsmod.content.minigames.fightcaves

/**
 * Waves count up in a fixed "currency": each npc is worth one more than two of the tier below, and
 * a wave spends its own number from the dearest tier down, on at most two of each.
 */
internal object FightCaveWaves {
    private class Tier(val worth: Int, val first: FightCaveNpc, val second: FightCaveNpc)

    private val TIERS =
        listOf(
            Tier(31, FightCaveNpc.KET_ZEK, FightCaveNpc.KET_ZEK_ALT),
            Tier(15, FightCaveNpc.YT_MEJKOT, FightCaveNpc.YT_MEJKOT_ALT),
            Tier(7, FightCaveNpc.TOK_XIL, FightCaveNpc.TOK_XIL_ALT),
            Tier(3, FightCaveNpc.TZ_KEK, FightCaveNpc.TZ_KEK_ALT),
            Tier(1, FightCaveNpc.TZ_KIH, FightCaveNpc.TZ_KIH_ALT),
        )

    fun npcs(wave: Int): List<FightCaveNpc> {
        if (wave == FightCaves.FINAL_WAVE) return listOf(FightCaveNpc.TZTOK_JAD)
        var left = wave
        return buildList {
            for (tier in TIERS) {
                val count = left / tier.worth
                if (count >= 1) add(tier.first)
                if (count >= 2) add(tier.second)
                left -= count * tier.worth
            }
        }
    }
}
