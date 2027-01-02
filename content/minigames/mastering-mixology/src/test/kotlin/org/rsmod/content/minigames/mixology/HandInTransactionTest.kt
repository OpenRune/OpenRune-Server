package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class HandInTransactionTest : MixologyTransactionTestBase() {
    private fun finished(index: Int, modifier: Int, digweed: Boolean = false): InvObj {
        val unfinished = checkNotNull(MixologyPotions.unfinishedOfIndex(index))
        val obj =
            checkNotNull(MixologyPotions.finishedObj(InvObj(unfinished, 1), unfinished, modifier))
        return MixologyPotions.withDigweed(obj, digweed)
    }

    private fun Player.setOrders(vararg orders: Order) {
        for ((slot, order) in orders.withIndex()) {
            setMixologyVar(MixologyPotions.ORDER_TYPE_VARBITS[slot], order.type)
            setMixologyVar(MixologyPotions.ORDER_MODIFIER_VARBITS[slot], order.modifier)
        }
    }

    private fun Player.resin(): List<Int> = MixologyPastes.ALL.map { mixologyVar(it.resinVarp) }

    private fun Player.setResin(mox: Int, aga: Int, lye: Int) {
        setMixologyVar(MixologyPastes.MOX.resinVarp, mox)
        setMixologyVar(MixologyPastes.AGA.resinVarp, aga)
        setMixologyVar(MixologyPastes.LYE.resinVarp, lye)
    }

    private fun Player.potionCount(): Int =
        inv.objs.count { obj ->
            obj != null &&
                ServerCacheManager.getItem(obj.id)?.let {
                    MixologyPotions.indexOfFinished(it)
                } != null
        }

    private fun Player.snapshot(): List<Any?> =
        listOf(inv.objs.toList(), resin(), mixologyVar(HandIns.TOTAL_ORDERS_VARP), currentOrders())

    private fun Resin.asList() = listOf(mox, aga, lye)

    @Test
    fun `identical potions with different modifiers only fill the matching orders`() {
        val player = newPlayer()
        val rate = MixologyPotions.ratesOf(POTION)
        player.setOrders(Order(POTION, 1), Order(POTION, 2), Order(OTHER, 1))
        player.inv.set(0, finished(POTION, 3))
        player.inv.set(1, finished(POTION, 1))
        player.inv.set(2, finished(POTION, 2))
        val before = player.potionCount()

        val plan = checkNotNull(player.planHandIn())
        assertEquals(2, plan.handIn.ordersFilled)
        val commit = checkNotNull(player.commitHandIn(plan))

        val expected = (rate.resin + rate.resin).scaled(OrderFormulas.BONUS_TWO_ORDERS_TENTHS)
        assertEquals(expected, commit.gained)
        assertEquals(expected.asList(), player.resin())
        assertEquals(1, player.mixologyVar(HandIns.TOTAL_ORDERS_VARP))
        assertEquals(before - 2, player.potionCount())
        assertEquals(finished(POTION, 3), player.inv[0])
        assertNull(player.inv[1])
        assertNull(player.inv[2])
    }

    @Test
    fun `a modifier matching no order sends only the first potion in unordered`() {
        val player = newPlayer()
        player.setOrders(Order(POTION, 1), Order(POTION, 1), Order(POTION, 1))
        player.inv.set(0, finished(POTION, 2))
        player.inv.set(1, finished(POTION, 3))
        val plan = checkNotNull(player.planHandIn())
        assertEquals(0, plan.handIn.ordersFilled)
        assertEquals(1, plan.potions.size)
        assertEquals(0, plan.potions.first().slot)
    }

    @Test
    fun `the unordered fallback deletes exactly the first potion`() {
        val player = newPlayer()
        val rate = MixologyPotions.ratesOf(POTION)
        player.setOrders(Order(OTHER, 1), Order(OTHER, 2), Order(OTHER, 3))
        player.inv.set(3, finished(POTION, 2))
        player.inv.set(5, finished(POTION, 2))
        player.inv.set(6, finished(POTION, 3))
        val before = player.potionCount()

        val commit = checkNotNull(player.commitHandIn(checkNotNull(player.planHandIn())))

        assertEquals(OrderFormulas.unorderedResin(rate), commit.gained)
        assertEquals(before - 1, player.potionCount())
        assertNull(player.inv[3])
        assertEquals(finished(POTION, 2), player.inv[5])
        assertEquals(finished(POTION, 3), player.inv[6])
        assertEquals(0, player.mixologyVar(HandIns.TOTAL_ORDERS_VARP))
    }

    @Test
    fun `no finished potion gives no plan and changes nothing`() {
        val player = newPlayer()
        player.setOrders(Order(POTION, 1), Order(POTION, 2), Order(POTION, 3))
        player.inv.set(0, InvObj("obj.bronze_dagger", 1))
        val before = player.snapshot()
        assertNull(player.planHandIn())
        assertEquals(before, player.snapshot())
    }

    @Test
    fun `a potion vanishing between the click and the commit changes nothing`() {
        val player = newPlayer()
        player.setOrders(Order(POTION, 1), Order(POTION, 2), Order(OTHER, 3))
        player.inv.set(0, finished(POTION, 1))
        player.inv.set(1, finished(POTION, 2))
        val plan = checkNotNull(player.planHandIn())
        player.inv.set(1, null)
        val before = player.snapshot()

        assertNull(player.commitHandIn(plan))
        assertEquals(before, player.snapshot())
        assertEquals(finished(POTION, 1), player.inv[0])
    }

    @Test
    fun `a swapped in potion with other varobjs is not consumed`() {
        val player = newPlayer()
        player.setOrders(Order(POTION, 1), Order(OTHER, 2), Order(OTHER, 3))
        player.inv.set(0, finished(POTION, 1))
        val plan = checkNotNull(player.planHandIn())
        player.inv.set(0, finished(POTION, 3))
        val before = player.snapshot()

        assertNull(player.commitHandIn(plan))
        assertEquals(before, player.snapshot())
    }

    @Test
    fun `a repeated commit of the same plan pays only once`() {
        val player = newPlayer()
        player.setOrders(Order(POTION, 1), Order(OTHER, 2), Order(OTHER, 3))
        player.inv.set(0, finished(POTION, 1))
        val plan = checkNotNull(player.planHandIn())
        assertNotNull(player.commitHandIn(plan))
        val after = player.snapshot()
        assertNull(player.commitHandIn(plan))
        assertEquals(after, player.snapshot())
    }

    @Test
    fun `resin clamps at Int MAX_VALUE`() {
        val player = newPlayer()
        val rate = MixologyPotions.ratesOf(POTION)
        player.setOrders(Order(POTION, 1), Order(OTHER, 2), Order(OTHER, 3))
        player.setResin(Int.MAX_VALUE, Int.MAX_VALUE - 1, 0)
        player.setMixologyVar(HandIns.TOTAL_ORDERS_VARP, Int.MAX_VALUE)
        player.inv.set(0, finished(POTION, 1))

        checkNotNull(player.commitHandIn(checkNotNull(player.planHandIn())))

        val gain = rate.resin
        val expected =
            listOf(
                Int.MAX_VALUE,
                minOf(Int.MAX_VALUE.toLong(), Int.MAX_VALUE - 1L + gain.aga).toInt(),
                gain.lye,
            )
        assertEquals(expected, player.resin())
        assertEquals(Int.MAX_VALUE, player.mixologyVar(HandIns.TOTAL_ORDERS_VARP))
        assertTrue(player.resin().all { it >= 0 })
        assertNull(player.inv[0])
    }

    @Test
    fun `a digweed potion pays double and is still consumed once`() {
        val player = newPlayer()
        val rate = MixologyPotions.ratesOf(POTION)
        player.setOrders(Order(POTION, 1), Order(OTHER, 2), Order(OTHER, 3))
        player.inv.set(0, finished(POTION, 1, digweed = true))
        val commit = checkNotNull(player.commitHandIn(checkNotNull(player.planHandIn())))
        assertEquals(rate.resin.doubledIf(true), commit.gained)
        assertEquals(0, player.potionCount())
    }

    @Test
    fun `redrawing zeroes the orders and draws three eligible ones`() {
        val player = newPlayer(herblore = 99)
        player.setOrders(Order(POTION, 1), Order(POTION, 2), Order(POTION, 3))
        player.redrawOrders { 0 }
        val orders = player.currentOrders()
        assertEquals(OrderFormulas.ORDER_COUNT, orders.size)
        assertTrue(orders.all { it.open && it.modifier in 1..OrderFormulas.MODIFIER_COUNT })
    }

    private companion object {
        const val POTION = 4
        const val OTHER = 9
    }
}
