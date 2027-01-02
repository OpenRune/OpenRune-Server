package org.rsmod.content.events.randomevents

import com.google.inject.AbstractModule
import com.google.inject.Provides
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class RoomRewardTest {
    @Test
    fun GameTestState.`walking away from the freed royal still pays one token`() =
        runRewardTest { deps ->
            player.fillInv()
            start(deps.frog)
            continueDialogue()
            player.ifClose()
            val room = checkNotNull(deps.visits.roomOf(player))
            val royal = room.npcs.first { it.isType(FrogRandomEvent.ROYAL) }

            player.opNpc1(royal)
            advanceUntil({ player.ui.containsModal("interface.chat_left") }, timeoutTicks = 30)
            answer()
            answer(option = 1)
            advanceUntil({ player.ui.containsModal("interface.chat_right") })
            answer()
            advanceUntil({ player.ui.containsModal("interface.chat_left") }, timeoutTicks = 20)
            advance(ticks = 5)
            assertTrue(deps.visits.inRoom(player))

            player.moveGameClick(player.coords.translate(0, 1))
            advance(ticks = 5)
            assertFalse(deps.visits.inRoom(player))
            assertEquals(1, deps.ground(START, FrogRandomEvent.TOKEN))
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

    private fun GameTestScope.start(event: RandomEvent) {
        val type = checkNotNull(ServerCacheManager.getNpc(event.npc.asRSCM(RSCMType.NPC)))
        val npc = spawnNpc(player.coords.translate(1, 0), type)
        player.withProtectedAccess { with(event) { interact(npc) } }
        answer()
        answer()
        advance(ticks = 3)
    }

    private fun GameTestScope.answer(option: Int = 1): Boolean {
        val button =
            when {
                player.ui.containsModal("interface.chatmenu") -> "component.chatmenu:options"
                player.ui.containsModal("interface.chat_left") -> "component.chat_left:continue"
                player.ui.containsModal("interface.chat_right") -> "component.chat_right:continue"
                else -> return false
            }
        val sub = if (button == "component.chatmenu:options") option else -1
        player.resumeActiveCoroutine(ResumePauseButtonInput(button, sub))
        return true
    }

    private fun GameTestScope.continueDialogue() {
        repeat(20) {
            if (!answer()) return
            advance(ticks = 1)
        }
    }

    private fun GameTestState.runRewardTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            TeleportHookModule,
            RandomEvents::class,
            EventRoomsScript::class,
            EventVisits::class,
            FrogRandomEvent::class,
            EvilBobRandomEvent::class,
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
            player.observerUUID = 1L
            body(deps)
        }

    class Deps
    @Inject
    constructor(
        val rooms: EventRooms,
        val visits: EventVisits,
        val frog: FrogRandomEvent,
        val bob: EvilBobRandomEvent,
        val objs: ObjRepository,
    ) {
        fun ground(tile: CoordGrid, obj: String): Int =
            objs.findAll(tile).count { it.type == obj.asRSCM(RSCMType.OBJ) }
    }

    private object TeleportHookModule : AbstractModule() {
        @Provides
        fun teleports(hook: EventRoomTeleportHook): PlayerTeleportValidator =
            PlayerTeleportValidator(setOf(hook))
    }

    private companion object {
        val START = CoordGrid(0, 50, 50, 20, 20)
        val ROOM_SQUARES =
            listOf(
                CoordGrid(2432, 4736),
                CoordGrid(2496, 4736),
            )
    }
}
