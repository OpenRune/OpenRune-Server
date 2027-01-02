package org.rsmod.content.quest.area.varrock.demonslayer

import dev.openrune.ServerCacheManager
import dev.openrune.types.InventoryServerType
import dev.openrune.util.Wearpos
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import net.rsprot.protocol.game.incoming.misc.user.MoveGameClick
import net.rsprot.protocol.game.incoming.misc.user.MoveMinimapClick
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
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
import org.rsmod.api.game.process.player.PlayerRegionProcessor
import org.rsmod.api.game.process.world.WorldQueueListProcess
import org.rsmod.api.net.rsprot.handlers.MoveGameClickHandler
import org.rsmod.api.net.rsprot.handlers.MoveMinimapClickHandler
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.events.NpcHitEvents
import org.rsmod.api.npc.hit.modifier.StandardNpcHitModifier
import org.rsmod.api.npc.hit.processor.StandardNpcHitProcessor
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.cinematic.MinimapState
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.protect.clearPendingAction
import org.rsmod.api.player.ui.ifCloseSub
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
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.StepFactory
import org.rsmod.content.quest.manager.QuestScrollScript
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
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.InventoryBackingAccess
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.game.region.Region
import org.rsmod.game.region.RegionListLarge
import org.rsmod.game.region.RegionListSmall
import org.rsmod.game.region.RegionListWorldEntity
import org.rsmod.game.seq.EntitySeq
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@OptIn(InventoryBackingAccess::class)
class DelrithFightTest {
    @Test fun `cancelling before arrival releases the session and allows another summon`() {
        val f = Fixture()
        val region = f.summon()
        f.player.cancelActiveCoroutine()
        f.assertAborted(region)
        f.summon()
        assertEquals(1, f.sessions.size)
        f.player.cancelActiveCoroutine()
    }

    @Test fun `forced cancellation during Denath dialogue releases the lock and private npcs`() {
        val f = Fixture()
        val region = f.summon()
        f.awaitDialogue()
        assertEquals(MinimapState.MinimapHidden.varValue, f.player.vars["varbit.minimap_state"])
        assertEquals(1, f.player.vars[CUTSCENE_STATUS])
        f.assertPresentation(active = true)
        f.assertTabs(open = false)
        assertEquals(4, f.npcs.count())
        f.client.messages.clear()
        f.player.clearPendingAction(f.events)
        f.assertAborted(region)
        assertTrue(f.client.messages.any { it.javaClass.simpleName == "CamReset" })
    }

    @Test fun `a completed summon keeps Delrith and its protected region alive`() {
        val f = Fixture()
        val region = f.summon()
        assertNull(f.player.regionUid)
        f.finishSummon()
        f.processRegion()
        assertEquals(region.uid, f.player.regionUid)
        assertEquals(1, f.sessions.size)
        assertEquals(RETURN_TILE.packed, f.player.demonSlayerReturnTile)
        assertEquals(1, f.player.vars[SEEN_SUMMONING])
        assertEquals(MinimapState.Normal.varValue, f.player.vars["varbit.minimap_state"])
        f.assertPresentation(active = false)
        assertTrue(f.npcs.any { it.isType("npc.delrith") && it.isSlotAssigned })
        f.collectRegions()
        assertTrue(f.regionRepo.isValid(region))
        f.logout()
    }

