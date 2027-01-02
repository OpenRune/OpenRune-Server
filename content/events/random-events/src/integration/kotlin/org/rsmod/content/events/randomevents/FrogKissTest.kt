package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class FrogKissTest {
    @Test
    fun GameTestState.`player and frog kiss together before the frog turns into a royal`() =
        runInjectedGameTest(
            Deps::class,
            null,
            RandomEvents::class,
            EventVisits::class,
            FrogRandomEvent::class,
        ) { deps ->
            player.placeAt(START)
            for (x in -1..1) {
                for (z in -1..1) {
                    allocZoneCollision(START.translate(x * 8, z * 8))
                }
            }
            player.clearAllInvs()
            player.observerUUID = 1L
            val type = ServerCacheManager.getNpc(FrogRandomEvent.INVITATION.asRSCM(RSCMType.NPC))
            val crier = spawnNpc(START.translate(1, 0), checkNotNull(type))
            player.withProtectedAccess { with(deps.frog) { interact(crier) } }
            answerDialogue()
            answerDialogue(option = 1)

            assertEquals(seq(FrogRandomEvent.PLAYER_KISS_SEQ), player.pendingSequence.id)
            assertEquals(seq(FrogRandomEvent.FROG_KISS_SEQ), crier.pendingSequence.id)

            advanceUntil({ crier.visType.internalName in FrogRandomEvent.ROYAL_FORMS })
            advanceUntil({ player.ui.containsModal("interface.chat_left") })
            assertEquals(1, player.inv.count(FrogRandomEvent.TOKEN))
            assertFalse(deps.visits.inRoom(player))

            answerDialogue()
            answerDialogue(option = 2)
            finishDialogue()
            advance(ticks = 5)
            assertEquals(START, player.coords)
            assertEquals(1, player.inv.count(FrogRandomEvent.TOKEN))
        }

    @Test
    fun GameTestState.`frogland is only for who asks and turns the player back on leaving`() =
        runInjectedGameTest(
            Deps::class,
            null,
            RandomEvents::class,
            EventVisits::class,
            FrogRandomEvent::class,
        ) { deps ->
            player.placeAt(START)
            for (x in -1..1) {
                for (z in -1..1) {
                    allocZoneCollision(START.translate(x * 8, z * 8))
                }
            }
            player.clearAllInvs()
            player.observerUUID = 1L
            player.fillInv()
            val type = ServerCacheManager.getNpc(FrogRandomEvent.INVITATION.asRSCM(RSCMType.NPC))
            val crier = spawnNpc(START.translate(1, 0), checkNotNull(type))
            player.withProtectedAccess { with(deps.frog) { interact(crier) } }
            answerDialogue()
            answerDialogue(option = 2)
            advanceUntil({ player.ui.containsModal("interface.chat_left") })
            finishDialogue()
            advanceUntil({ deps.visits.inRoom(player) })
            assertTrue(player.transmog != null)
            val token = FrogRandomEvent.TOKEN.asRSCM(RSCMType.OBJ)
            assertEquals(1, deps.objs.findAll(START).count { it.type == token })

            eventBus.publish(SessionStateEvent.Logout(player))
            assertEquals(null, player.transmog)
            assertEquals(1, deps.objs.findAll(START).count { it.type == token })
        }

    private fun seq(symbol: String): Int = symbol.asRSCM(RSCMType.SEQ)

    class Deps
    @Inject
    constructor(val visits: EventVisits, val frog: FrogRandomEvent, val objs: ObjRepository)

    private companion object {
        val START = CoordGrid(0, 50, 50, 20, 20)
    }
}
