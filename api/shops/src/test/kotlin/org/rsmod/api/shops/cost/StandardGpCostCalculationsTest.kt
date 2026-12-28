package org.rsmod.api.shops.cost

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class StandardGpCostCalculationsTest {
    @ParameterizedTest
    @ValueSource(ints = [2_000_000_000, Int.MAX_VALUE])
    fun `bulk purchase stops when the next price exceeds the balance`(balance: Int) {
        val result =
            StandardGpCostCalculations.calculateShopSellBulkParameters(
                initialStock = 3,
                currentStock = 3,
                baseCost = 1_000_000_000,
                requestedCount = 3,
                availableCurrency = balance,
                sellPercentage = 100.0,
                changePercentage = 0.0,
            )

        assertEquals(2, result.count)
        assertEquals(2_000_000_000, result.totalValue)
    }

    @ParameterizedTest
    @ValueSource(ints = [2_000_000_000, Int.MAX_VALUE])
    fun `bulk sale stops when the next payment exceeds the cap`(cap: Int) {
        val result =
            StandardGpCostCalculations.calculateShopBuyBulkParameters(
                initialStock = 0,
                currentStock = 0,
                baseCost = 1_000_000_000,
                requestedCount = 3,
                currencyCap = cap,
                buyPercentage = 100.0,
                changePercentage = 0.0,
            )

        assertEquals(2, result.count)
        assertEquals(2_000_000_000, result.totalValue)
    }
}
