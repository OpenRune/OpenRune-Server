package org.rsmod.content.bosses.royaltitans

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RoyalTitansMathTest {
    @Test
    fun `contribution is a whole percentage of damage dealt`() {
        assertEquals(0, RoyalTitansMath.contributionPercent(0, 1200))
        assertEquals(0, RoyalTitansMath.contributionPercent(1, 1200))
        assertEquals(0, RoyalTitansMath.contributionPercent(11, 1200))
        assertEquals(1, RoyalTitansMath.contributionPercent(12, 1200))
        assertEquals(6, RoyalTitansMath.contributionPercent(72, 1200))
        assertEquals(10, RoyalTitansMath.contributionPercent(120, 1200))
        assertEquals(50, RoyalTitansMath.contributionPercent(600, 1200))
        assertEquals(99, RoyalTitansMath.contributionPercent(1199, 1200))
        assertEquals(100, RoyalTitansMath.contributionPercent(1200, 1200))
    }

    @Test
    fun `sub one percent is still positive damage but zero percent`() {
        assertFalse(RoyalTitansMath.isSubOnePercent(0, 1200))
        assertTrue(RoyalTitansMath.isSubOnePercent(1, 1200))
        assertTrue(RoyalTitansMath.isSubOnePercent(11, 1200))
        assertFalse(RoyalTitansMath.isSubOnePercent(12, 1200))
    }

    @Test
    fun `main loot yields one item below one percent and floors above it`() {
        assertEquals(1, RoyalTitansMath.mainQuantity(1500, 1, 1200))
        assertEquals(1, RoyalTitansMath.mainQuantity(1500, 11, 1200))
        assertEquals(15, RoyalTitansMath.mainQuantity(1500, 12, 1200))
        assertEquals(750, RoyalTitansMath.mainQuantity(1500, 600, 1200))
        assertEquals(280, RoyalTitansMath.mainQuantity(280, 1200, 1200))
        assertEquals(1, RoyalTitansMath.mainQuantity(2, 12, 1200))
        assertEquals(0, RoyalTitansMath.mainQuantity(10, 0, 1200))
    }

    @Test
    fun `page quantities floor without a minimum and can be zero`() {
        assertEquals(0, RoyalTitansMath.pageQuantity(10, 71, 1200))
        assertEquals(1, RoyalTitansMath.pageQuantity(19, 72, 1200))
        assertEquals(0, RoyalTitansMath.pageQuantity(10, 72, 1200))
        assertEquals(1, RoyalTitansMath.pageQuantity(10, 120, 1200))
        assertEquals(1, RoyalTitansMath.pageQuantity(19, 120, 1200))
        assertEquals(19, RoyalTitansMath.pageQuantity(19, 1200, 1200))
        assertEquals(0, RoyalTitansMath.pageQuantity(10, 0, 1200))
    }
}
