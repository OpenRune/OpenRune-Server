package org.rsmod.content.raids.tob.supplies

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.content.raids.tob.supplies.TobSupplyShop.Plan

class TobSupplyShopTest {
    @Test
    fun `buying is capped by points`() {
        assertEquals(Plan.Buy(3), TobSupplyShop.plan(10, cost = 3, points = 11, limited = false, inStock = true))
        assertEquals(Plan.Buy(2), TobSupplyShop.plan(2, cost = 3, points = 11, limited = false, inStock = true))
    }

    @Test
    fun `too few points for even one buys nothing`() {
        assertEquals(Plan.TooFewPoints, TobSupplyShop.plan(1, cost = 3, points = 2, limited = false, inStock = true))
    }

    @Test
    fun `the stamina potion is one a chest`() {
        assertEquals(Plan.Buy(1), TobSupplyShop.plan(5, cost = 1, points = 9, limited = true, inStock = true))
        assertEquals(Plan.OutOfStock, TobSupplyShop.plan(1, cost = 1, points = 9, limited = true, inStock = false))
    }

    @Test
    fun `nothing asked for buys nothing`() {
        assertEquals(Plan.Nothing, TobSupplyShop.plan(0, cost = 1, points = 9, limited = false, inStock = true))
        assertEquals(Plan.Nothing, TobSupplyShop.plan(-4, cost = 1, points = 9, limited = false, inStock = true))
    }

    @Test
    fun `points spent never go below nothing`() {
        assertEquals(5, TobSupplyShop.spend(11, cost = 3, bought = 2))
        assertEquals(0, TobSupplyShop.spend(2, cost = 3, bought = 1))
    }
}
