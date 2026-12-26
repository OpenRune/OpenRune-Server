package org.rsmod.content.skills.sailing

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.game.entity.Player
import org.rsmod.game.worldentity.WorldEntity

/** What a filled keg aboard does for its boat (Wiki: Keg (facility)). */
public object KegBonuses {
    private const val HORIZONS_XP = 1.025
    private const val TRAWLERS_CHANCE = 0.05

    private val PERILDANCE_ID: Int by lazy { "loc.sailing_keg_perildance_bitter".asRSCM(RSCMType.LOC) }
    private val TRAWLERS_ID: Int by lazy { "loc.sailing_keg_trawlers_trust".asRSCM(RSCMType.LOC) }
    private val HORIZONS_ID: Int by lazy { "loc.sailing_keg_horizons_lure".asRSCM(RSCMType.LOC) }

    /** Perildance Bitter: the boat's cannons hit one higher. */
    public fun cannonMaxHit(boat: Boat): Int = if (has(boat.entity, PERILDANCE_ID)) 1 else 0

    /** Trawler's Trust: a 5% chance of an extra fish while trawling. */
    public fun trawlingExtraFishChance(boat: Boat): Double = if (has(boat.entity, TRAWLERS_ID)) TRAWLERS_CHANCE else 0.0

    /** Horizon's Lure: 2.5% more Sailing experience from everything done aboard. */
    public fun sailingXp(player: Player, xp: Double): Double = if (has(player.worldEntity, HORIZONS_ID)) xp * HORIZONS_XP else xp

    public fun sailingXp(player: Player, xp: Int): Double = sailingXp(player, xp.toDouble())

    private fun has(entity: WorldEntity?, loc: Int): Boolean = entity?.deckLocs?.any { it.id == loc } == true
}
