package org.rsmod.content.minigames.tempoross

import org.rsmod.api.player.stat.fishingLvl
import org.rsmod.api.player.stat.strengthLvl
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.game.entity.Player

internal object TemporossHarpoons {
    enum class Tier(val low: Int, val high: Int) {
        Standard(170, 255),
        Dragon(178, 267),
        Crystal(187, 280),
    }

    data class Harpoon(
        val obj: String?,
        val tier: Tier,
        val infernal: Boolean = false,
        val crystal: Boolean = false,
    )

    private data class Candidate(val obj: String, val tier: Tier, val infernal: Boolean, val crystal: Boolean)

    private val CANDIDATES: List<Candidate> =
        listOf(
            Candidate(
                TemporossConstants.CRYSTAL_HARPOON_CHARGED,
                Tier.Crystal,
                infernal = false,
                crystal = true,
            ),
            Candidate(
                TemporossConstants.CRYSTAL_HARPOON,
                Tier.Crystal,
                infernal = false,
                crystal = true,
            ),
            Candidate(
                TemporossConstants.INFERNAL_HARPOON,
                Tier.Dragon,
                infernal = true,
                crystal = false,
            ),
            Candidate(
                "obj.infernal_harpoon_empty",
                Tier.Dragon,
                infernal = false,
                crystal = false,
            ),
            Candidate(
                TemporossConstants.CRYSTAL_HARPOON_INACTIVE,
                Tier.Dragon,
                infernal = false,
                crystal = false,
            ),
            Candidate(TemporossConstants.DRAGON_HARPOON, Tier.Dragon, false, false),
            Candidate(TemporossConstants.BARB_TAIL_HARPOON, Tier.Standard, false, false),
            Candidate(TemporossConstants.HARPOON, Tier.Standard, false, false),
        )

    fun find(player: Player): Harpoon? {
        for (candidate in CANDIDATES) {
            if (candidate.obj in player.worn || candidate.obj in player.inv) {
                return Harpoon(candidate.obj, candidate.tier, candidate.infernal, candidate.crystal)
            }
        }
        if (canBarehand(player)) {
            return Harpoon(null, Tier.Standard)
        }
        return null
    }

    fun canBarehand(player: Player): Boolean =
        player.fishingLvl >= 55 &&
            player.strengthLvl >= 35 &&
            player.vars["varbit.brut_fishing_s"] >= 1

    fun tierFor(obj: String): Tier? = CANDIDATES.firstOrNull { it.obj == obj }?.tier

    fun catchChance(level: Int, tier: Tier): Int {
        val value = 1 + tier.low + (tier.high - tier.low) * (level.coerceIn(1, 99) - 1) / 98
        return value.coerceAtMost(256)
    }

    fun animation(harpoon: Harpoon): String =
        if (harpoon.obj == null) {
            TemporossConstants.BAREHAND_ANIM
        } else {
            TemporossConstants.HARPOON_ANIM
        }
}
