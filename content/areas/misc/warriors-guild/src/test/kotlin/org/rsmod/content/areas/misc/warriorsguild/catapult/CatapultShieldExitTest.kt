package org.rsmod.content.areas.misc.warriorsguild.catapult

import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.game.process.player.PlayerTimerProcessor
import org.rsmod.api.player.interact.WornInteractions
import org.rsmod.api.player.lefthand
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.worn.WornUnequipOp
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.content.areas.misc.warriorsguild.GuildTestFixture
import org.rsmod.content.areas.misc.warriorsguild.GuildTestFixture.fillInv
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.inv.InvObj
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class CatapultShieldExitTest {
    @Test
    fun `leaving with space returns one shield and stops the timer`() {
        val f = Fixture()
        f.tick()
        assertEquals(InvObj(SHIELD), f.player.lefthand)
        assertTrue(f.player.timerMap.isNotEmpty)

        f.leaveTarget()
        assertEquals(1, f.player.inv.count(SHIELD))
        assertTrue(f.drops().isEmpty())
        f.assertTabsRestored()
    }

    @Test
    fun `leaving with full inventory drops one owned shield without replacing the filler`() {
        val f = Fixture()
        f.player.fillInv()
        val inventory = f.player.inv.toList()

        f.leaveTarget()
        f.tick()
        assertEquals(inventory, f.player.inv.toList())
        val drop = f.drops().single()
        assertEquals(InvObj(SHIELD).id, drop.type)
        assertEquals(1, drop.count)
        assertEquals(f.player.observerUUID, drop.nullableOwnerId)
        assertEquals(f.player.observerUUID, drop.nullableReceiverId)
        assertTrue(drop.neverBecomesPublic)
        f.assertTabsRestored()
    }

    @Test
    fun `an already removed shield restores tabs without delivering another shield`() {
        val f = Fixture()
        f.player.lefthand = null
        f.player.inv.set(0, InvObj(SHIELD))

        f.tick()
        assertEquals(1, f.player.inv.count(SHIELD))
        assertTrue(f.drops().isEmpty())
        f.assertTabsRestored()
    }

    @OptIn(InternalApi::class)
    private class Fixture {
        private val clock = MapClock().apply { cycle = 100 }
        private val events = EventBus()
        private val objects = ObjRepository(clock, ObjRegistry(ZoneUpdateMap()))
        private val context = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events },
            getWornInteractions = { WornInteractions(events, WornUnequipOp(events), mockk()) },
        )
        private val contextFactory = mockk<ProtectedAccessContextFactory> {
            every { create() } returns context
        }
        private val timers = PlayerTimerProcessor(clock, events, ProtectedAccessLauncher(contextFactory))
        val player = GuildTestFixture.player().apply {
            client = mockk(relaxed = true)
            uuid = 605L
            observerUUID = 605L
            slotId = 1
            assignUid()
            coords = CoordGrid(2842, 3545, 1)
            currentMapClock = clock.cycle
            processedMapClock = clock.cycle
            lefthand = InvObj(SHIELD)
            ifOpenOverlay(DEFENCE_TAB, "component.toplevel_osrs_stretch:side0", events)
            timerMap.schedule("timer.warguild_shield", clock.cycle, 1)
        }

        init {
            val script = CatapultScript(mockk(), mockk(), mockk(), mockk(), mockk(), objects, events)
            with(script) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }
        }

        fun tick() {
            clock.cycle++
            player.currentMapClock = clock.cycle
            player.processedMapClock = clock.cycle
            timers.process(player)
        }

        fun leaveTarget() {
            player.coords = player.coords.translateX(1)
            tick()
        }

        fun drops() = objects.findAll(player.coords).toList()

        fun assertTabsRestored() {
            assertNull(player.lefthand)
            assertFalse(player.timerMap.isNotEmpty)
            assertFalse(player.ui.containsOverlay(DEFENCE_TAB))
            for (tab in NORMAL_TABS) assertTrue(player.ui.containsOverlay(tab), tab)
        }
    }

    private companion object {
        const val SHIELD = "obj.warguild_shield"
        const val DEFENCE_TAB = "interface.warguild_defence_mini"
        val NORMAL_TABS = listOf(
            "interface.combat_interface",
            "interface.side_journal",
            "interface.prayerbook",
            "interface.magic_spellbook",
            "interface.settings_side",
            "interface.emote",
            "interface.music",
        )

        @JvmStatic @BeforeAll fun loadCache() = GuildTestFixture.loadCache()

        @JvmStatic @AfterAll fun restore() = GuildTestFixture.restore()
    }
}
