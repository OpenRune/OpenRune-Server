package org.rsmod.content.areas.wilderness

import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class WildernessTeleportHookTest {
    private val hook = WildernessTeleportHook()
    private val areas = mockk<AreaChecker> { every { inArea(any(), any()) } returns true }
    private val player = Player().apply { coords = CoordGrid(3105, 3956, 0) }

    @Test
    fun `levers work in deep wilderness where standard teleports do not`() {
        assertNull(hook.validate(player, TeleportType.WildernessLevelExempt, areas))
        assertNotNull(hook.validate(player, TeleportType.Standard, areas))
    }

    @Test
    fun `tele block stops levers but the immunity after it does not`() {
        VarPlayerIntMapSetter.set(player, "varbit.teleblock_cycles", 101)
        assertNotNull(hook.validate(player, TeleportType.WildernessLevelExempt, areas))

        VarPlayerIntMapSetter.set(player, "varbit.teleblock_cycles", 100)
        assertNull(hook.validate(player, TeleportType.WildernessLevelExempt, areas))
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(242).close()
        }
    }
}
