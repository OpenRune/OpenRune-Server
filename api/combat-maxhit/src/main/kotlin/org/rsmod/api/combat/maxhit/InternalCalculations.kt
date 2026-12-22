package org.rsmod.api.combat.maxhit

internal const val PERCENT_SCALE: Int = 1000

internal fun scaleByPercent(base: Int, multiplier: Int): Int = (base * multiplier) / PERCENT_SCALE

// The epsilon prevents floating-point error from rounding an exact scaled multiplier down.
internal fun safePercentScale(multiplier: Double): Int =
    ((multiplier * PERCENT_SCALE) + 0.00001).toInt()
