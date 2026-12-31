package org.rsmod.content.minigames.mixology

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OrderFormulasTest {
    private val rates =
        listOf(
                PotionRates(1, 3, 0, 0, 190, Resin(20, 0, 0)),
                PotionRates(2, 2, 1, 0, 215, Resin(20, 10, 0)),
                PotionRates(3, 2, 0, 1, 240, Resin(20, 0, 10)),
                PotionRates(4, 0, 3, 0, 190, Resin(0, 20, 0)),
                PotionRates(5, 1, 2, 0, 265, Resin(10, 20, 0)),
                PotionRates(6, 0, 2, 1, 290, Resin(0, 20, 10)),
                PotionRates(7, 0, 0, 3, 190, Resin(0, 0, 20)),
                PotionRates(8, 1, 0, 2, 315, Resin(10, 0, 20)),
                PotionRates(9, 0, 1, 2, 340, Resin(0, 10, 20)),
                PotionRates(10, 1, 1, 1, 365, Resin(20, 20, 20)),
            )
            .associateBy { it.index }

    private val candidates =
        listOf(
            OrderCandidate(1, 60, 10),
            OrderCandidate(2, 63, 8),
            OrderCandidate(3, 66, 8),
            OrderCandidate(10, 81, 6),
        )

    private fun handIn(orders: List<Order>, carried: List<CarriedPotion>): HandIn =
        OrderFormulas.handIn(OrderFormulas.match(orders, carried)) { rates.getValue(it) }

    private fun potion(index: Int, modifier: Int = 1, digweed: Boolean = false) =
        CarriedPotion(index, modifier, digweed)

    @Test
    fun `match needs both the potion index and the modifier`() {
        val orders = listOf(Order(4, 2), Order(5, 1), Order.NONE)
        val deposits = OrderFormulas.match(orders, listOf(potion(4, 1), potion(5, 1)))
        assertEquals(1, deposits.size)
        assertEquals(1, deposits.single().order)
        assertEquals(5, deposits.single().potion.index)
    }

    @Test
    fun `each order is filled by at most one potion`() {
        val orders = listOf(Order(4, 1), Order(4, 1), Order.NONE)
        val deposits = OrderFormulas.match(orders, List(3) { potion(4) })
        assertEquals(listOf(0, 1), deposits.map { it.order })
    }

    @Test
    fun `no match deposits only the first potion unordered`() {
        val orders = listOf(Order(1, 1), Order(2, 1), Order(3, 1))
        val deposits = OrderFormulas.match(orders, listOf(potion(4), potion(5)))
        assertEquals(1, deposits.size)
        assertNull(deposits.single().order)
        assertEquals(4, deposits.single().potion.index)
    }

    @Test
    fun `an unordered potion never rides along with ordered ones`() {
        val orders = listOf(Order(4, 1), Order.NONE, Order.NONE)
        val deposits = OrderFormulas.match(orders, listOf(potion(5), potion(4)))
        assertEquals(listOf(0), deposits.map { it.order })
        assertEquals(4, deposits.single().potion.index)
    }

    @Test
    fun `nothing carried deposits nothing`() {
        assertTrue(OrderFormulas.match(listOf(Order(4, 1)), emptyList()).isEmpty())
    }

    @Test
    fun `one ordered potion pays the table values`() {
        val orders = listOf(Order(10, 2), Order.NONE, Order.NONE)
        val result = handIn(orders, listOf(potion(10, 2)))
        assertEquals(1, result.ordersFilled)
        assertEquals(365.0, result.xp, 0.0)
        assertEquals(Resin(20, 20, 20), result.resin)
    }

    @Test
    fun `two orders pay a twenty percent resin bonus`() {
        val orders = listOf(Order(2, 1), Order(5, 1), Order.NONE)
        val result = handIn(orders, listOf(potion(2), potion(5)))
        assertEquals(2, result.ordersFilled)
        assertEquals(480.0, result.xp, 0.0)
        assertEquals(Resin(36, 36, 0), result.resin)
    }

    @Test
    fun `three orders pay a forty percent resin bonus`() {
        val orders = listOf(Order(1, 1), Order(5, 1), Order(8, 1))
        val result = handIn(orders, listOf(potion(1), potion(5), potion(8)))
        assertEquals(3, result.ordersFilled)
        assertEquals(Resin(56, 28, 28), result.resin)
    }

    @Test
    fun `bonus resin is floored per type`() {
        val orders = listOf(Order(5, 1), Order(9, 1), Order.NONE)
        val result = handIn(orders, listOf(potion(5), potion(9)))
        assertEquals(Resin(12, 36, 24), result.resin)
        assertEquals(Resin(7, 9, 12), Resin(5, 7, 9).scaled(14))
        assertEquals(Resin(6, 8, 10), Resin(5, 7, 9).scaled(12))
    }

    @Test
    fun `digweed doubles xp and resin`() {
        val orders = listOf(Order(4, 3), Order.NONE, Order.NONE)
        val result = handIn(orders, listOf(potion(4, 3, digweed = true)))
        assertEquals(380.0, result.xp, 0.0)
        assertEquals(Resin(0, 40, 0), result.resin)
    }

    @Test
    fun `unordered xp is a third kept as a fraction`() {
        val result = handIn(listOf(Order.NONE, Order.NONE, Order.NONE), listOf(potion(1)))
        assertEquals(0, result.ordersFilled)
        assertEquals(190 / 3.0, result.xp, 1e-9)
    }

    @Test
    fun `unordered resin is ten of the best letter present`() {
        assertEquals(Resin(lye = 10), OrderFormulas.unorderedResin(rates.getValue(10)))
        assertEquals(Resin(lye = 10), OrderFormulas.unorderedResin(rates.getValue(8)))
        assertEquals(Resin(aga = 10), OrderFormulas.unorderedResin(rates.getValue(5)))
        assertEquals(Resin(aga = 10), OrderFormulas.unorderedResin(rates.getValue(2)))
        assertEquals(Resin(mox = 10), OrderFormulas.unorderedResin(rates.getValue(1)))
    }

    @Test
    fun `unordered digweed potion doubles both and gets no multi order bonus`() {
        val result = handIn(emptyList(), listOf(potion(10, digweed = true)))
        assertEquals(365 / 3.0 * 2, result.xp, 1e-9)
        assertEquals(Resin(lye = 20), result.resin)
    }

    @Test
    fun `draw only offers potions at or below the current level`() {
        val low = List(200) { n -> OrderFormulas.draw(candidates, 62) { bound -> n % bound } }
        assertTrue(low.all { it.type == 1 })
        val mid = List(200) { n -> OrderFormulas.draw(candidates, 66) { bound -> (n * 7) % bound } }
        assertTrue(mid.all { it.type in setOf(1, 2, 3) })
        assertTrue(mid.map { it.type }.toSet().size > 1)
        assertEquals(Order.NONE, OrderFormulas.draw(candidates, 59) { 0 })
    }

    @Test
    fun `draw picks by weight and rolls the modifier separately`() {
        val rolls = ArrayDeque(listOf(10, 1))
        val order = OrderFormulas.draw(candidates, 100) { rolls.removeFirst() }
        assertEquals(Order(2, 2), order)
    }

    @Test
    fun `three draws can repeat a potion and modifier`() {
        val orders = OrderFormulas.drawAll(candidates, 100) { 0 }
        assertEquals(3, orders.size)
        assertEquals(setOf(Order(1, 1)), orders.toSet())
    }
}
