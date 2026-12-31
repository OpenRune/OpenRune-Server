package org.rsmod.content.skills.sailing.seacombat

import org.rsmod.content.skills.sailing.BoatType

/** A hull's defence against sea creatures: its level and its bonus against each kind of attack. */
public data class HullDefence(
    val level: Int,
    val stab: Int,
    val slash: Int,
    val crush: Int,
    val lightRanged: Int,
    val standardRanged: Int,
    val heavyRanged: Int,
    val magic: Int,
) {
    public fun against(style: SeaAttackStyle): Int =
        when (style) {
            SeaAttackStyle.Melee -> maxOf(stab, slash, crush)
            SeaAttackStyle.Stab -> stab
            SeaAttackStyle.Crush -> crush
            SeaAttackStyle.Magic -> magic
        }
}

/**
 * Each hull's defence, by boat type and hull tier (wooden, oak, teak, mahogany, camphor, ironwood,
 * rosewood), from the OSRS Wiki's Boat combat page: the cache's sailing tables carry no defence.
 * A sloop's bonuses are the skiff's, its levels 5 higher.
 */
public object BoatDefence {
    private val RAFT =
        listOf(
            HullDefence(1, 24, 11, 6, 26, 13, 4, 9),
            HullDefence(5, 34, 16, 9, 37, 19, 6, 13),
            HullDefence(10, 48, 23, 13, 52, 27, 9, 19),
            HullDefence(15, 68, 33, 19, 73, 38, 13, 27),
            HullDefence(20, 96, 47, 27, 103, 54, 19, 38),
            HullDefence(25, 135, 66, 38, 145, 76, 27, 54),
            HullDefence(30, 189, 93, 54, 203, 107, 38, 76),
        )

    private val SKIFF =
        listOf(
            HullDefence(10, 26, 19, 13, 28, 17, 8, 16),
            HullDefence(20, 37, 27, 19, 40, 24, 12, 23),
            HullDefence(30, 52, 38, 27, 56, 34, 17, 33),
            HullDefence(40, 73, 54, 38, 79, 48, 24, 47),
            HullDefence(50, 103, 76, 54, 111, 68, 34, 66),
            HullDefence(60, 145, 107, 76, 156, 96, 48, 93),
            HullDefence(70, 203, 150, 107, 219, 135, 68, 131),
        )

    private val SLOOP = SKIFF.map { it.copy(level = it.level + 5) }

    public fun of(type: BoatType, hullTier: Int): HullDefence {
        val tiers =
            when (type) {
                BoatType.Raft -> RAFT
                BoatType.Skiff -> SKIFF
                BoatType.Sloop -> SLOOP
            }
        return tiers[hullTier.coerceIn(tiers.indices)]
    }
}
