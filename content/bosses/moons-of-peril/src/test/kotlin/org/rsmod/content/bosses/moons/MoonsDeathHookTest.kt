package org.rsmod.content.bosses.moons

import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class MoonsDeathHookTest {
    private val player = Player()
    private val fights = mockk<MoonsFights>().also { every { it.of(player) } returns mockk() }

    private val context =
        PlayerDeathContext(
            player = player,
            coords = Moon.Blood.centre,
            inWilderness = false,
            wildernessLevel = 0,
            inRevenantCaves = false,
            inInstance = false,
            isSkulled = false,
            hasProtectItem = true,
            recentPvpDamage = false,
            gamemode = PlayerGamemode.ULTIMATE_IRONMAN,
            killer = null,
        )

    @Test
    fun `an ultimate ironman gets a private pile in the antechamber instead of a grave`() {
        assertTrue(Moon.Blood.inArena(context.coords))
        assertFalse(Moon.entries.any { it.inArena(Moon.ANTECHAMBER) })
        val handling = checkNotNull(MoonsDeathHook(fights).handleDeath(context))
        assertEquals(Moon.ANTECHAMBER, handling.dropCoords)
        assertEquals(PlayerDeathDrops.ultimateIronmanPile(player, Moon.ANTECHAMBER), handling)
    }

    @Test
    fun `other accounts still get a grave in the antechamber`() {
        val handling =
            MoonsDeathHook(fights).handleDeath(context.copy(gamemode = PlayerGamemode.NORMAL))
        assertEquals(Moon.ANTECHAMBER, checkNotNull(handling?.grave).coords)
    }

    private fun Moon.inArena(coords: CoordGrid): Boolean =
        coords.level == southWest.level &&
            coords.x - southWest.x in Moon.ARENA_WEST..Moon.ARENA_EAST &&
            coords.z - southWest.z in Moon.ARENA_SOUTH..Moon.ARENA_NORTH

    private companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}
