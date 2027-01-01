package org.rsmod.content.skills.construction

import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.game.entity.Player

@Isolated
class HouseDeathTest {
    private val player = mockk<Player>()
    private val houses = mockk<PohInstance>()
    private val context = mockk<PlayerDeathContext>()

    @Test
    fun `dying in a house takes nothing from the player`() {
        every { context.player } returns player
        every { houses.isInHouse(player) } returns true

        val handling = checkNotNull(HouseDeathHook(houses).handleDeath(context))

        assertTrue(handling.safe)
        assertEquals(Int.MAX_VALUE, handling.keepCount)
        assertEquals(UntradeableHandling.KEEP, handling.untradeableHandling)
    }

    @Test
    fun `deaths elsewhere are none of the house's business`() {
        every { context.player } returns player
        every { houses.isInHouse(player) } returns false

        assertNull(HouseDeathHook(houses).handleDeath(context))
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(240).close()
        }
    }
}
