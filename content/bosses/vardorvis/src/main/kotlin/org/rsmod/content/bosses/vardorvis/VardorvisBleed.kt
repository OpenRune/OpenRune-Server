package org.rsmod.content.bosses.vardorvis

import org.rsmod.map.CoordGrid

// Damage shows a tick after it is due: every three ticks, and two ticks after every tick the player
// ran. Walking is free.
internal class VardorvisBleed(private val hitAt: Int, private var tile: CoordGrid) {
    private var bled = 0

    // Called every tick from the one after the axe hit. A strangled player misses calls and then
    // bleeds late.
    fun isDue(clock: Int, coords: CoordGrid): Boolean {
        val total = (clock - hitAt) / INTERVAL
        val ran = coords.chebyshevDistance(tile) > 1
        val due = ran || total > bled
        bled = total
        tile = coords
        return due
    }

    companion object {
        const val DURATION: Int = 14

        // From the wiki. Captures of special worlds show five.
        private const val INTERVAL = 3
    }
}
