package org.rsmod.content.skills.farming

import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class FarmingCelastrusStaffTest {
    @Test
    fun `only a battlestaff fletched in the guild after harvesting bark counts`() {
        val events = EventBus()
        val activities = mutableListOf<String>()
        events.subscribeUnbound(PlayerActivityEvent::class.java) { activities += activity }
        with(FarmingCelastrusStaffScript(events)) { context(events).startup() }
        val player = Player().apply { client = SilentClient() }
        fun make(coords: CoordGrid, item: String = "obj.battlestaff") {
            player.coords = coords
            val product =
                SkillingActionContext.Product(
                    skill = "stat.fletching",
                    item = item,
                    count = 1,
                    experienceGranted = 80.0,
                    source = SkillingProductSource.Crafting("celastrus"),
                )
            events.publish(SkillingActionCompleteEvent(player, product))
        }
        val guild = CoordGrid(1243, 3745)
        make(guild)
        assertEquals(emptyList<String>(), activities)

        val celastrus = FarmingCrops.all.first { it.kind == PatchKind.CELASTRUS }
        val patch = FarmingPatches.all.first { it.kind == PatchKind.CELASTRUS }
        val bark = checkNotNull(celastrus.produce)
        events.publish(FarmingHarvestEvent(player, patch, celastrus, bark, 1, final = false))
        make(CoordGrid(3222, 3218))
        make(guild, item = "obj.longbow_u")
        assertEquals(emptyList<String>(), activities)
        make(guild)
        assertEquals(listOf("celastrus_battlestaff"), activities)
    }

    @Test
    fun `every gardener and hay op registers once and finds its patch`() {
        val events = EventBus()
        with(FarmingGardenersScript(mockk(), mockk())) { context(events).startup() }
        with(FarmingScarecrowScript(XpModifiers(emptySet()))) { context(events).startup() }
    }

    private companion object {
        fun context(events: EventBus) = ScriptContext(events, CheatCommandMap(), EngineQueueCache())

        @JvmStatic
        @BeforeAll
        fun cache() {
            loadFarmingTestCache()
        }
    }
}
