package org.rsmod.content.quest.area.varlamore.perilousmoons

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.varp.baseVar
import io.mockk.every
import io.mockk.mockk
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.startCoroutine
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import net.rsprot.protocol.game.outgoing.varp.VarpLarge
import net.rsprot.protocol.game.outgoing.varp.VarpSmall
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.game.process.player.PlayerRegionProcessor
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.registry.controller.ControllerRegistry
import org.rsmod.api.registry.loc.LocRegistry
import org.rsmod.api.registry.loc.LocRegistryNormal
import org.rsmod.api.registry.loc.LocRegistryRegion
import org.rsmod.api.registry.npc.NpcRegistry
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.registry.zone.ZonePlayerActivityBitSet
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.content.bosses.moons.neypotzli.NeypotzliMoon
import org.rsmod.content.bosses.moons.neypotzli.NeypotzliPassage
import org.rsmod.content.bosses.moons.neypotzli.NeypotzliPassages
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.ControllerList
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.ProtectedAccessLostException
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocShape
import org.rsmod.game.loc.LocZoneKey
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.region.RegionListLarge
import org.rsmod.game.region.RegionListSmall
import org.rsmod.game.region.RegionListWorldEntity
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.loc.LocLayerConstants
import org.rsmod.api.invtx.set

@ResourceLock("ServerCacheManager")
class PerilousMoonsRuinsTest {
    @ParameterizedTest(name = "scene allocation exhausted: {0}, interrupted: {1}")
    @CsvSource("false, false", "true, false", "true, true")
    fun `Eclipse returns to the ruins before an ordinary teleport releases them`(
        exhausted: Boolean,
        interrupted: Boolean,
    ) = with(
        Fixture(
            NeypotzliPassages.PASSAGES.getValue(1439 to 9600),
            "area.pmoon_ruins_antechamber",
            exhausted,
        )
    ) {
        player.pmoonMurals = 2
        player.pmoonCamp1 = true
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

    @ParameterizedTest(name = "last camp: {0}")
    @ValueSource(booleans = [false, true])
    fun `interrupted camp can be retried with the same supply after re-entry`(lastCamp: Boolean) =
        with(campFixture(lastCamp)) {
            startBuild()
            coroutine.cancel()
            assertInstanceOf(CancellationException::class.java, checkNotNull(completion).exceptionOrNull())
            assertUnbuiltCamp()
            events.publish(SessionStateEvent.Logout(player))
            tick()
            enter()
            assertUnbuiltCamp()

            startBuild()
            repeat(5) { tick() }
            assertEquals(1, player.inv.count(PmoonObj.BUILDING_SUPPLIES))
            assertFalse(player.pmoonCamp1)
            assertEquals(PmoonStage.BUILD_CAMPS, player.pmoonStage)

            val camp = checkNotNull(ServerCacheManager.getVarbit("varbit.pmoon_camp_1"))
            val stage = checkNotNull(ServerCacheManager.getVarbit("varbit.pmoon_quest"))
            val writes = mutableListOf<Any>()
            player.client = mockk(relaxed = true) {
                every { write(any()) } answers {
                    val packet = firstArg<Any>()
                    if (packet is MessageGame) writes += packet.message
                    val varpId = when (packet) {
                        is VarpSmall -> packet.id
                        is VarpLarge -> packet.id
                        else -> null
                    }
                    if (varpId == camp.baseVar.id || varpId == stage.baseVar.id) {
                        writes += player.pmoonCamp1 to player.pmoonStage
                    }
                }
            }
            tick()
            checkNotNull(completion).getOrThrow()
            assertEquals(
                buildList {
                    add("You drink some tea from the newly built camp and find yourself feeling energised!")
                    add(true to PmoonStage.BUILD_CAMPS)
                    if (lastCamp) add(true to PmoonStage.CAMPS_BUILT)
                },
                writes,
            )
            assertEquals(0, player.inv.count(PmoonObj.BUILDING_SUPPLIES))
            assertTrue(player.pmoonCamp1)
            val expectedStage = if (lastCamp) PmoonStage.CAMPS_BUILT else PmoonStage.BUILD_CAMPS
            assertEquals(expectedStage, player.pmoonStage)
            assertEquals(if (lastCamp) 3 else 1, player.pmoonCampsBuilt)
            assertTrue(hasCampStove())
            assertFalse(hasCampSpot())
        }

    @Test
    fun `opening a main modal during the fade leaves the camp usable`() =
        with(campFixture()) {
            startBuild()
            repeat(2) { tick() }
            assertTrue(hasCampStove())
            assertEquals(2, player.vars["varbit.minimap_state"])
            access.ifOpenMain("interface.questjournal_overview")
            tick()

            assertInstanceOf(
                ProtectedAccessLostException::class.java,
                checkNotNull(completion).exceptionOrNull(),
            )
            assertTrue(player.ui.containsModal("interface.questjournal_overview"))
            assertFalse(player.ui.containsOverlay("interface.fade_overlay"))
            assertEquals(0, player.vars["varbit.minimap_state"])
            assertUnbuiltCamp()
        }

    private fun campFixture(lastCamp: Boolean = false): Fixture =
        Fixture(
            NeypotzliPassages.PASSAGES.getValue(1421 to 9613),
            "area.pmoon_ruins_ancient_prison",
        ).apply {
            placeCampStove()
            player.pmoonCamp2 = lastCamp
            player.pmoonCamp3 = lastCamp
            player.inv = Inventory("inv.inv", 28)
            player.inv.set(0, InvObj(PmoonObj.BUILDING_SUPPLIES, 1))
            player.inv.set(1, InvObj(PmoonObj.HAMMER, 1))
            player.inv.set(2, InvObj(PmoonObj.SAW, 1))
            enter()
        }

    private class Fixture(
        private val passage: NeypotzliPassage,
        area: String,
        exhausted: Boolean = false,
    ) {
        private val collision = CollisionFlagMap()
        val events = EventBus()
        private val clock = MapClock(100)
        val npcs = NpcList()
        private val npcRegistry = NpcRegistry(npcs, collision, events)
        private val storage = LocZoneStorage()
        private val updates = ZoneUpdateMap()
        private val normalLocs = LocRegistryNormal(updates, collision, storage)
        val regions =
            RegionRegistry(
                RegionListSmall(), RegionListLarge(), RegionListWorldEntity(), normalLocs,
                collision, storage, npcRegistry, ControllerRegistry(clock, ControllerList()),
                ZonePlayerActivityBitSet(),
            )
        val regionRepo = RegionRepository(regions)
        val locRepo = LocRepository(
            clock, LocRegistry(storage, normalLocs, LocRegistryRegion(updates, collision, storage, regions)), regions,
        )
        private val npcRepo = NpcRepository(clock, npcRegistry, npcs)
        private val areas = mockk<AreaChecker> {
            every { inArea(any(), passage.destination) } returns false
            every { inArea(area, passage.destination) } returns true
            every { inArea("area.pmoon_ruins_antechamber", passage.origin) } returns true
        }
        private val sceneRegions =
            if (exhausted) mockk<RegionRepository> { every { add(any()) } returns null }
            else regionRepo
        private val scenes = PerilousMoonsScenes(sceneRegions, npcRepo, locRepo, mockk(), collision)
        val ruins = PerilousMoonsRuins(regionRepo, locRepo, npcRepo, scenes, areas)
        val movement = PlayerRegionProcessor(regions, events)
        val outside = CoordGrid(3200, 3200)
        val player = Player().apply {
            coords = outside
            pmoonStage = PmoonStage.BUILD_CAMPS
        }
        private val context = ProtectedAccessContextFactory.empty().copy(
            getCollision = { collision },
            getAreaChecker = { areas },
            getTeleportValidator = { PlayerTeleportValidator(emptySet()) },
            getEventBus = { events },
            getAlignment = { TextAlignment() },
        )
        val coroutine = GameCoroutine("moons-ruins-test")
        val access = ProtectedAccess(player, coroutine, context)
        var completion: Result<Unit>? = null
            private set

        init {
            collision.allocateIfAbsent(outside.x, outside.z, outside.level)
            for (x in 1408 until 1512 step 8) {
                for (z in 9600 until 9664 step 8) {
                    collision.allocateIfAbsent(x, z, 0)
                    collision.allocateIfAbsent(x, z, 1)
                }
            }
            val scripts = ScriptContext(events, CheatCommandMap(), EngineQueueCache())
            with(PerilousMoonsQuest(ruins, scenes, npcRepo, mockk())) { scripts.init() }
        }

        fun placeCampStove() {
            val shape = LocShape.CentrepieceStraight
            val stove = LocEntity(CAMP_STOVE.asRSCM(RSCMType.LOC), shape.id, LocAngle.West.id)
            val layer = LocLayerConstants.of(shape.id)
            storage.mapLocs[ZoneKey.from(STOVE_TILE), LocZoneKey(ZoneGrid.from(STOVE_TILE), layer)] = stove
        }

        fun hasCampStove(): Boolean =
            locRepo.findLoc(checkNotNull(regions[player.coords]).normal[STOVE_TILE], CAMP_STOVE)

        fun hasCampSpot(): Boolean =
            locRepo.findLoc(checkNotNull(regions[player.coords]).normal[CAMP_SPOT], CAMP_BOX)

        fun assertUnbuiltCamp() {
            assertEquals(1, player.inv.count(PmoonObj.BUILDING_SUPPLIES))
            assertEquals(PmoonStage.BUILD_CAMPS, player.pmoonStage)
            assertFalse(player.pmoonCamp1)
            assertTrue(hasCampSpot())
            assertFalse(hasCampStove())
        }

        fun startBuild() {
            start { with(ruins) { access.buildCamp() } }
            check(coroutine.isSuspended) { "Camp build did not reach its first delay: $completion" }
        }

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
            start {
                with(ruins) {
                    assertTrue(access.mayPass(passage))
                    assertTrue(access.arrive(passage))
                }
            }
            checkNotNull(completion) { "Passage did not complete without a dialogue" }.getOrThrow()
            movement.process(player)
        }

        fun tick() {
            player.currentMapClock++
            player.processedMapClock = player.currentMapClock
            coroutine.advance()
        }
    }

    companion object {
        private const val CAMP_BOX = "loc.pmoon_campbox"
        private const val CAMP_STOVE = "loc.pmoon_range"
        private val CAMP_SPOT = CoordGrid(1348, 9580)
        private val STOVE_TILE = CoordGrid(1349, 9580)
        private val restoreInventory = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                restoreInventory += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            restoreInventory += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            restoreInventory.asReversed().forEach { it() }
            restoreInventory.clear()
        }
    }
}