    @Test fun `Delrith cannot be weakened without Silverlight equipped at impact`() {
        val f = Fixture()
        f.summon()
        f.finishSummon()
        val delrith = f.npcs.single { it.isType("npc.delrith") && it.isSlotAssigned }

        val delayedHit = f.queueHit(delrith, 2)
        f.land(delrith, f.queueHit(delrith, delrith.hitpoints - 2))
        assertEquals(2, delrith.hitpoints)
        f.land(delrith, delayedHit)
        assertEquals(1, delrith.hitpoints)
        f.land(delrith, f.queueHit(delrith, 2))
        assertEquals(1, delrith.hitpoints)
        assertTrue(delrith.isSlotAssigned)

        val silverlight = f.player.inv[0]
        f.player.inv.restoreSlot(0, null)
        f.player.worn.restoreSlot(Wearpos.RightHand.slot, silverlight)
        val silverlightHit = f.queueHit(delrith, 1)
        assertEquals(2, silverlightHit.damage)
        f.player.worn.restoreSlot(Wearpos.RightHand.slot, null)
        f.player.inv.restoreSlot(0, silverlight)
        f.land(delrith, silverlightHit)
        assertEquals(1, delrith.hitpoints)
        assertTrue(delrith.isSlotAssigned)

        f.player.inv.restoreSlot(0, null)
        f.player.worn.restoreSlot(Wearpos.RightHand.slot, silverlight)
        f.land(delrith, f.queueHit(delrith, 1))
        assertEquals(0, delrith.hitpoints)
        assertTrue(delrith.isVisType("npc.delrith"))

        f.tick()

        assertTrue(delrith.isSlotAssigned && delrith.isVisType("npc.delrith_weakened"))
        f.logout()
    }

    @Test fun `logout releases combat before login and preserves the static return tile`() {
        val f = Fixture()
        val region = f.summon()
        f.finishSummon()
        f.player.clearPendingAction(f.events)
        f.logout()
        f.assertReleased(region)
        assertEquals(RETURN_TILE.packed, f.player.demonSlayerReturnTile)
        f.player.lastKnownNormalCoord = CoordGrid.ZERO
        f.events.publish(SessionStateEvent.PrepareLogin(f.player))
        assertEquals(RETURN_TILE, f.player.coords)
        assertEquals(0, f.player.demonSlayerReturnTile)
        assertEquals(0, f.player.vars[SEEN_SUMMONING])
        assertEquals(0, f.player.vars[CUTSCENE_STATUS])
        f.assertTabs(open = true)
        f.processRegion()
        assertTrue(f.sessions.isEmpty(), "Login recovery must not immediately start another summon")
        assertEquals(0, f.player.demonSlayerReturnTile)
    }

    @Test fun `map and minimap clicks during the first Denath dialogue cannot route or end the summon`() {
        val f = Fixture()
        val region = f.summon()
        f.awaitDialogue()
        assertEquals(1, f.player.vars[CUTSCENE_STATUS])
        f.assertTabs(open = false)
        val coords = f.player.coords
        for (minimap in listOf(false, true)) {
            f.clickMap(minimap)
            assertNull(f.player.routeRequest)
            assertEquals(coords, f.player.coords)
            assertEquals(1, f.sessions.size)
            assertTrue(f.player.activeCoroutine?.isAwaiting(ResumePauseButtonInput::class) == true)
        }
        f.finishSummon()
        assertEquals(1, f.sessions.size)
        assertEquals(RETURN_TILE.packed, f.player.demonSlayerReturnTile)
        assertEquals(0, f.player.vars[CUTSCENE_STATUS])
        f.assertTabs(open = true)
        f.collectRegions()
        assertTrue(f.regionRepo.isValid(region))
        assertTrue(f.npcs.any { it.isType("npc.delrith") && it.isSlotAssigned })
        f.logout()
    }

    @Test fun `cancelling after logout unlocks the interface but keeps saved recovery information`() {
        val f = Fixture()
        val region = f.summon()
        f.awaitDialogue()
        f.logout()
        f.assertReleased(region)
        f.player.cancelActiveCoroutine()
        assertEquals(0, f.player.vars[CUTSCENE_STATUS])
        f.assertTabs(open = true)
        assertEquals(RETURN_TILE.packed, f.player.demonSlayerReturnTile)
        f.events.publish(SessionStateEvent.PrepareLogin(f.player))
        assertEquals(RETURN_TILE, f.player.coords)
    }

