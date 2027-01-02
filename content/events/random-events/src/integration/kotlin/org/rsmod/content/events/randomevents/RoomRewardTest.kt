package org.rsmod.content.events.randomevents

import com.google.inject.AbstractModule
import com.google.inject.Provides
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.instances.InstanceAttributes
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class RoomRewardTest {
    @Test
    fun GameTestState.`the classroom doors pay nothing early and one book after passing`() =
        runRewardTest { deps ->
            start(deps.exam)
            val door = door(deps)
            player.opLoc1(door)
            advanceUntil({ player.ui.containsModal("interface.chatmenu") }, timeoutTicks = 10)
            answerDialogue(option = 2)
            player.ifClose()
            advance(ticks = 2)
            assertTrue(deps.rooms.inRoom(player, SurpriseExamRandomEvent.KIND))

            player.opLoc1(door)
            advanceUntil({ player.ui.containsModal("interface.chatmenu") }, timeoutTicks = 10)
            answerDialogue(option = 1)
            player.ifClose()
            advance(ticks = 2)
            assertEquals(START, player.coords)
            assertEquals(0, player.inv.filterNotNull().size)

            start(deps.exam)
            pass(deps)
            assertEquals(0, books())
            assertTrue(deps.rooms.inRoom(player, SurpriseExamRandomEvent.KIND))
            player.ifClose()

            val exit = door(deps)
            player.opLoc1(exit)
            player.opLoc1(exit)
            advance(ticks = 5)
            assertEquals(START, player.coords)
            assertEquals(1, player.inv.filterNotNull().size)
            assertEquals(1, books())
        }

    @Test
    fun GameTestState.`a passed exam pays once when the player logs out`() =
        runRewardTest { deps ->
            start(deps.exam)
            pass(deps)

            eventBus.publish(SessionStateEvent.LogoutRequest(player))
            eventBus.publish(SessionStateEvent.Logout(player))

            assertEquals(1, player.inv.filterNotNull().size)
            assertEquals(1, books())
        }

    @Test
    fun GameTestState.`a full inventory gets the book on the old tile after a lost connection`() =
        runRewardTest { deps ->
            start(deps.exam)
            pass(deps)
            player.fillInv()

            eventBus.publish(SessionStateEvent.Logout(player))

            assertEquals(0, books())
            assertEquals(1, deps.ground(START, SurpriseExamRandomEvent.BOOK))
        }

    @Test
    fun GameTestState.`an unfinished exam pays nothing on logout and a second book is a gift`() =
        runRewardTest { deps ->
            start(deps.exam)
            eventBus.publish(SessionStateEvent.LogoutRequest(player))
            player.ifClose()
            assertEquals(0, player.inv.filterNotNull().size)

            player.inv[0] = InvObj(SurpriseExamRandomEvent.BOOK, 1)
            start(deps.exam)
            pass(deps)
            assertTrue(deps.rooms.leave(player))
            assertEquals(1, books())
            assertEquals(2, player.inv.filterNotNull().size)
        }

    @Test
    fun GameTestState.`a book of knowledge is read once for fifteen times the level`() =
        runRewardTest {
            player.inv[0] = InvObj(SurpriseExamRandomEvent.BOOK, 1)
            player.setBaseLevel("stat.attack", 1)
            repeat(2) {
                player.withProtectedAccess { opHeld1(0) }
                player.activeCoroutine?.resumeWith(
                    ResumePauseButtonInput("component.xpreward:universe", 0)
                )
                player.ifClose()
            }
            assertEquals(0, books())
            assertEquals(15, player.statMap.getXP("stat.attack"))
        }

    @Test
    fun GameTestState.`what the player drops in a room comes back and event items do not`() =
        runRewardTest { deps ->
            start(deps.bob)
            val room = checkNotNull(deps.rooms.room(player))
            player.ifClose()
            deps.drop(player, "obj.coins", 500)
            deps.drop(player, "obj.abyssal_whip", 1)
            deps.drop(player, EvilBobRandomEvent.NET, 1)

            assertTrue(deps.rooms.leave(player))

            assertEquals(500, player.inv.count("obj.coins"))
            assertEquals(1, player.inv.count("obj.abyssal_whip"))
            assertEquals(0, player.inv.count(EvilBobRandomEvent.NET))
            assertTrue(room.region!!.toZoneList().all { deps.objs.findAll(it).none() })
        }

    @Test
    fun GameTestState.`a full inventory finds its drops on the old tile once the room ends`() =
        runRewardTest { deps ->
            start(deps.bob)
            player.ifClose()
            player.fillInv()
            val filled = player.inv.objs.toList()
            deps.drop(player, "obj.abyssal_whip", 1)
            deps.drop(player, "obj.cert_coal", 40)

            eventBus.publish(SessionStateEvent.LogoutRequest(player))
            eventBus.publish(SessionStateEvent.Logout(player))

            assertEquals(filled, player.inv.objs.toList())
            assertEquals(1, deps.ground(START, "obj.abyssal_whip"))
            val coal = "obj.cert_coal".asRSCM(RSCMType.OBJ)
            assertEquals(40, deps.objs.findAll(START).single { it.type == coal }.count)
        }

    @Test
    fun GameTestState.`an exam ends after three wrong answers and pays nothing`() =
        runRewardTest { deps ->
            start(deps.exam)
            finishDialogue()
            val room = checkNotNull(deps.rooms.room(player))
            val exam = room.state as SurpriseExamRandomEvent.Exam
            repeat(SurpriseExamRandomEvent.MAX_MISTAKES) {
                val wrong = exam.question.answer.inv() and 0x7FFF
                val picks = (0 until 15).filter { wrong and (1 shl it) != 0 }.take(3)
                val selection = picks.sumOf { 1 shl it }
                VarPlayerIntMapSetter.set(player, SurpriseExamRandomEvent.SELECTION, selection)
                player.ifButton(
                    ServerCacheManager.fromComponent(SurpriseExamRandomEvent.CONFIRM)
                )
                advance(ticks = 1)
                finishDialogue()
            }
            assertTrue(exam.over)
            assertFalse(exam.passed)
            assertTrue(deps.rooms.leave(player))
            assertEquals(0, player.inv.filterNotNull().size)
        }

    @Test
    fun GameTestState.`a room leaves no ground items behind and cannot be teleported out of`() =
        runRewardTest { deps ->
            start(deps.bob)
            val room = checkNotNull(deps.rooms.room(player))
            val nets = EvilBobRandomEvent.NET_TILES.map { deps.rooms.local(room, it) }
            assertTrue(nets.all { deps.ground(it, EvilBobRandomEvent.NET) == 1 })

            player.ifClose()
            val before = player.coords
            player.withProtectedAccess { telejump(START) }
            assertEquals(before, player.coords)
            assertMessageSent(EventRoomTeleportHook.DENIAL)

            assertTrue(deps.rooms.leave(player))
            assertTrue(nets.all { deps.ground(it, EvilBobRandomEvent.NET) == 0 })
            player.withProtectedAccess { telejump(START.translate(1, 0)) }
            assertEquals(START.translate(1, 0), player.coords)
        }

    @Test
    fun GameTestState.`no event room can be teleported out of or interrupted by another event`() =
        runRewardTest { deps ->
            deps.rooms.enter(player, BeekeeperRandomEvent.KIND, -1, -1, START.translate(4, 4), 100)
            assertHeldInRoom(deps)
            deps.rooms.leave(player)

            deps.visits.enter(player, DrillDemonRandomEvent.EVENT)
            assertHeldInRoom(deps)
            deps.visits.leave(player)

            assertEquals(START, player.coords)
            player.withProtectedAccess { telejump(START.translate(1, 0)) }
            assertEquals(START.translate(1, 0), player.coords)

            player.attr[InstanceAttributes.LOGIN_EXIT_COORD] = START.packed
            deps.cheats.execute(player, "randomevent", listOf(deps.bob.key))
            assertTrue(deps.events.isActive(player))
        }

    private fun GameTestScope.assertHeldInRoom(deps: Deps) {
        val before = player.coords
        player.withProtectedAccess { telejump(START) }
        assertEquals(before, player.coords)
        deps.cheats.execute(player, "randomevent", listOf(deps.bob.key))
        advance(ticks = 3)
        assertFalse(deps.events.isActive(player))
    }

    private fun GameTestScope.start(event: RandomEvent) {
        val type = checkNotNull(ServerCacheManager.getNpc(event.npc.asRSCM(RSCMType.NPC)))
        val npc = spawnNpc(player.coords.translate(1, 0), type)
        player.withProtectedAccess { with(event) { interact(npc) } }
        repeat(3) { answerDialogue() }
        advance(ticks = 3)
    }

    private fun GameTestScope.pass(deps: Deps) {
        finishDialogue()
        val room = checkNotNull(deps.rooms.room(player))
        val exam = room.state as SurpriseExamRandomEvent.Exam
        repeat(SurpriseExamRandomEvent.QUESTIONS) {
            assertModalOpen(SurpriseExamRandomEvent.INTERFACE)
            VarPlayerIntMapSetter.set(
                player,
                SurpriseExamRandomEvent.SELECTION,
                exam.question.answer,
            )
            val confirm = ServerCacheManager.fromComponent(SurpriseExamRandomEvent.CONFIRM)
            player.ifButton(confirm)
            player.ifButton(confirm)
            advance(ticks = 1)
            finishDialogue()
        }
        assertTrue(exam.passed)
    }

    private fun GameTestScope.door(deps: Deps): BoundLocInfo {
        val room = checkNotNull(deps.rooms.room(player))
        player.ifClose()
        player.placeAt(deps.rooms.local(room, DOOR_TILE.translate(0, -1)))
        advance(ticks = 1)
        return spawnLoc(
            deps,
            deps.rooms.local(room, DOOR_TILE),
            "loc.pattern_door_c",
            LocShape.WallStraight,
            LocAngle.South,
        )
    }

    /** Room copies only answer spawned locs, so [placeMapLoc] cannot be used inside one. */
    private fun GameTestScope.spawnLoc(
        deps: Deps,
        coords: CoordGrid,
        name: String,
        shape: LocShape,
        angle: LocAngle,
    ): BoundLocInfo {
        val info = deps.locs.add(coords, name, 1000, angle, shape)
        return BoundLocInfo(info, checkNotNull(ServerCacheManager.getObject(info.id)))
    }

    private fun GameTestScope.books(): Int = player.inv.count(SurpriseExamRandomEvent.BOOK)

    private fun GameTestState.runRewardTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            TeleportHookModule,
            RandomEvents::class,
            EventRoomsScript::class,
            EventVisits::class,
            EvilBobRandomEvent::class,
            SurpriseExamRandomEvent::class,
        ) { deps ->
            player.placeAt(START)
            for (square in listOf(START.translate(-32, -32)) + ROOM_SQUARES) {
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
        val events: RandomEvents,
        val rooms: EventRooms,
        val visits: EventVisits,
        val bob: EvilBobRandomEvent,
        val exam: SurpriseExamRandomEvent,
        val locs: LocRepository,
        val objs: ObjRepository,
    ) {
        fun ground(tile: CoordGrid, obj: String): Int =
            objs.findAll(tile).count { it.type == obj.asRSCM(RSCMType.OBJ) }

        fun drop(player: Player, obj: String, count: Int) {
            objs.add(obj, player.coords.translate(1, 1), 200, player, count)
        }
    }

    private object TeleportHookModule : AbstractModule() {
        @Provides
        fun teleports(hook: EventRoomTeleportHook): PlayerTeleportValidator =
            PlayerTeleportValidator(setOf(hook))
    }

    private companion object {
        val START = CoordGrid(0, 50, 50, 20, 20)
        val DOOR_TILE = CoordGrid(1886, 5033)
        val ROOM_SQUARES =
            listOf(
                CoordGrid(2432, 4736),
                CoordGrid(2496, 4736),
                CoordGrid(1856, 4992),
            )
    }
}
