package org.rsmod.content.bosses.royaltitans

import kotlin.math.max

internal object RoyalTitansMath {
    private const val FULL_PERCENT = 100

    fun contributionPercent(damage: Int, total: Int): Int {
        if (damage <= 0 || total <= 0) return 0
        return damage * FULL_PERCENT / total
    }

    fun isSubOnePercent(damage: Int, total: Int): Boolean =
        damage > 0 && total > 0 && damage * FULL_PERCENT < total

    fun mainQuantity(base: Int, damage: Int, total: Int): Int {
        if (base <= 0 || damage <= 0 || total <= 0) return 0
        if (isSubOnePercent(damage, total)) return 1
        val percent = contributionPercent(damage, total)
        return max(1, base * percent / FULL_PERCENT)
    }

    fun pageQuantity(base: Int, damage: Int, total: Int): Int {
        if (base <= 0 || damage <= 0 || total <= 0) return 0
        val percent = contributionPercent(damage, total)
        return base * percent / FULL_PERCENT
    }
}