    @Test fun `login with saved interrupted cutscene state restores movement and minimap`() {
        val f = Fixture()
        f.player.coords = CoordGrid(10357, 119)
        f.player.demonSlayerReturnTile = RETURN_TILE.packed
        Cinematic.setHideToplevel(f.player, hide = true)
        VarPlayerIntMapSetter.set(f.player, "varbit.minimap_state", MinimapState.MinimapHidden.varValue)
        VarPlayerIntMapSetter.set(f.player, "varbit.fov_clamp", 1)
        VarPlayerIntMapSetter.set(f.player, "varbit.gravestone_tli_hide", 1)
        VarPlayerIntMapSetter.set(f.player, "varbit.draw_distance_max_override", 1)
        VarPlayerIntMapSetter.set(f.player, "varp.option_areasounds_override", 25)
        VarPlayerIntMapSetter.set(f.player, "varp.areasounds_override", 1)
        f.events.publish(SessionStateEvent.PrepareLogin(f.player))
        assertEquals(RETURN_TILE, f.player.coords)
        assertEquals(0, f.player.demonSlayerReturnTile)
        assertEquals(0, f.player.vars[CUTSCENE_STATUS])
        assertEquals(MinimapState.Normal.varValue, f.player.vars["varbit.minimap_state"])
        f.assertPresentation(active = false)
        f.processRegion()
        assertTrue(f.sessions.isEmpty())
    }

    @Test fun `login inside the trigger without a return marker waits for actual movement`() {
        val f = Fixture()
        f.events.publish(SessionStateEvent.PrepareLogin(f.player))
        f.processRegion()
        assertTrue(f.sessions.isEmpty())
        f.player.coords = f.player.coords.translateX(1)
        f.processRegion()
        assertEquals(1, f.sessions.size)
        f.player.cancelActiveCoroutine()
    }

    @Test fun `lethal hits weaken Delrith once on the following tick without replacing him`() {
        val f = Fixture()
        f.summon()
        f.finishSummon()
        f.player.clearPendingAction(f.events)
        val delrith = f.combatDelrith()
        val oldUid = delrith.uid
        delrith.queue("queue.hit", 3)
        delrith.timer("timer.npc_poison", 3)

        repeat(2) { f.lethalHit(delrith) }
        assertTrue(delrith.isVisType("npc.delrith"))
        assertFalse(f.player.ui.containsModal("interface.chat_right"))
        assertFalse("queue.death" in delrith.queueList)

        f.tick()

        assertSame(delrith, f.npcs[oldUid.slotId])
        assertNull(oldUid.resolve(f.npcs))
        assertTrue(delrith.isVisType("npc.delrith_weakened"))
        assertTrue(delrith.isValidTarget())
        assertTrue(delrith.queueList.isEmpty)
        assertFalse(delrith.timerMap.isNotEmpty)
        assertTrue(f.player.ui.containsModal("interface.chat_right"))
        assertTrue(NpcInteractions(f.events).hasOpTrigger(f.player, delrith, InteractionOp.Op1))
        f.logout()
    }

    @Test fun `logging out before weakening leaves no NPC or incantation to resume`() {
        val f = Fixture()
        val region = f.summon()
        f.finishSummon()
        f.lethalHit(f.combatDelrith())
        f.logout()

        f.tick()

        f.assertReleased(region)
        assertFalse(f.player.ui.containsModal("interface.chat_right"))
        assertEquals(DemonSlayerQuest.STAGE_KEYS, f.player.vars[QUEST_STAGE])
    }

    @Test fun `banishment exits before the scurry message and reward scroll`() {
        val f = Fixture()
        val region = f.summon()
        f.sayIncantation()
        f.awaitDialogue()
        f.client.messages.clear()

        f.continueBanishment()
        f.assertCompleted(region)
        val fadeOut = RunClientScript(948, listOf(0, 255, 0, 0, 15))
        val fadeIn = RunClientScript(948, listOf(0, 0, 0, 255, 15))
        assertTrue(fadeOut in f.client.messages)
        assertFalse(f.player.ui.containsModal("interface.questscroll"))

        f.tick()
        assertFalse(fadeIn in f.client.messages)
        f.client.messages.clear()
        f.tick()
        val scurry = f.client.messages.indexOfFirst { it.toString().contains("You scurry away") }
        assertTrue(scurry >= 0 && scurry < f.client.messages.indexOf(fadeIn))
        assertFalse(f.player.ui.containsModal("interface.questscroll"))

        f.tick()
        f.assertCompleted(region)
        assertTrue(f.player.ui.containsModal("interface.questscroll"))
        assertTrue(f.player.ui.containsOverlay("interface.fade_overlay"))
        f.player.ifCloseSub("interface.questscroll", f.events)
        assertFalse(f.player.ui.containsOverlay("interface.fade_overlay"))
    }

