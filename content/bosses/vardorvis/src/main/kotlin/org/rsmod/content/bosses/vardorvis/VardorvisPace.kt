package org.rsmod.content.bosses.vardorvis

// Health is a fraction, as the awakened boss changes at the same shares of its doubled health.
internal object VardorvisPace {
    const val SPECIALS_HP: Double = 570.0 / 700
    const val SECOND_HEAD_HP: Double = 0.5
    const val ENRAGE_HP: Double = 0.33

    fun axeInterval(hp: Double, awakened: Boolean): Int = if (awakened || hp <= ENRAGE_HP) 8 else 13

    // UNVERIFIED: 27 to 31 ticks fit the captures of the normal fight.
    fun dashInterval(awakened: Boolean): Int = if (awakened) 24 else 30

    // The head joins the first normal attack after this many ticks.
    // UNVERIFIED: the ranges. The captures only show at which attacks it came.
    fun headGazeInterval(hp: Double, awakened: Boolean): IntRange =
        if (hp > ENRAGE_HP) {
            if (awakened) 12..13 else 14..18
        } else {
            if (awakened) 5..6 else 9..13
        }
}
