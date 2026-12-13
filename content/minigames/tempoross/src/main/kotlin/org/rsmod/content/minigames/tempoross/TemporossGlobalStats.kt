package org.rsmod.content.minigames.tempoross

import jakarta.inject.Singleton

/**
 * Server-wide Tempoross totals for the Spirit Angler stats board. OSRS keeps these in its global
 * database; this server has no cross-world stats table yet, so the values cover every kill seen by
 * this process.
 */
@Singleton
class TemporossGlobalStats {
    var totalSubdues: Int = 0
        private set

    var fastestTicks: Int = 0
        private set

    fun recordSubdue(ticks: Int) {
        totalSubdues += 1
        if (ticks > 0 && (fastestTicks == 0 || ticks < fastestTicks)) {
            fastestTicks = ticks
        }
    }
}
