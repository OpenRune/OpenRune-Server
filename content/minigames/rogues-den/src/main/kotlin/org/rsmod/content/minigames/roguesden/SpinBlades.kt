package org.rsmod.content.minigames.roguesden

import org.rsmod.map.CoordGrid

/**
 * Two blades that chase each other around the corridors in the north-east, anticlockwise and half a
 * lap apart. They take turns moving one and two tiles a tick, which adds up to a lap in 40 ticks.
 */
internal enum class SpinBlades(val npc: String, private val headStart: Int) {
    First("npc.roguesden_trap_floor_spinningblades_0", headStart = 0),
    Second("npc.roguesden_trap_floor_spinningblades_1", headStart = LAP_TILES / 2);

    fun tileAt(clock: Int): CoordGrid = lapTile(stepsBy(clock))

    /** Whether the blade passes over [tile] in the tick that leads up to [clock]. */
    fun sweeps(tile: CoordGrid, clock: Int): Boolean =
        (stepsBy(clock - 1) + 1..stepsBy(clock)).any { lapTile(it) == tile }

    private fun stepsBy(clock: Int): Int = (clock * 3).floorDiv(2) + 1 + headStart

    private companion object {
        const val SIDE = LAP_TILES / 4
        val NORTH_WEST = CoordGrid(3044, 5105, level = 1)

        fun lapTile(steps: Int): CoordGrid {
            val along = steps.mod(LAP_TILES)
            val offset = along % SIDE
            return when (along / SIDE) {
                0 -> NORTH_WEST.translateZ(-offset)
                1 -> NORTH_WEST.translate(offset, -SIDE)
                2 -> NORTH_WEST.translate(SIDE, offset - SIDE)
                else -> NORTH_WEST.translateX(SIDE - offset)
            }
        }
    }
}

private const val LAP_TILES = 60
