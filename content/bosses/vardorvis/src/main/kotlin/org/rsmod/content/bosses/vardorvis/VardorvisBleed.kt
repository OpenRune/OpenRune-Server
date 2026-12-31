package org.rsmod.content.bosses.vardorvis

import org.rsmod.map.CoordGrid

// Damage shows a tick after it is due: 6, 11 and 16 ticks after the axe, and two ticks after every
// tick the player ran. Walking is free.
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
        private const val INTERVAL = 5
    }
}
