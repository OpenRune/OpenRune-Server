package org.rsmod.api.game.process.player

import dev.openrune.ServerCacheManager
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.entity.util.ShuffledPlayerList

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class PlayerDeferredLogoutTest {
    private val events = EventBus()
    private val playerList = PlayerList()
    private val logoutProcessor = mockk<PlayerLogoutProcessor>(relaxed = true)
    private val process =
        PlayerLogoutProcess(
            eventBus = events,
            playerList = ShuffledPlayerList(playerList),
            accountRegistry = mockk(relaxed = true),
            exceptionHandler = mockk(relaxed = true),
            logoutProcessor = logoutProcessor,
            engineQueues = mockk(relaxed = true),
        )
    private val player = Player().apply { currentMapClock = OUT_OF_COMBAT_CLOCK }

    @Test
    fun `a deferred logout is requested once and finishes after the deferred cycles`() {
        var requests = 0
        events.subscribeUnbound(SessionStateEvent.LogoutRequest::class.java) {
            requests++
            defer = 3
        }
        playerList[1] = player
        player.manualLogout = true

        repeat(2) { process.process() }
        assertTrue(player.manualLogout)
        assertFalse(player.loggingOut)

        process.process()
        assertFalse(player.manualLogout)
        assertTrue(player.loggingOut)
        assertEquals(1, requests)
        verify(exactly = 1) { logoutProcessor.process(player) }
    }

    @Test
    fun `a kick during a deferred logout finishes the logout once`() {
        events.subscribeUnbound(SessionStateEvent.LogoutRequest::class.java) { defer = 3 }
        playerList[1] = player
        player.manualLogout = true
        process.process()

        player.forceDisconnect = true
        repeat(4) { process.process() }

        assertFalse(player.manualLogout)
        assertFalse(player.forceDisconnect)
        assertTrue(player.loggingOut)
        assertTrue(player.closeClient)
        verify(exactly = 1) { logoutProcessor.process(player) }
    }

    private companion object {
        /** Past both the combat and prevent-logout windows, so the logout is not blocked. */
        const val OUT_OF_COMBAT_CLOCK = 1000

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(243).close()
        }
    }
}
