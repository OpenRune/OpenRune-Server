package org.rsmod.content.minigames.mixology

internal data class PotionRates(
    val index: Int,
    val mox: Int,
    val aga: Int,
    val lye: Int,
    val xp: Int,
    val resin: Resin,
)

internal data class Resin(val mox: Int = 0, val aga: Int = 0, val lye: Int = 0) {
    operator fun plus(other: Resin) = Resin(mox + other.mox, aga + other.aga, lye + other.lye)

    fun doubledIf(digweed: Boolean) = if (digweed) Resin(mox * 2, aga * 2, lye * 2) else this

    fun scaled(tenths: Int) = Resin(mox * tenths / 10, aga * tenths / 10, lye * tenths / 10)
}

internal data class Order(val type: Int, val modifier: Int) {
    val open: Boolean
        get() = type != 0

    companion object {
        val NONE = Order(0, 0)
    }
}

internal data class CarriedPotion(val index: Int, val modifier: Int, val digweed: Boolean)

internal data class OrderCandidate(val index: Int, val level: Int, val weight: Int)

internal data class Deposit(val potion: CarriedPotion, val order: Int?)

internal data class HandIn(
    val deposits: List<Deposit>,
    val ordersFilled: Int,
    val xp: Double,
    val resin: Resin,
)

internal object OrderFormulas {
    const val ORDER_COUNT = 3
    const val MODIFIER_COUNT = 3
    const val UNORDERED_XP_DIVISOR = 3.0
    const val UNORDERED_RESIN = 10
    const val BONUS_TWO_ORDERS_TENTHS = 12
    const val BONUS_THREE_ORDERS_TENTHS = 14

    fun match(orders: List<Order>, carried: List<CarriedPotion>): List<Deposit> {
        val taken = BooleanArray(orders.size)
        val filled = mutableListOf<Deposit>()
        for (potion in carried) {
            val slot =
                orders.indices.firstOrNull { slot ->
                    !taken[slot] &&
                        orders[slot].open &&
                        orders[slot].type == potion.index &&
                        orders[slot].modifier == potion.modifier
                } ?: continue
            taken[slot] = true
            filled += Deposit(potion, slot)
        }
        if (filled.isNotEmpty()) return filled
        val first = carried.firstOrNull() ?: return emptyList()
        return listOf(Deposit(first, null))
    }

    fun handIn(deposits: List<Deposit>, rates: (Int) -> PotionRates): HandIn {
        var xp = 0.0
        var resin = Resin()
        var filled = 0
        for ((potion, order) in deposits) {
            val rate = rates(potion.index)
            val digweed = if (potion.digweed) 2 else 1
            if (order != null) {
                filled++
                xp += rate.xp * digweed
                resin += rate.resin.doubledIf(potion.digweed)
            } else {
                xp += rate.xp / UNORDERED_XP_DIVISOR * digweed
                resin += unorderedResin(rate).doubledIf(potion.digweed)
            }
        }
        val bonus =
            when (filled) {
                2 -> BONUS_TWO_ORDERS_TENTHS
                3 -> BONUS_THREE_ORDERS_TENTHS
                else -> 10
            }
        return HandIn(deposits, filled, xp, resin.scaled(bonus))
    }

    fun unorderedResin(rate: PotionRates): Resin =
        when {
            rate.lye > 0 -> Resin(lye = UNORDERED_RESIN)
            rate.aga > 0 -> Resin(aga = UNORDERED_RESIN)
            else -> Resin(mox = UNORDERED_RESIN)
        }

    fun draw(
        candidates: List<OrderCandidate>,
        level: Int,
        random: (bound: Int) -> Int,
    ): Order {
        val eligible = candidates.filter { it.level <= level && it.weight > 0 }
        val total = eligible.sumOf { it.weight }
        if (total == 0) return Order.NONE
        var roll = random(total)
        val picked = eligible.first { candidate ->
            roll -= candidate.weight
            roll < 0
        }
        return Order(picked.index, 1 + random(MODIFIER_COUNT))
    }

    fun drawAll(
        candidates: List<OrderCandidate>,
        level: Int,
        random: (bound: Int) -> Int,
    ): List<Order> = List(ORDER_COUNT) { draw(candidates, level, random) }
}
