package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.interact.NpcUInteractions
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.type.cert
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

@Execution(ExecutionMode.SAME_THREAD)
class RoomPuzzleEventsTest {
    @Test
    fun GameTestState.`a maze gate lets the player through both ways`() = runPuzzleTest { deps ->
        deps.rooms.enter(player, MazeRandomEvent.KIND, -1, -1, START, 500)
        player.placeAt(GATE_TILE)
        val gate =
            placeMapLoc(
                GATE_TILE,
                "loc.macro_maze_walllow",
                LocShape.WallStraight,
                LocAngle.East,
            )

        player.opLoc1(gate)
        advance(ticks = 5)
        assertEquals(GATE_TILE.translateX(1), player.coords)

        player.opLoc1(gate)
        advance(ticks = 5)
        assertEquals(GATE_TILE, player.coords)
    }

    @Test
    fun GameTestState.`the maze shows the reward left and counts it down until the room ends`() =
        runPuzzleTest { deps ->
            val limit = MazeRandomEvent.TIME_LIMIT_TICKS
            val room =
                checkNotNull(
                    deps.rooms.enter(player, MazeRandomEvent.KIND, -1, -1, START, limit),
                )
            deps.maze.showRewardLeft(player, room)
            assertEquals(100, player.vars["varp.macro_transmit"])
            assertTrue(player.ui.containsOverlay(MazeRandomEvent.TIMER_OVERLAY))

            advance(ticks = 51)
            // Entered between two cycles, so the room timer runs one tick ahead of the clock.
            assertTrue(player.vars["varp.macro_transmit"] in 90..91)

            advance(ticks = limit)
            assertFalse(deps.rooms.inRoom(player, MazeRandomEvent.KIND))
            assertFalse(player.ui.containsOverlay(MazeRandomEvent.TIMER_OVERLAY))
            assertEquals(0, player.vars["varp.macro_transmit"])
        }

    @Test
    fun GameTestState.`a large ore reward arrives noted, or falls noted when the inventory is full`() =
        runPuzzleTest { deps ->
            val noted = cert("obj.mithril_ore").id

            deps.rewards.give(player, "obj.mithril_ore", 177)
            assertEquals(listOf(noted to 177), player.inv.filterNotNull().map { it.id to it.count })

            player.fillInv()
            val filled = player.inv.objs.toList()
            deps.rewards.give(player, "obj.coal", 600)

            assertEquals(filled, player.inv.objs.toList())
            val dropped = deps.objs.findAll(player.coords).toList()
            assertEquals(listOf(cert("obj.coal").id to 600), dropped.map { it.type to it.count })
        }

    @Test
    fun GameTestState.`a maze gate clicked from the tile beside it is walked to and passed`() =
        runPuzzleTest { deps ->
            deps.rooms.enter(player, MazeRandomEvent.KIND, -1, -1, START, 500)
            val gate =
                placeMapLoc(
                    GATE_TILE,
                    "loc.macro_maze_walllow",
                    LocShape.WallStraight,
                    LocAngle.East,
                )
            player.placeAt(GATE_TILE.translateZ(1))

            player.opLoc1(gate)
            advance(ticks = 6)

            assertEquals(GATE_TILE.translateX(1), player.coords)
        }

    @Test
    fun GameTestState.`a maze chest gives one small find and costs a percent of the reward`() =
        runPuzzleTest { deps ->
            val room = checkNotNull(deps.rooms.enter(player, MazeRandomEvent.KIND, -1, -1, START, 500))
            deps.maze.showRewardLeft(player, room)
            val chest =
                placeMapLoc(
                    START.translateX(1),
                    MazeRandomEvent.CHEST,
                    LocShape.CentrepieceStraight,
                    LocAngle.West,
                )

            player.opLoc1(chest)
            advance(ticks = 4)

            assertEquals(1, player.inv.filterNotNull().size)
            assertEquals(99, player.vars["varp.macro_transmit"])
            assertTrue(deps.locs.findAll(chest.coords).none { it.id == chest.id })
        }

