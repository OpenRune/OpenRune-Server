package org.rsmod.content.quest.area.varlamore.perilousmoons

import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.game.process.player.PlayerRegionProcessor
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.registry.controller.ControllerRegistry
import org.rsmod.api.registry.loc.LocRegistryNormal
import org.rsmod.api.registry.npc.NpcRegistry
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.registry.zone.ZonePlayerActivityBitSet
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.content.bosses.moons.neypotzli.NeypotzliMoon
import org.rsmod.content.bosses.moons.neypotzli.NeypotzliPassages
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.ControllerList
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.region.RegionListLarge
import org.rsmod.game.region.RegionListSmall
import org.rsmod.game.region.RegionListWorldEntity
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

@ResourceLock("ServerCacheManager")
class PerilousMoonsRuinsTest {
    @ParameterizedTest(name = "scene allocation exhausted: {0}, interrupted: {1}")
    @CsvSource("false, false", "true, false", "true, true")
    fun `Eclipse returns to the ruins before an ordinary teleport releases them`(
        exhausted: Boolean,
        interrupted: Boolean,
    ) {
        val collision = CollisionFlagMap()
        collision.allocateIfAbsent(3200, 3200, 0)
        for (x in 1408 until 1512 step 8) {
            for (z in 9600 until 9664 step 8) {
                collision.allocateIfAbsent(x, z, 0)
                collision.allocateIfAbsent(x, z, 1)
            }
        }
        val events = EventBus()
        val clock = MapClock(100)
        val npcs = NpcList()
        val npcRegistry = NpcRegistry(npcs, collision, events)
        val storage = LocZoneStorage()
        val regions =
            RegionRegistry(
                RegionListSmall(), RegionListLarge(), RegionListWorldEntity(),
                LocRegistryNormal(ZoneUpdateMap(), collision, storage), collision, storage,
                npcRegistry, ControllerRegistry(clock, ControllerList()), ZonePlayerActivityBitSet(),
            )
        val regionRepo = RegionRepository(regions)
        val npcRepo = NpcRepository(clock, npcRegistry, npcs)
        val passage = NeypotzliPassages.PASSAGES.getValue(1439 to 9600)
        val areas = mockk<AreaChecker> {
            every { inArea(any(), passage.destination) } returns false
            every { inArea("area.pmoon_ruins_antechamber", passage.destination) } returns true
        }
        val sceneRegions =
            if (exhausted) mockk<RegionRepository> { every { add(any()) } returns null }
            else regionRepo
        val scenes = PerilousMoonsScenes(sceneRegions, npcRepo, mockk(), mockk(), collision)
        val ruins = PerilousMoonsRuins(regionRepo, mockk(relaxed = true), npcRepo, scenes, areas)
        val scripts = ScriptContext(events, CheatCommandMap(), EngineQueueCache())
        with(PerilousMoonsQuest(ruins, scenes, npcRepo, mockk())) { scripts.init() }
        val movement = PlayerRegionProcessor(regions, events)
        val outside = CoordGrid(3200, 3200)
        val player = Player().apply {
            coords = outside
            pmoonStage = PmoonStage.BUILD_CAMPS
            pmoonMurals = 2
            pmoonCamp1 = true
        }
        val context = ProtectedAccessContextFactory.empty().copy(
            getCollision = { collision },
            getAreaChecker = { areas },
            getTeleportValidator = { PlayerTeleportValidator(emptySet()) },
            getEventBus = { events },
            getAlignment = { TextAlignment() },
        )
        val coroutine = GameCoroutine("moons-ruins-test")
        val access = ProtectedAccess(player, coroutine, context)
        var completion: Result<Unit>? = null
        fun start(action: suspend () -> Unit) {
            completion = null
            player.activeCoroutine = coroutine
            action.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) {
                    player.activeCoroutine = null
                    completion = result
                }
            })
        }
        fun enter() {
            start { assertTrue(with(ruins) { access.arrive(passage) }) }
            checkNotNull(completion).getOrThrow()
            movement.process(player)
        }

        enter()
        val copy = checkNotNull(regions[player.coords])
        val residents = npcs.toList()
        assertTrue(residents.isNotEmpty())
        val returnTo = player.coords
        player.pmoonStage = PmoonStage.FIGHT_MOONS
        start { with(ruins) { access.beforeFight(NeypotzliMoon.Eclipse) } }
        var enteredScene = false
        for (tick in 1..80) {
            if (coroutine.isIdle) break
            player.currentMapClock++
            player.processedMapClock = player.currentMapClock
            if (coroutine.isAwaiting(ResumePauseButtonInput::class)) {
                val component =
                    if (player.ui.containsModal("interface.chat_left")) "component.chat_left:continue"
                    else "component.chat_right:continue"
                coroutine.resumeWith(ResumePauseButtonInput(component, -1))
            } else {
                coroutine.advance()
            }
            movement.process(player)
            regions.removeInactiveSmallRegions()
            if (player.coords != returnTo) {
                enteredScene = true
                assertEquals(exhausted, !RegionRegistry.inWorkingArea(player.coords))
                if (interrupted) coroutine.cancel()
            }
            assertTrue(regionRepo.isValid(copy))
            assertTrue(residents.all { it.isSlotAssigned })
        }
        assertTrue(enteredScene)
        if (interrupted) {
            assertInstanceOf(CancellationException::class.java, checkNotNull(completion).exceptionOrNull())
            assertEquals(PmoonStage.FIGHT_MOONS, player.pmoonStage)
        } else {
            checkNotNull(completion).getOrThrow()
            assertEquals(PmoonStage.ECLIPSE_SEEN, player.pmoonStage)
        }
        movement.process(player)
        assertEquals(returnTo, player.coords)
        assertEquals(copy.uid, player.regionUid)
        assertTrue(residents.all { it.isSlotAssigned })

        access.telejump(outside)
        movement.process(player)
        assertTrue(residents.none { it.isSlotAssigned })
        regions.removeInactiveSmallRegions()
        assertFalse(regionRepo.isValid(copy))

        player.pmoonStage = PmoonStage.BUILD_CAMPS
        enter()
        val reentry = checkNotNull(regions[player.coords])
        assertNotEquals(copy.uid, reentry.uid)
        assertEquals(2, player.pmoonMurals)
        assertTrue(player.pmoonCamp1)
        events.publish(SessionStateEvent.Logout(player))
        assertTrue(npcs.none { it.isSlotAssigned })
        regions.removeInactiveSmallRegions()
        assertFalse(regionRepo.isValid(reentry))
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() { ServerCacheManager.init(242).close() }
    }
}
