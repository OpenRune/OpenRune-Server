package org.rsmod.api.mechanics.toxins.impl

import org.junit.jupiter.api.Test
import org.rsmod.api.game.process.player.PlayerTimerProcessor
import org.rsmod.api.mechanics.toxins.PlayerPoisonTimerScript
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.entity.player.SessionStateEvent

class DiseaseImmunityRelogTest {
    @Test
    fun GameTestState.`one remaining tick of immunity survives relog and then expires`() =
        runInjectedGameTest(PlayerTimerProcessor::class, null, PlayerPoisonTimerScript::class) { timers ->
            player.currentMapClock = mapClock.cycle
            PlayerDisease.grantImmunity(player, duration = 30)
            repeat(29) { mapClock.tick() }
            player.currentMapClock = mapClock.cycle

            eventBus.publish(SessionStateEvent.Logout(player))
            player.clearTimer(PlayerDisease.IMMUNITY_TIMER)
            repeat(60) { mapClock.tick() }
            eventBus.publish(SessionStateEvent.Login(player))

            assertTrue(PlayerDisease.hasImmunity(player))
            mapClock.tick()
            player.currentMapClock = mapClock.cycle
            timers.process(player)
            assertFalse(PlayerDisease.hasImmunity(player))
        }
}
