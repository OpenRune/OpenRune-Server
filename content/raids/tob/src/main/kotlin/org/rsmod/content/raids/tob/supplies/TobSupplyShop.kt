package org.rsmod.content.raids.tob.supplies

/** How many of a supply a raider can buy (tsps `buy`): capped by points, never part of one. */
object TobSupplyShop {
    sealed class Plan {
        data class Buy(val amount: Int) : Plan()

        data object OutOfStock : Plan()

        data object TooFewPoints : Plan()

        data object Nothing : Plan()
    }

    fun plan(requested: Int, cost: Int, points: Int, limited: Boolean, inStock: Boolean): Plan {
        if (requested < 1 || cost < 1) return Plan.Nothing
        if (limited && !inStock) return Plan.OutOfStock
        val wanted = if (limited) 1 else requested
        if (points < cost) return Plan.TooFewPoints
        return Plan.Buy(minOf(wanted, points / cost))
    }

    /** Points left after [bought] of a supply, which can't go below nothing. */
    fun spend(points: Int, cost: Int, bought: Int): Int = maxOf(0, points - cost * bought)
}
