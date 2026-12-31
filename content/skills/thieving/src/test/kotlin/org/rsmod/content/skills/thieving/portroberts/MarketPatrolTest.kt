package org.rsmod.content.skills.thieving.portroberts

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MarketPatrolTest {
    @Test
    fun `each stall is watched by one guard for ten ticks and then free for twenty`() {
        for (stop in 0 until STALLS) {
            val watched = (0 until ROUND_TICKS).filter { MarketPatrol.isWatched(stop, it) }
            val guarded =
                (0 until ROUND_TICKS).filter { tick ->
                    (0 until GUARDS).count { MarketPatrol.stop(it, tick, STALLS) == stop } == 1
                }

            assertEquals(guarded, watched)
            assertEquals(setOf(stop % 3 * 10), watched.map { it % 30 / 10 * 10 }.toSet())
            assertEquals(30, watched.size)
        }
    }

    private companion object {
        const val STALLS = 9
        const val GUARDS = 3
        const val ROUND_TICKS = 90
    }
}