    @Test
    fun GameTestState.`prison pete rewards three right balloons in a row once`() =
        runPuzzleTest { deps ->
            val room = enterPrison(deps)
            val balloons = room.npcs.drop(1)
            val order = player.vars["varbit.prisonpete_multinpcs"]
            assertEquals(
                listOf(1, 2, 3, 4),
                balloons.map { deps.pete.animalOf(it, order) }.distinct().sorted(),
            )

            pop(deps, balloons[0])
            assertEquals(0, rewardCount())

            pullAndPop(deps, balloons, correct = true)
            pullAndPop(deps, balloons, correct = false)
            repeat(2) { pullAndPop(deps, balloons, correct = true) }
            assertTrue(deps.rooms.inRoom(player, PrisonPeteRandomEvent.KIND))

            pullAndPop(deps, balloons, correct = true)

            assertFalse(deps.rooms.inRoom(player, PrisonPeteRandomEvent.KIND))
            assertEquals(START, player.coords)
            assertEquals(0, player.vars["varbit.prisonpete_multinpcs"])
            assertTrue(rewardCount() > 0)
        }

    @Test
    fun GameTestState.`evil bob's portal asks before he sleeps and rewards once after that`() =
        runPuzzleTest { deps ->
            summon(deps, "evil_bob", "npc.macro_evil_bob_outside")
            val room = checkNotNull(deps.rooms.room(player))
            val bob = room.npcs.first()
            val arrival = player.coords
            val portal = spawnLoc(deps, arrival.translateX(1), "loc.macro_evil_bob_portal")
            settle()

            player.opLoc1(portal)
            advance(ticks = 3)
            assertModalOpen("interface.chatmenu")
            player.ifClose()
            assertTrue(deps.rooms.inRoom(player, EvilBobRandomEvent.KIND))

            player.inv[0] = InvObj(EvilBobRandomEvent.UNCOOKED_CORRECT, 1)
            player.withProtectedAccess {
                with(deps.bob) { feed(bob, EvilBobRandomEvent.UNCOOKED_CORRECT) }
            }
            settle()
            assertEquals(0, player.inv.count(EvilBobRandomEvent.UNCOOKED_CORRECT))
            assertFalse(bob.isSlotAssigned)

            player.opLoc1(portal)
            advance(ticks = 15)

            assertFalse(deps.rooms.inRoom(player, EvilBobRandomEvent.KIND))
            assertEquals(START, player.coords)
            assertTrue(rewardCount() > 0)
        }

    @Test
    fun GameTestState.`any fishing net works on evil bob's island and only event items stay behind`() =
        runPuzzleTest { deps ->
            summon(deps, "evil_bob", "npc.macro_evil_bob_outside")
            val nets =
                mapOf(
                    EvilBobRandomEvent.NET to EvilBobRandomEvent.SMALL_NET_SEQ,
                    EvilBobRandomEvent.SMALL_NET to EvilBobRandomEvent.SMALL_NET_SEQ,
                    EvilBobRandomEvent.BIG_NET to EvilBobRandomEvent.BIG_NET_SEQ,
                )
            for ((net, seq) in nets) {
                player.clearAllInvs()
                player.inv[0] = InvObj(net, 1)
                castNet(deps)
                assertEquals(seq.asRSCM(RSCMType.SEQ), player.pendingSequence.id)
                advance(ticks = 5)
                assertEquals(1, caughtFish())
            }

            player.clearAllInvs()
            player.inv[0] = InvObj("obj.fishing_rod", 1)
            castNet(deps)
            assertMessageSent(
                "You need a fishing net to fish here. There are some lying on the beach."
            )
            advance(ticks = 5)
            assertEquals(0, caughtFish())

            player.fillInv()
            player.inv[0] = InvObj(EvilBobRandomEvent.SMALL_NET, 1)
            castNet(deps)
            advance(ticks = 5)
            player.inv[1] = null
            assertEquals(0, caughtFish())

            player.inv[2] = InvObj(EvilBobRandomEvent.NET, 1)
            castNet(deps)
            advance(ticks = 5)
            assertEquals(1, caughtFish())

            castNetAndLeave(deps)
            assertEquals(0, caughtFish())
            assertEquals(0, player.inv.count(EvilBobRandomEvent.NET))
            assertEquals(1, player.inv.count(EvilBobRandomEvent.SMALL_NET))
        }

