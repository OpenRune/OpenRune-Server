package org.rsmod.content.skills.thieving.portroberts

/**
 * The market guards visit the stalls in turn, three stalls apart, and move on together every ten
 * ticks. A stall counts as watched from the tick a guard sets off for it until they leave it.
 */
internal object MarketPatrol {
    const val WATCH_TICKS = 10
    const val STALLS_APART = 3

    fun stop(guard: Int, tick: Int, stops: Int): Int =
        (tick / WATCH_TICKS + guard * STALLS_APART) % stops

    fun isWatched(stop: Int, tick: Int): Boolean =
        (stop - tick / WATCH_TICKS).mod(STALLS_APART) == 0
}