    @Test fun `forced cancellation during the exit fade keeps rewards and clears the overlay`() {
        val f = Fixture()
        val region = f.summon()
        f.sayIncantation()
        f.awaitDialogue()
        f.continueBanishment()
        assertTrue(f.player.ui.containsOverlay("interface.fade_overlay"))

        verify(exactly = 0) { f.musicPlayer.exitScene(any(), any()) }
        f.player.cancelActiveCoroutine()
        verify(exactly = 1) { f.musicPlayer.exitScene(f.player, any()) }
        f.logout()
        f.events.publish(SessionStateEvent.PrepareLogin(f.player))
        f.assertCompleted(region)
        assertFalse(f.player.ui.containsOverlay("interface.fade_overlay"))
        assertFalse(f.player.ui.containsModal("interface.questscroll"))
    }

    @Test fun `walking away from the final banishment message completes the quest once`() {
        val f = Fixture()
        val region = f.summon()
        f.sayIncantation()
        f.awaitDialogue()
        assertEquals(0, f.player.vars[SEEN_SUMMONING])
        assertTrue(f.player.ui.containsModal("interface.messagebox"))
        assertEquals(DemonSlayerQuest.STAGE_KEYS, f.player.vars[QUEST_STAGE])

        val nextTile = f.player.coords.translateX(1)
        f.clickMap(minimap = false, dest = nextTile)

        f.assertCompleted(region)
        f.processRegion()
        f.logout()
        f.assertCompleted(region)
    }

    @Test fun `cancelling during the banishment animation does not complete the quest`() {
        val f = Fixture()
        val region = f.summon()
        f.sayIncantation()
        f.tick()
        f.player.cancelActiveCoroutine()

        assertEquals(DemonSlayerQuest.STAGE_KEYS, f.player.vars[QUEST_STAGE])
        assertEquals(0, f.player.vars["varp.qp"])
        assertEquals(0, f.player.vars["varbit.quests_completed_count"])
        assertEquals(1, f.player.vars[SEEN_SUMMONING])
        assertFalse(f.player.ui.containsModal("interface.questscroll"))
        assertTrue(f.npcs.any { it.isVisType("npc.delrith_weakened") && it.isSlotAssigned })
        f.collectRegions()
        assertTrue(f.regionRepo.isValid(region))
        f.logout()
    }

    @Test fun `logout during the final message completes the quest before save`() {
        val f = Fixture()
        val region = f.summon()
        f.sayIncantation()
        f.awaitDialogue()

        f.logout()

        f.assertCompleted(region)
        f.events.publish(SessionStateEvent.PrepareLogin(f.player))
        f.assertCompleted(region)
    }

    private class Fixture {
        val client = RecordingClient()

