package org.rsmod.content.skills.hunter

import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.registry.player.PlayerRegistry
import org.rsmod.api.registry.zone.ZonePlayerActivityBitSet
import org.rsmod.api.repo.player.PlayerRepository
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class WanderingImplingTest {
    private val events = EventBus()
    private val collision =
        CollisionFlagMap().apply { for (tile in listOf(GATES, FIELD)) allocateIfAbsent(tile.x, tile.z, tile.level) }
    private val players = PlayerRepository(PlayerRegistry(PlayerList(), collision, ZonePlayerActivityBitSet(), events))
    private val script = WanderingImplingScript(mockk(), players)

    @Test
    fun `the player is hidden in the field and revealed at the gates when the scene runs out`() {
        val player = start()
        var ticks = 0
        while (player.activeCoroutine != null) {
            if (player.coords == FIELD) {
                assertTrue(player.isInvisible)
                assertFalse(blocked(FIELD))
            }
            player.tick()
            ticks++
        }
        assertEquals(SCENE_TICKS, ticks)
        assertRevealed(player)
    }

    @Test
    fun `the player is revealed at the gates whenever the scene is cancelled`() {
        for (ticks in 0 until SCENE_TICKS) {
            val player = start()
            repeat(ticks) { player.tick() }
            player.cancelActiveCoroutine()
            assertRevealed(player)
        }
    }

    private fun start(): Player {
        val player = HunterFixture(GATES).player
        player.addBlockWalkCollision(collision, GATES)
        val context = ProtectedAccessContextFactory.empty().copy(getEventBus = { events }, getCollision = { collision })
        player.launch { with(script) { ProtectedAccess(player, this@launch, context).show(CIRCLE) } }
        return player
    }

    private fun Player.tick() {
        currentMapClock++
        processedMapClock = currentMapClock
        advanceActiveCoroutine()
    }

    private fun assertRevealed(player: Player) {
        assertEquals(GATES, player.coords)
        assertTrue(player.isVisible)
        assertTrue(blocked(GATES))
        assertFalse(blocked(FIELD))
    }

    private fun blocked(tile: CoordGrid): Boolean =
        collision[tile.x, tile.z, tile.level] and CollisionFlag.BLOCK_NPCS != 0

    companion object {
        private val GATES = CoordGrid(2424, 4438, 0)
        private val CIRCLE = CoordGrid(3810, 2852, 0)
        private val FIELD = CoordGrid(3801, 2848, 0)
        private const val SCENE_TICKS = 25

        @BeforeAll
        @JvmStatic
        fun cache() = HunterFixture.cache()
    }
}
