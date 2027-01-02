package org.rsmod.content.quest.area.lumbridge

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.InventoryServerType
import dev.openrune.types.varp.VarpLifetime
import dev.openrune.util.Wearpos
import io.mockk.every
import io.mockk.mockk
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.startCoroutine
import net.rsprot.protocol.game.outgoing.camera.CamLookAtV3
import net.rsprot.protocol.game.outgoing.camera.CamMoveToV3
import net.rsprot.protocol.game.outgoing.interfaces.IfSetAnim
import net.rsprot.protocol.game.outgoing.sound.MidiJingle
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.game.process.player.PlayerFaceSquareProcessor
import org.rsmod.api.game.process.player.PlayerMovementProcessor
import org.rsmod.api.inv.LocUOpScript
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.events.PlayerTimerEvent
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.events.interact.OpEvent
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.interact.LocInteractions
import org.rsmod.api.player.interact.LocTInteractions
import org.rsmod.api.player.interact.LocUInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.protect.clearPendingAction
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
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
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.route.BoundValidator
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.StepFactory
import org.rsmod.content.quest.area.misthalin.lockedScene
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.Quest
import org.rsmod.content.quest.manager.QuestEvents
import org.rsmod.content.quest.manager.QuestScrollScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.area.AreaIndex
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.ControllerList
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.entity.util.EntityFaceAngle
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.region.RegionListLarge
import org.rsmod.game.region.RegionListSmall
import org.rsmod.game.region.RegionListWorldEntity
import org.rsmod.game.seq.EntitySeq
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class TheRestlessGhostInteractionTest {
    @Test fun `accepting Aereck's offer starts the quest without completing it`() {
        val f = Fixture()
        f.talk("npc.father_aereck")
        f.finish(listOf(3, 1))
        assertEquals(TheRestlessGhostStage.Started, f.quest.getQuestStage(f.player))
        assertEquals(TheRestlessGhostStage.Started, f.player.vars["varp.prieststart"])
        assertEquals(0, f.player.vars["varp.qp"])
    }

    @Test fun `declining Aereck's offer leaves the quest unstarted`() {
        val f = Fixture()
        f.talk("npc.father_aereck")
        f.finish(listOf(3, 2))
        assertTrue(f.quest.isQuestNotStarted(f.player))
    }

    @Test fun `Urhney gives the amulet after the player explains Aereck's problem`() {
        val f = Fixture(TheRestlessGhostStage.Started)
        f.talk("npc.father_urhney")
        f.finish(listOf(2, 1))
        assertEquals(1, f.player.inv.count("obj.amulet_of_ghostspeak"), f.output())
        assertEquals(TheRestlessGhostStage.HasAmulet, f.quest.getQuestStage(f.player))
    }

    @Test fun `a lost amulet can be replaced without duplicating a carried one`() {
        val f = Fixture(TheRestlessGhostStage.HasAmulet)
        repeat(2) {
            f.talk("npc.father_urhney")
            f.finish(listOf(2))
            assertEquals(1, f.player.inv.count("obj.amulet_of_ghostspeak"), f.output())
        }
        assertTrue(f.output().contains("What are you talking about?"))
    }

    @Test fun `the ghost cannot explain the skull without a worn amulet`() {
        val f = Fixture(TheRestlessGhostStage.HasAmulet)
        f.player.inv.set(0, InvObj("obj.amulet_of_ghostspeak", 1))
        f.talk("npc.ghostx")
        f.finish(listOf(1))
        assertEquals(TheRestlessGhostStage.HasAmulet, f.quest.getQuestStage(f.player))
        f.player.worn.set(Wearpos.Front.slot, f.player.inv[0])
        f.player.inv.set(0, null)
        f.talk("npc.ghostx")
        f.finish(listOf(1, 1))
        assertEquals(TheRestlessGhostStage.GhostSpoken, f.quest.getQuestStage(f.player))
    }

    @Test fun `altar search retrieves the skull and wakes a skeleton that attacks the player`() {
        val f = Fixture(TheRestlessGhostStage.GhostSpoken)
        f.searchAltar()
        f.finish()
        assertEquals(1, f.player.inv.count("obj.ghostskull"))
        assertEquals(TheRestlessGhostStage.SkullFound, f.quest.getQuestStage(f.player))
        val skeleton = f.npcs.single { it.isType("npc.skull_skeleton") }
        f.timer("timer.restless_skeleton_attack")
        assertNotNull(skeleton.interaction)
        assertNotNull(skeleton.routeRequest)
    }

    @Test fun `altar search preserves unrelated ghost control bits`() {
        val f = Fixture(TheRestlessGhostStage.GhostSpoken)
        VarPlayerIntMapSetter.set(f.player, "varp.restless_ghost_control", 8)
        f.searchAltar()
        f.finish()
        assertEquals(8, f.player.vars["varp.restless_ghost_control"] and 8)
        assertEquals(1, f.player.vars["varbit.restless_ghost_altar_var"])
        assertEquals(1, f.player.vars["varbit.restless_ghost_skeleton_var"])
    }

    @Test fun `a full inventory cannot consume the altar skull or wake the skeleton`() {
        val f = Fixture(TheRestlessGhostStage.GhostSpoken)
        for (slot in f.player.inv.objs.indices) f.player.inv.set(slot, InvObj("obj.bucket_empty", 1))
        f.searchAltar()
        f.finish()
        assertEquals(0, f.player.inv.count("obj.ghostskull"))
        assertEquals(0, f.player.vars["varbit.restless_ghost_altar_var"])
        assertEquals(0, f.npcs.count { it.isType("npc.skull_skeleton") })
        assertTrue(f.output().contains("enough inventory space"))
    }

    @Test fun `a lost skull can be retrieved again without waking another skeleton`() {
        val f = Fixture(TheRestlessGhostStage.GhostSpoken)
        f.searchAltar()
        f.finish()
        for (slot in f.player.inv.objs.indices) f.player.inv.set(slot, null)
        f.searchAltar()
        f.finish()
        assertEquals(1, f.player.inv.count("obj.ghostskull"))
        assertEquals(1, f.npcs.count { it.isType("npc.skull_skeleton") })
    }

    @Test fun `opening the coffin schedules one ghost and clears the rising tile`() {
        val f = Fixture(TheRestlessGhostStage.HasAmulet)
        f.coffin("loc.shutghostcoffin", InteractionOp.Op1)
        f.finish()
        assertNotEquals(0, f.player.restlessGhostRisingTile)
        f.timer("timer.restless_ghost_coffin_ghost")
        assertEquals(0, f.player.restlessGhostRisingTile)
        assertEquals(1, f.npcs.count { it.isType("npc.ghostx") })
        f.coffin("loc.shutghostcoffin", InteractionOp.Op1)
        f.finish()
        f.timer("timer.restless_ghost_coffin_ghost")
        assertEquals(1, f.npcs.count { it.isType("npc.ghostx") })
    }

    @Test fun `using the skull on a shut coffin asks the player to open it first`() {
        val f = Fixture(TheRestlessGhostStage.SkullFound)
        f.useSkull("loc.shutghostcoffin")
        f.finish()
        assertEquals(1, f.player.inv.count("obj.ghostskull"))
        assertEquals(0, f.player.vars["varbit.restless_ghost_coffin_var"])
        assertTrue(f.output().contains("Maybe I should open it first."))
    }

    @Test fun `skull commits on the next tick and rewards follow the final scene fade`() {
        val f = Fixture(TheRestlessGhostStage.SkullFound)
        f.useSkull("loc.openghostcoffin")
        f.untilPlacement()
        assertEquals(1, f.player.inv.count("obj.ghostskull"))
        assertEquals(TheRestlessGhostStage.SkullFound, f.quest.getQuestStage(f.player))
        assertEquals(0, f.player.vars["varbit.restless_ghost_coffin_var"])
        assertEquals(0, f.player.vars[RESTLESS_GHOST_REWARDS_PENDING])
        f.tick()
        assertEquals(0, f.player.inv.count("obj.ghostskull"))
        assertEquals(TheRestlessGhostStage.Complete, f.player.vars["varp.prieststart"])
        assertEquals(1, f.player.vars["varbit.restless_ghost_coffin_var"])
        assertEquals(ReleaseScene.ReturnTile.packed, f.player.restlessGhostReturnTile)
        assertEquals(1, f.player.vars[RESTLESS_GHOST_REWARDS_PENDING])
        assertEquals(0, f.player.vars["varp.qp"])
        assertEquals(0, f.player.statMap.getXP("stat.prayer"))
        assertFalse(f.player.ui.containsModal("interface.questscroll"))
        assertEquals(1, f.player.vars["varbit.cutscene_status"])
        assertFalse(f.player.ui.containsModal("interface.chat_left"))
        repeat(2) { f.tick() }
        assertTrue(f.player.ui.containsModal("interface.chat_left"))
        val head = ServerCacheManager.fromComponent("component.chat_left:head")
        assertTrue(f.packets().contains(IfSetAnim(head.interfaceId, head.component, -1)))
        val move = f.packets().filterIsInstance<CamMoveToV3>().first()
        val look = f.packets().filterIsInstance<CamLookAtV3>().first()
        assertEquals(100 to 100, move.rate to move.rate2)
        assertEquals(100 to 100, look.rate to look.rate2)
        repeat(16) { f.tick() }
        assertEquals(1, f.player.vars["varbit.cutscene_status"])
        f.tick()
        assertEquals(0, f.player.vars["varbit.cutscene_status"])
        assertEquals(ReleaseScene.ReturnTile, f.player.coords)
        assertEquals(0, f.player.vars["varp.qp"])
        assertTrue(f.player.ui.containsModal("interface.chat_left"))
        repeat(2) { f.tick() }
        assertEquals(0, f.player.vars["varp.qp"])
        assertEquals(1, f.player.vars[RESTLESS_GHOST_REWARDS_PENDING])
        f.tick()
        assertEquals(0, f.player.vars[RESTLESS_GHOST_REWARDS_PENDING])
        assertTrue(f.player.ui.containsModal("interface.questscroll"))
        assertEquals(1, f.player.vars["varp.qp"])
        assertEquals(1125, f.player.statMap.getXP("stat.prayer"))
        assertEquals(
            listOf("jingle.quest_complete_1".asRSCM() to 6325),
            f.packets().filterIsInstance<MidiJingle>().map { it.id to it.lengthInMillis },
        )
    }

    @Test fun `cancelling release restores world state and settles rewards once`() {
        for (ticks in 1..22) {
            val f = Fixture(TheRestlessGhostStage.SkullFound)
            f.useSkull("loc.openghostcoffin")
            f.untilPlacement()
            repeat(ticks) { f.tick() }
            assertEquals(0, f.player.vars["varp.qp"], "tick $ticks")
            assertEquals(0, f.player.statMap.getXP("stat.prayer"), "tick $ticks")
            f.cancel()
            assertEquals(ReleaseScene.ReturnTile, f.player.coords, "tick $ticks")
            assertEquals(0, f.player.vars["varbit.cutscene_status"], "tick $ticks")
            assertEquals(0, f.player.restlessGhostReturnTile, "tick $ticks")
            assertFalse(f.player.ui.containsOverlay("interface.fade_overlay"), "tick $ticks")
            assertEquals(TheRestlessGhostStage.Complete, f.quest.getQuestStage(f.player))
            assertEquals(0, f.player.inv.count("obj.ghostskull"))
            assertEquals(0, f.player.vars[RESTLESS_GHOST_REWARDS_PENDING])
            assertEquals(1, f.player.vars["varp.qp"])
            assertEquals(1125, f.player.statMap.getXP("stat.prayer"))
            assertFalse(f.quest.completeDeferredQuest(f.access(), RESTLESS_GHOST_REWARDS_PENDING))
            assertEquals(1, f.player.vars["varbit.quests_completed_count"])
        }
    }

    @Test fun `shared sequential and cut exits preserve their existing transition boundaries`() {
        for (exitCut in listOf(false, true)) {
            val f = Fixture()
            f.startScene(exitCut)
            f.tick()
            assertEquals(0, f.player.vars["varbit.cutscene_status"])
            f.tick()
            assertEquals(1, f.player.vars["varbit.cutscene_status"])
            repeat(3) { f.tick() }
            assertEquals(105, f.bodyTick)
            assertEquals(1, f.player.vars["varbit.cutscene_status"])
            repeat(if (exitCut) 1 else 2) { f.tick() }
            assertEquals(0, f.player.vars["varbit.cutscene_status"])
            f.finish()
            assertEquals(109, f.player.processedMapClock)
        }
    }

    @Test fun `returning the skull finishes the scene and grants the reward only once`() {
        val f = Fixture(TheRestlessGhostStage.SkullFound)
        f.useSkull("loc.openghostcoffin")
        f.finish()
        assertEquals(TheRestlessGhostStage.Complete, f.quest.getQuestStage(f.player))
        assertEquals(1, f.player.vars["varp.qp"])
        assertEquals(1125, f.player.statMap.getXP("stat.prayer"))
        assertEquals(0, f.player.inv.count("obj.ghostskull"))
        assertEquals(0, f.player.restlessGhostReturnTile)
        assertEquals(ReleaseScene.ReturnTile, f.player.coords)
        assertEquals(0, f.player.vars["varbit.cutscene_status"])
        assertTrue(f.player.ui.containsModal("interface.questscroll"))
        assertTrue(f.player.ui.containsOverlay("interface.fade_overlay"))
        repeat(5) { f.tick() }
        assertTrue(f.player.ui.containsModal("interface.questscroll"))
        assertTrue(f.player.ui.containsOverlay("interface.fade_overlay"))
        f.player.ifClose(f.events)
        assertFalse(f.player.ui.containsModal("interface.questscroll"))
        assertFalse(f.player.ui.containsOverlay("interface.fade_overlay"))
        f.player.clearPendingAction(f.events)
        f.quest.completeQuest(f.access())
        assertEquals(1, f.player.vars["varp.qp"])
        assertEquals(1125, f.player.statMap.getXP("stat.prayer"))
    }

    @Test fun `interruption before skull commit preserves the item and progress`() {
        val f = Fixture(TheRestlessGhostStage.SkullFound)
        f.useSkull("loc.openghostcoffin")
        f.untilPlacement()
        f.cancel()
        assertEquals(1, f.player.inv.count("obj.ghostskull"))
        assertEquals(TheRestlessGhostStage.SkullFound, f.quest.getQuestStage(f.player))
        assertEquals(0, f.player.vars["varbit.restless_ghost_coffin_var"])
        assertEquals(0, f.player.vars[RESTLESS_GHOST_REWARDS_PENDING])
        assertEquals(0, f.player.vars["varp.qp"])
        assertEquals(0, f.player.statMap.getXP("stat.prayer"))
    }

    @Test fun `a skull removed during placement cannot complete the quest`() {
        val f = Fixture(TheRestlessGhostStage.SkullFound)
        f.useSkull("loc.openghostcoffin")
        f.untilPlacement()
        f.player.inv.set(0, null)
        f.tick()
        assertEquals(TheRestlessGhostStage.SkullFound, f.quest.getQuestStage(f.player))
        assertEquals(0, f.player.vars["varbit.restless_ghost_coffin_var"])
        assertEquals(0, f.player.vars[RESTLESS_GHOST_REWARDS_PENDING])
        assertEquals(0, f.player.vars["varp.qp"])
        assertEquals(0, f.player.statMap.getXP("stat.prayer"))
    }

    @OptIn(InternalApi::class)
    @Test fun `saved pending completion survives a new player and is claimed once`() {
        val f = Fixture(TheRestlessGhostStage.SkullFound)
        f.useSkull("loc.openghostcoffin")
        f.untilPlacement()
        f.tick()
        val saved = f.player.vars.backing.filterKeys {
            ServerCacheManager.getVarp(it)?.scope == VarpLifetime.Perm
        }
        f.cancel()
        val restored = Fixture()
        restored.player.vars.backing.putAll(saved)
        restored.player.coords = CoordGrid(2000, 8000)
        assertEquals(TheRestlessGhostStage.Complete, restored.quest.getQuestStage(restored.player))
        assertEquals(1, restored.player.vars[RESTLESS_GHOST_REWARDS_PENDING])
        assertEquals(0, restored.player.vars["varp.qp"])
        restored.login()
        assertEquals(ReleaseScene.ReturnTile, restored.player.coords)
        assertEquals(0, restored.player.restlessGhostReturnTile)
        assertTrue(restored.player.ui.containsModal("interface.questscroll"))
        assertFalse(restored.player.ui.containsOverlay("interface.fade_overlay"))
        assertEquals(1, restored.player.vars["varp.qp"])
        assertEquals(1125, restored.player.statMap.getXP("stat.prayer"))
        assertEquals(0, restored.player.vars[RESTLESS_GHOST_REWARDS_PENDING])
        restored.player.ifClose(restored.events)
        restored.login()
        assertFalse(restored.player.ui.containsModal("interface.questscroll"))
        assertEquals(1, restored.player.vars["varp.qp"])
        assertEquals(1125, restored.player.statMap.getXP("stat.prayer"))
        assertEquals(1, restored.player.vars["varbit.quests_completed_count"])
    }

    @Test fun `closing a reward scroll preserves a fade owned by an active scene`() {
        val f = Fixture()
        f.access().ifOpenMain("interface.questscroll")
        f.access().fadeOverlay(0, 255, 0, 0, 50)
        f.player.ifClose(f.events)
        assertFalse(f.player.ui.containsModal("interface.questscroll"))
        assertTrue(f.player.ui.containsOverlay("interface.fade_overlay"))
    }

    @Test fun `completed quest coffin does not summon another ghost`() {
        val f = Fixture(TheRestlessGhostStage.Complete)
        f.coffin("loc.shutghostcoffin", InteractionOp.Op1)
        f.finish()
        assertEquals(0, f.player.restlessGhostRisingTile)
        f.timer("timer.restless_ghost_coffin_ghost")
        assertTrue(f.npcs.none { it.isType("npc.ghostx") })
    }

    @Test fun `login recovery returns to the graveyard and clears its saved exit`() {
        val f = Fixture()
        f.player.coords = CoordGrid(2000, 8000)
        f.player.restlessGhostReturnTile = ReleaseScene.ReturnTile.packed
        restoreRestlessGhostLogin(f.player)
        assertEquals(ReleaseScene.ReturnTile, f.player.coords)
        assertEquals(0, f.player.restlessGhostReturnTile)
        f.player.coords = CoordGrid(3222, 3218)
        restoreRestlessGhostLogin(f.player)
        assertEquals(CoordGrid(3222, 3218), f.player.coords)
    }

    @Test fun `scene coordinates remain inside the copied graveyard`() {
        assertRestlessGhostSceneCoords()
    }

    private class Fixture(stage: Int = TheRestlessGhostStage.NotStarted) {
        val quest = Quest(
            id = 120, key = "quest_restlessghost", rowID = 0, displayName = "The Restless Ghost",
            mapElement = null, startCoord = null, maxSteps = TheRestlessGhostStage.Complete,
            questPoints = 1, questVarp = "varp.prieststart", questVarbit = "varbit.restless_ghost_progress",
            rewards = rewards { xp("stat.prayer", 1125.0); extra("A Ghostspeak Amulet") },
            itemDisplay = ItemRewardDisplay("obj.ghostskull"),
        )
        private val client = RecordingClient()

        @OptIn(InternalApi::class)
        val player = Player().apply {
            this.client = this@Fixture.client
            uuid = 456L
            slotId = 1
            assignUid()
            coords = ReleaseScene.ReturnTile
            currentMapClock = 100
            processedMapClock = 100
            pendingSequence = EntitySeq.NULL
            pendingFaceAngle = EntityFaceAngle.NULL
            inv = Inventory(InventoryServerType(size = 28, flags = 0), arrayOfNulls(28))
            worn = Inventory(InventoryServerType(size = 14, flags = 0), arrayOfNulls(14))
        }
        val events = EventBus()
        val npcs = NpcList()
        private val collision = CollisionFlagMap()
        private lateinit var regions: RegionRegistry
        private lateinit var npcRepo: NpcRepository
        private val context = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events }, getAlignment = { TextAlignment() },
            getCollision = { collision }, getNpcList = { npcs },
            getTeleportValidator = { PlayerTeleportValidator(emptySet()) },
            getAreaChecker = { AreaChecker(regions, AreaIndex()) },
        )
        private val movement = PlayerMovementProcessor(collision, RouteFactory(collision), StepFactory(collision), events)
        private val coroutine = GameCoroutine("restless-ghost-test")
        private var result: Result<Unit>? = null

        init {
            val clock = MapClock(100)
            val updates = ZoneUpdateMap()
            val storage = LocZoneStorage()
            val normal = LocRegistryNormal(updates, collision, storage)
            val npcRegistry = NpcRegistry(npcs, collision, events)
            regions = RegionRegistry(RegionListSmall(), RegionListLarge(), RegionListWorldEntity(),
                normal, collision, storage, npcRegistry,
                ControllerRegistry(clock, ControllerList()), ZonePlayerActivityBitSet())
            val locs = LocRepository(clock, LocRegistry(storage, normal,
                LocRegistryRegion(updates, collision, storage, regions)), regions)
            npcRepo = NpcRepository(clock, npcRegistry, npcs)
            val scene = TheRestlessGhostCutscene(RegionRepository(regions), npcRepo, locs, WorldRepository(updates))
            val scripts = ScriptContext(events, CheatCommandMap(), EngineQueueCache())
            with(scene) { scripts.register() }
            with(TheRestlessGhostScenery(quest, locs, npcRepo, WorldRepository(updates), scene,
                AiPlayerInteractions(events, PlayerList()))) { scripts.register() }
            with(TheRestlessGhostDialogue(quest)) { scripts.register() }
            with(QuestEvents()) { scripts.startup() }
            with(QuestScrollScript(events, mockk(relaxed = true))) { scripts.startup() }
            val locU = LocUInteractions::class.java.getDeclaredConstructor(EventBus::class.java)
                .apply { isAccessible = true }.newInstance(events)
            val bridge = LocUOpScript::class.java.getDeclaredConstructor(LocUInteractions::class.java)
                .apply { isAccessible = true }.newInstance(locU)
            with(bridge) { scripts.startup() }
            quest.setQuestStage(access(), stage)
            for (level in 0..3) for (x in 3240..3263 step 8) for (z in 3176..3199 step 8) {
                collision.allocateIfAbsent(x, z, level)
            }
        }

        fun access() = ProtectedAccess(player, coroutine, context)

        fun talk(symbol: String) {
            val npc = Npc(symbol, player.coords.translateX(1))
            npcRepo.add(npc, 100)
            dispatch(NpcEvents.Op1(npc))
        }

        fun login() {
            val loginEvents = EventBus()
            val factory = mockk<ProtectedAccessContextFactory>()
            every { factory.create() } returns context
            val plugin = TheRestlessGhost(
                RegionRepository(regions), npcRepo, mockk(), mockk(),
                AiPlayerInteractions(loginEvents, PlayerList()), ProtectedAccessLauncher(factory),
            )
            with(plugin) {
                ScriptContext(loginEvents, CheatCommandMap(), EngineQueueCache()).startup()
            }
            loginEvents.publish(SessionStateEvent.PrepareLogin(player))
            loginEvents.publish(SessionStateEvent.Login(player))
        }

        fun timer(symbol: String) {
            events.publish(PlayerTimerEvent.Soft(player, symbol.asRSCM()))
        }

        fun searchAltar() {
            player.coords = CoordGrid(3120, 9566)
            dispatch(checkNotNull(LocInteractions(BoundValidator(collision), events)
                .opTrigger(player, loc("loc.restless_ghost_altar", player.coords), InteractionOp.Op1)))
        }

        fun coffin(symbol: String, op: InteractionOp) {
            dispatch(checkNotNull(LocInteractions(BoundValidator(collision), events)
                .opTrigger(player, loc(symbol, CoordGrid(3248, 3190)), op)))
        }

        fun useSkull(symbol: String) {
            player.inv.set(0, InvObj("obj.ghostskull", 1))
            val event = LocTInteractions(events).opTrigger(player, loc(symbol, CoordGrid(3248, 3190)),
                checkNotNull(ServerCacheManager.getItem("obj.ghostskull")),
                ServerCacheManager.fromComponent("component.inventory:items"), 0)
            dispatch(checkNotNull(event))
        }

        fun untilPlacement() {
            repeat(20) {
                if (output().contains("You put the skull in the coffin.")) return
                tick()
            }
            fail<Unit>("Skull placement did not start")
        }

        fun cancel() {
            coroutine.cancel()
            assertInstanceOf(CancellationException::class.java, result?.exceptionOrNull())
            result = null
            player.activeCoroutine = null
        }

        var bodyTick = 0

        fun startScene(exitCut: Boolean) {
            player.activeCoroutine = coroutine
            val block: suspend () -> Unit = {
                access().lockedScene(
                    vantage = ReleaseScene.Vantage,
                    faceAt = ReleaseScene.GhostTile,
                    camera = ReleaseScene.OpeningCamera,
                    returnTo = ReleaseScene.ReturnTile,
                    exitCut = exitCut,
                ) { bodyTick = player.processedMapClock }
            }
            block.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) { this@Fixture.result = result }
            })
        }

        fun tick() {
            player.currentMapClock++
            player.processedMapClock = player.currentMapClock
            player.pendingSequence = EntitySeq.NULL
            player.pendingFaceAngle = EntityFaceAngle.NULL
            movement.process(player)
            coroutine.advance()
            PlayerFaceSquareProcessor().process(player)
            result?.getOrThrow()
        }

        fun finish(options: List<Int> = emptyList()) {
            val selections = options.iterator()
            repeat(400) {
                if (coroutine.isIdle) return
                advance(selections)
            }
            fail<Unit>("Interaction did not finish: ${output()}")
        }

        private fun advance(selections: Iterator<Int>) {
            if (!coroutine.isAwaiting(ResumePauseButtonInput::class)) return tick()
            val parent = listOf("interface.chat_left", "interface.chat_right", "interface.messagebox", "interface.chatmenu", "interface.objectbox")
                .firstOrNull { player.ui.containsModal(it) }
                ?: error("Unknown dialogue: ${output()}")
            val input = when (parent) {
                "interface.chatmenu" -> ResumePauseButtonInput("component.chatmenu:options", if (selections.hasNext()) selections.next() else 1)
                "interface.objectbox" -> ResumePauseButtonInput("component.objectbox:universe", -1)
                "interface.chat_left" -> ResumePauseButtonInput("component.chat_left:continue", -1)
                "interface.chat_right" -> ResumePauseButtonInput("component.chat_right:continue", -1)
                else -> ResumePauseButtonInput("component.messagebox:continue", -1)
            }
            coroutine.resumeWith(input)
            result?.getOrThrow()
        }

        private fun dispatch(event: OpEvent) {
            player.clearPendingAction(events)
            result = null
            player.activeCoroutine = coroutine
            val block: suspend () -> Unit = { assertTrue(events.publish(access(), event)) }
            block.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) { this@Fixture.result = result }
            })
            result?.getOrThrow()
            PlayerFaceSquareProcessor().process(player)
        }

        fun packets(): List<Any> = client.messages

        fun output() = client.messages.joinToString("\n")

        private fun loc(symbol: String, coords: CoordGrid): BoundLocInfo {
            val type = checkNotNull(ServerCacheManager.getObject(symbol))
            return BoundLocInfo(LocInfo(2, coords, LocEntity(type.id, 10, 2)), type)
        }
    }

    private class RecordingClient : Client<Any, Any> {
        val messages = mutableListOf<Any>()
        override fun write(message: Any) { messages += message }
        override fun close() {}
        override fun read(player: Player) {}
        override fun flush() {}
        override fun flushHighPriority() {}
        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private val restored = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic @BeforeAll fun cache() {
            ServerCacheManager.init(240).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                restored += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            restored += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic @AfterAll fun restore() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}