        @OptIn(InternalApi::class)
        val player = Player().apply {
            client = this@Fixture.client
            uuid = 456L
            slotId = 1
            assignUid()
            coords = RETURN_TILE
            currentMapClock = 100
            processedMapClock = 100
            pendingSequence = EntitySeq.NULL
            pendingFaceAngle = EntityFaceAngle.NULL
            inv = Inventory(InventoryServerType(size = 28, flags = 0), arrayOfNulls(28))
            worn = Inventory(InventoryServerType(size = 14, flags = 0), arrayOfNulls(14))
            inv.restoreSlot(0, InvObj("obj.silverlight", 1))
        }
        val events = EventBus()
        val npcs = NpcList()
        private val collision = CollisionFlagMap()
        private val clock = MapClock(100)
        private val updates = ZoneUpdateMap()
        private val storage = LocZoneStorage()
        private val normal = LocRegistryNormal(updates, collision, storage)
        private val npcRegistry = NpcRegistry(npcs, collision, events)
        private val regions = RegionRegistry(RegionListSmall(), RegionListLarge(), RegionListWorldEntity(),
            normal, collision, storage, npcRegistry, ControllerRegistry(clock, ControllerList()),
            ZonePlayerActivityBitSet())
        val regionRepo = RegionRepository(regions)
        val musicPlayer =
            mockk<MusicPlayer>(relaxed = true) {
                every { enterScene(any(), any(), any()) } answers { thirdArg<() -> Unit>()() }
            }
        private val context = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events }, getAlignment = { TextAlignment() },
            getCollision = { collision }, getNpcList = { npcs },
            getTeleportValidator = { PlayerTeleportValidator(emptySet()) },
            getAreaChecker = { AreaChecker(regions, AreaIndex()) },
            getMusicPlayer = { musicPlayer },
        )
        private val factory = mockk<ProtectedAccessContextFactory> { every { create() } returns context }
        private val quest = DemonSlayerQuest(mockk(), mockk())
        private val players = PlayerList().also { it[player.slotId] = player }
        private val hitModifier = StandardNpcHitModifier(events)
        private val hitProcessor =
            StandardNpcHitProcessor(players, events, emptySet(), setOf(DelrithHitpointsFloor(players)))
        private val worldQueues = WorldQueueList()
        private val worldQueueProcess = WorldQueueListProcess(worldQueues)
        private val fight = DelrithFight(quest, mockk(relaxed = true), regionRepo,
            NpcRepository(clock, npcRegistry, npcs),
            LocRepository(clock, LocRegistry(storage, normal, LocRegistryRegion(updates, collision, storage, regions)), regions),
            WorldRepository(updates), ProtectedAccessLauncher(factory), AiPlayerInteractions(events, players), players,
            worldQueues, musicPlayer)
        private val movement = PlayerMovementProcessor(collision, RouteFactory(collision), StepFactory(collision), events)

        @Suppress("UNCHECKED_CAST")
        val sessions = DelrithFight::class.java.getDeclaredField("sessions").apply { isAccessible = true }
            .get(fight) as Map<Long, *>

        init {
            VarPlayerIntMapSetter.set(player, QUEST_STAGE, DemonSlayerQuest.STAGE_KEYS)
            VarPlayerIntMapSetter.set(player, DemonSlayerQuest.SILVERLIGHT_CASE, 1)
            val scripts = ScriptContext(events, CheatCommandMap(), EngineQueueCache())
            with(fight) { scripts.startup() }
            with(QuestScrollScript(events, musicPlayer)) { scripts.startup() }
            for (x in 3200..3255 step 8) for (z in 3344..3399 step 8) collision.allocateIfAbsent(x, z, 0)
            Cinematic.openTopLevelTabs(player, events)
        }
        private val regionProcessor = PlayerRegionProcessor(regions, events)
        fun processRegion() { regionProcessor.process(player) }

        fun summon(): Region {
            player.lastKnownNormalCoord = player.coords.translateX(-1)
            processRegion()
            assertEquals(1, sessions.size)
            return checkNotNull(sessions.values.single()).let { session ->
                session.javaClass.getDeclaredField("region").apply { isAccessible = true }.get(session) as Region
            }
        }

        fun awaitDialogue() {
            repeat(20) {
                if (player.activeCoroutine?.isAwaiting(ResumePauseButtonInput::class) == true) return
                tick()
            }
            fail<Unit>("Fight did not reach dialogue")
        }

        fun finishSummon() {
            repeat(200) {
                val coroutine = player.activeCoroutine ?: return
                if (coroutine.isIdle) return
                if (coroutine.isAwaiting(ResumePauseButtonInput::class)) {
                    val continueButton = when {
                        player.ui.containsModal("interface.chat_left") -> "component.chat_left:continue"
                        player.ui.containsModal("interface.chat_right") -> "component.chat_right:continue"
                        player.ui.containsModal("interface.messagebox") -> "component.messagebox:continue"
                        else -> error("No resumable dialogue is open")
                    }
                    coroutine.resumeWith(ResumePauseButtonInput(continueButton, -1))
                } else tick()
            }
            fail<Unit>("Summoning did not finish")
        }

        fun combatDelrith() = npcs.single { it.isVisType("npc.delrith") && it.isSlotAssigned }

        fun lethalHit(delrith: Npc) {
            delrith.hitpoints = 0
            delrith.queue("queue.death", 1)
            events.publish(NpcHitEvents.Impact(delrith, mockk()))
        }

        fun queueHit(npc: Npc, damage: Int): Hit =
            npc.queueHit(player, 1, HitType.Melee, damage, hitModifier)

        fun land(npc: Npc, hit: Hit) {
            with(hitProcessor) { StandardNpcAccess(npc, mockk(), mockk()).process(hit) }
        }

        fun sayIncantation() {
            finishSummon()
            player.clearPendingAction(events)
            val words = DemonSlayerQuest.INCANTATION_VARBITS
            words.forEachIndexed { i, varbit -> VarPlayerIntMapSetter.set(player, varbit, i) }
            lethalHit(combatDelrith())
            tick()
            player.resumeActiveCoroutine(ResumePauseButtonInput("component.chat_right:continue", -1))
            for (i in words.indices) {
                awaitDialogue()
                assertTrue(player.ui.containsModal("interface.chatmenu"))
                player.resumeActiveCoroutine(ResumePauseButtonInput("component.chatmenu:options", i + 1))
            }
        }

        fun continueBanishment() {
            player.resumeActiveCoroutine(ResumePauseButtonInput("component.messagebox:continue", -1))
        }

        fun tick() {
            player.currentMapClock++
            worldQueueProcess.process()
            player.processedMapClock = player.currentMapClock
            player.pendingSequence = EntitySeq.NULL
            player.pendingFaceAngle = EntityFaceAngle.NULL
            movement.process(player)
            player.activeCoroutine?.advance()
            PlayerFaceSquareProcessor().process(player)
        }

        fun logout() { events.publish(SessionStateEvent.Logout(player)) }
        fun collectRegions() { regions.removeInactiveSmallRegions(); regions.removeInactiveLargeRegions() }
        fun assertReleased(region: Region) {
            assertTrue(sessions.isEmpty())
            assertTrue(npcs.none { it.isSlotAssigned })
            collectRegions()
            assertFalse(regionRepo.isValid(region))
        }
        fun assertAborted(region: Region, returnTile: CoordGrid = RETURN_TILE) {
            assertEquals(returnTile, player.coords)
            assertEquals(0, player.demonSlayerReturnTile)
            assertEquals(0, player.vars[SEEN_SUMMONING])
            assertEquals(MinimapState.Normal.varValue, player.vars["varbit.minimap_state"])
            assertEquals(0, player.vars[CUTSCENE_STATUS])
            assertPresentation(active = false)
            assertTabs(open = true)
            assertReleased(region)
        }

        fun assertCompleted(region: Region) {
            assertAborted(region, CoordGrid(3212, 3373, 0))
            assertEquals(DemonSlayerQuest.STAGE_COMPLETE, player.vars[QUEST_STAGE])
            assertEquals(3, player.vars["varp.qp"])
            assertEquals(1, player.vars["varbit.quests_completed_count"])
        }

        fun assertTabs(open: Boolean) = assertEquals(open, player.ui.containsOverlay("interface.inventory"))

        fun assertPresentation(active: Boolean) {
            val expected = if (active) 1 else 0
            assertEquals(expected, player.vars["varbit.fov_clamp"])
            assertEquals(expected, player.vars["varbit.gravestone_tli_hide"])
            assertEquals(expected, player.vars["varbit.draw_distance_max_override"])
            assertEquals(expected, player.vars["varp.areasounds_override"])
            assertEquals(if (active) 25 else 0, player.vars["varp.option_areasounds_override"])
        }

        fun clickMap(minimap: Boolean, dest: CoordGrid = CoordGrid(3210, 3210)) {
            if (minimap) {
                MoveMinimapClickHandler(mockk(), events, collision).handle(player,
                    MoveMinimapClick(dest.x, dest.z, 0, 0, 0, 0, 0, 0))
            } else {
                MoveGameClickHandler(mockk(), events, collision).handle(player, MoveGameClick(dest.x, dest.z, 0))
            }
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
        private val RETURN_TILE = CoordGrid(3222, 3368)
        private const val SEEN_SUMMONING = "varbit.delrith_seen_summoning_cutscene"
        private const val CUTSCENE_STATUS = "varbit.cutscene_status"
        private const val QUEST_STAGE = "varbit.demonslayer_main"

        @JvmStatic @BeforeAll fun cache() { ServerCacheManager.init(240).close() }
    }
}
