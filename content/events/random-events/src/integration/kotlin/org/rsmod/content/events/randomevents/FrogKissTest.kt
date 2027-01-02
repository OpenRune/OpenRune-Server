package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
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
            repeat(3) { continueChat() }
            player.ifClose()
            advance(ticks = 2)
            val room = checkNotNull(deps.visits.roomOf(player))
            val royal = room.npcs.first { it.isType(FrogRandomEvent.ROYAL) }

            player.opNpc1(royal)
            advanceUntil({ player.ui.containsModal("interface.chat_left") })
            continueChat()
            player.resumeActiveCoroutine(ResumePauseButtonInput("component.chatmenu:options", 1))
            advanceUntil({ player.ui.containsModal("interface.chat_right") })
            player.resumeActiveCoroutine(ResumePauseButtonInput("component.chat_right:continue", -1))

            assertEquals(seq(FrogRandomEvent.PLAYER_KISS_SEQ), player.pendingSequence.id)
            assertEquals(seq(FrogRandomEvent.FROG_KISS_SEQ), royal.pendingSequence.id)

            advanceUntil({ royal.visType.internalName in FrogRandomEvent.ROYAL_FORMS })
        }

    private fun GameTestScope.continueChat() {
        if (player.ui.containsModal("interface.chat_left")) {
            player.resumeActiveCoroutine(ResumePauseButtonInput("component.chat_left:continue", -1))
        }
        advance(ticks = 1)
    }

    private fun seq(symbol: String): Int = symbol.asRSCM(RSCMType.SEQ)

    class Deps
    @Inject
    constructor(val visits: EventVisits, val frog: FrogRandomEvent)

    private companion object {
        val START = CoordGrid(0, 50, 50, 20, 20)
    }
}