    @Test
    fun GameTestState.`the servant speaks when evil bob falls asleep and when asked again`() =
        runPuzzleTest { deps ->
            summon(deps, "evil_bob", "npc.macro_evil_bob_outside")
            val room = checkNotNull(deps.rooms.room(player))
            val bob = room.npcs.first { it.isType(EvilBobRandomEvent.BOB) }
            val servant = room.npcs.first { it.isType(EvilBobRandomEvent.SERVANT) }

            player.inv[0] = InvObj(EvilBobRandomEvent.UNCOOKED_CORRECT, 1)
            val fish = checkNotNull(player.inv[0])
            player.withProtectedAccess {
                deps.npcU.interactOp(
                    this,
                    bob,
                    inv,
                    0,
                    bob.visType,
                    checkNotNull(ServerCacheManager.getItem(fish.id)),
                )
            }
            assertTrue(room.npcs.any { it.isType(EvilBobRandomEvent.SLEEPING_BOB) })
            assertServantSpeaks()
            settle()

            player.placeAt(servant.coords.translateX(1))
            advance(ticks = 1)
            player.opNpc1(servant)
            advanceUntil({ player.ui.modals.isNotEmpty() })
            assertServantSpeaks()
        }

    @Test
    fun GameTestState.`evil bob's servant walks around his island`() = runPuzzleTest { deps ->
        summon(deps, "evil_bob", "npc.macro_evil_bob_outside")
        val room = checkNotNull(deps.rooms.room(player))
        val servant = room.npcs.first { it.isType(EvilBobRandomEvent.SERVANT) }

        assertEquals(NpcMode.Wander, servant.mode)
        assertTrue(servant.wanderRange > 0)
    }

    @Test
    fun GameTestState.`the mime is copied four times for one reward`() = runPuzzleTest { deps ->
        summon(deps, "mime", "npc.macro_mime_invitation")
        repeat(4) { round ->
            advanceUntil({ deps.mime.askedEmote(player) != 0 }, timeoutTicks = 100)
            val button = MimeRandomEvent.BUTTONS[deps.mime.askedEmote(player) - 1]
            val component = ServerCacheManager.fromComponent(button)
            player.ifButton(component)
            player.ifButton(component)
            advance(ticks = 2)
            if (round < 3) assertTrue(deps.visits.inRoom(player))
        }
        advance(ticks = 15)

        assertFalse(deps.visits.inRoom(player))
        assertEquals(START, player.coords)
        assertTrue(OUTFIT.sumOf { player.inv.count(it) } in 1..2)
    }

    private fun GameTestScope.castNet(deps: Deps) {
        val room = checkNotNull(deps.rooms.room(player))
        val spot = deps.rooms.local(room, FISHING_SPOT_TILE)
        player.withProtectedAccess { with(deps.bob) { fish(spot) } }
    }

    private fun GameTestScope.castNetAndLeave(deps: Deps) {
        castNet(deps)
        advance(ticks = 1)
        assertTrue(deps.rooms.leave(player))
        advance(ticks = 5)
    }

    private fun GameTestScope.caughtFish(): Int =
        player.inv.count(EvilBobRandomEvent.CAUGHT_CORRECT) +
            player.inv.count(EvilBobRandomEvent.CAUGHT_WRONG)

    private fun GameTestScope.assertServantSpeaks() {
        assertModalOpen("interface.chat_right")
        val coroutine = checkNotNull(player.activeCoroutine)
        coroutine.resumeWith(ResumePauseButtonInput("component.chat_right:continue", -1))
        assertModalOpen("interface.chat_left")
    }

    /** Room copies only answer spawned locs, so [placeMapLoc] cannot be used inside one. */
    private fun GameTestScope.spawnLoc(deps: Deps, coords: CoordGrid, name: String): BoundLocInfo {
        val info =
            deps.locs.add(coords, name, 1000, LocAngle.West, LocShape.CentrepieceStraight)
        return BoundLocInfo(info, checkNotNull(ServerCacheManager.getObject(info.id)))
    }

    private fun GameTestScope.enterPrison(deps: Deps): EventRooms.Room {
        summon(deps, "prison_pete", PrisonPeteRandomEvent.INVITATION)
        return checkNotNull(deps.rooms.room(player))
    }

    private fun GameTestScope.pullAndPop(deps: Deps, balloons: List<Npc>, correct: Boolean) {
        val room = checkNotNull(deps.rooms.room(player))
        val lever =
            spawnLoc(deps, deps.rooms.local(room, LEVER_TILE), PrisonPeteRandomEvent.LEVER)
        player.opLoc1(lever)
        advanceUntil({ deps.pete.wantedAnimal(player) != 0 }, timeoutTicks = 50)
        assertModalOpen(PrisonPeteRandomEvent.INTERFACE)
        player.ifClose()
        val wanted = deps.pete.wantedAnimal(player)
        val order = player.vars["varbit.prisonpete_multinpcs"]
        val balloon = balloons.first { (deps.pete.animalOf(it, order) == wanted) == correct }
        pop(deps, balloon)
    }

