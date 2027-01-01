package org.rsmod.content.bosses.vardorvis

import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

// The instance is gone once its only player dies, so nothing may be left lying in it.
@ResourceLock("ServerCacheManager")
class VardorvisDeathHookTest {
    private val player = Player()
    private val instances = mockk<InstanceManager>()
    private val context =
        PlayerDeathContext(
            player = player,
            coords = CoordGrid(10346, 91),
            inWilderness = false,
            wildernessLevel = 0,
            inRevenantCaves = false,
            inInstance = true,
            isSkulled = false,
            hasProtectItem = false,
            recentPvpDamage = false,
            gamemode = PlayerGamemode.NORMAL,
            killer = null,
        )

    @Test
    fun `the lost items end up outside the arena`() {
        ServerCacheManager.init(242).close()
        val hook = VardorvisDeathHook(instances)
        val outside = CoordGrid(1117, 3428)
        every { instances.sessionForPlayer(player) } returns mockk { every { key } returns "vardorvis" }
        every { instances.exitFor(player) } returns outside
        assertEquals(outside, checkNotNull(hook.handleDeath(context)?.grave).coords)

        every { instances.sessionForPlayer(player) } returns null
        assertNull(hook.handleDeath(context))
    }
}
