package org.rsmod.content.minigames.pyramidplunder

import org.rsmod.map.CoordGrid

/**
 * A speartrap lies across the only way into a room, spanning the rectangle from [southWest] to
 * [northEast]. The room's [entry] decides which way it is crossed. An invisible wall runs through
 * the middle of the trap and its outer lanes are inside the corridor's walls.
 */
internal class SpeartrapCrossing(
    private val southWest: CoordGrid,
    private val northEast: CoordGrid,
    private val entry: CoordGrid,
) {
    private val crossedNorthSouth = entry.z !in southWest.z..northEast.z

    operator fun contains(coords: CoordGrid): Boolean =
        coords.level == southWest.level &&
            coords.x in southWest.x..northEast.x &&
            coords.z in southWest.z..northEast.z

    /** The tile behind the trap. From on top of the trap, that is the side away from [entry]. */
    fun across(from: CoordGrid): CoordGrid =
        if (crossedNorthSouth) {
            val z = crossed(from.z, southWest.z, northEast.z, entry.z)
            CoordGrid(from.x.coerceIn(southWest.x + 1, northEast.x - 1), z, from.level)
        } else {
            val x = crossed(from.x, southWest.x, northEast.x, entry.x)
            CoordGrid(x, from.z.coerceIn(southWest.z + 1, northEast.z - 1), from.level)
        }

    /** The lane of the trap next to [across], on the far side of the invisible wall. */
    fun lastLane(across: CoordGrid): CoordGrid =
        CoordGrid(
            across.x.coerceIn(southWest.x, northEast.x),
            across.z.coerceIn(southWest.z, northEast.z),
            across.level,
        )

    private fun crossed(from: Int, low: Int, high: Int, entry: Int): Int {
        val start = if (from in low..high) entry else from
        return if (start > high) low - 1 else high + 1
    }
}