    private fun GameTestScope.pop(deps: Deps, balloon: Npc) {
        player.opNpc1(balloon)
        advanceUntil({ player.ui.modals.isNotEmpty() }, timeoutTicks = 50)
        settle()
    }

    private fun GameTestScope.summon(deps: Deps, key: String, type: String) {
        deps.cheats.execute(player, "randomevent", listOf(key))
        advance(ticks = 3)
        val npc =
            checkNotNull(
                npcRepo.findAll(ZoneKey.from(player.coords), 1).firstOrNull { it.isType(type) }
            )
        player.opNpc1(npc)
        advanceUntil({ player.ui.modals.isNotEmpty() })
        settle()
    }

    /** Plays out the dialogue that follows an arrival, delays included. */
    private fun GameTestScope.settle() {
        repeat(8) {
            skipDialogue()
            advance(ticks = 2)
        }
        if (CHAT_MODALS.any { player.ui.containsModal(it) }) {
            player.ifClose()
            advance(ticks = 1)
        }
    }

    /** Answers every open dialogue box, taking the first option of a choice. */
    private fun GameTestScope.skipDialogue() {
        repeat(20) {
            val button =
                when {
                    player.ui.containsModal("interface.chatmenu") -> "component.chatmenu:options"
                    player.ui.containsModal("interface.chat_left") -> "component.chat_left:continue"
                    player.ui.containsModal("interface.chat_right") -> "component.chat_right:continue"
                    else -> return
                }
            val sub = if (button == "component.chatmenu:options") 1 else -1
            val coroutine = player.activeCoroutine?.takeIf { it.isSuspended } ?: return
            coroutine.resumeWith(ResumePauseButtonInput(button, sub))
        }
    }

    private fun GameTestScope.rewardCount(): Int = player.inv.objs.count { it != null }

    private fun GameTestState.runPuzzleTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            null,
            RandomEvents::class,
            EventRoomsScript::class,
            EventVisits::class,
            MazeRandomEvent::class,
            PrisonPeteRandomEvent::class,
            EvilBobRandomEvent::class,
            MimeRandomEvent::class,
        ) { deps ->
            player.placeAt(START)
            for (x in -1..1) {
                for (z in -1..1) {
                    allocZoneCollision(START.translate(x * 8, z * 8))
                }
            }
            // The squares the rooms are copied from, so that their copies can be walked on.
            for (square in ROOM_SQUARES) {
                for (x in 0 until 64 step 8) {
                    for (z in 0 until 64 step 8) {
                        allocZoneCollision(square.translate(x, z))
                    }
                }
            }
            player.clearAllInvs()
            player.modLevel = Rights.ADMINISTRATOR
            player.observerUUID = 1L
            body(deps)
        }

    class Deps
    @Inject
    constructor(
        val cheats: CheatCommandMap,
        val rooms: EventRooms,
        val visits: EventVisits,
        val pete: PrisonPeteRandomEvent,
        val bob: EvilBobRandomEvent,
        val mime: MimeRandomEvent,
        val maze: MazeRandomEvent,
        val rewards: RandomEventRewards,
        val objs: ObjRepository,
        val locs: LocRepository,
        val npcU: NpcUInteractions,
    )

    private companion object {
        val CHAT_MODALS =
            listOf("interface.chatmenu", "interface.chat_left", "interface.chat_right")
        val START = CoordGrid(0, 50, 50, 20, 20)

        /** Scenery stands on [START] itself; this tile and the ones around it can be walked on. */
        val GATE_TILE = START.translateZ(1)
        val FISHING_SPOT_TILE = CoordGrid(2510, 4777)
        val LEVER_TILE = CoordGrid(2094, 4464)
        val ROOM_SQUARES =
            listOf(CoordGrid(2048, 4416), CoordGrid(2496, 4736), CoordGrid(1984, 4736))
        val OUTFIT =
            listOf(
                "obj.macro_mime_mask",
                "obj.macro_mime_top",
                "obj.macro_mime_legs",
                "obj.macro_mime_gloves",
                "obj.macro_mime_boots",
            )
    }
}
