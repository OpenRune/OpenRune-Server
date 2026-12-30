package org.rsmod.api.game.process.player

import dev.openrune.ServerCacheManager
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.registry.account.AccountRegistry
import org.rsmod.api.utils.logging.GameExceptionHandler
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.util.ShuffledPlayerList

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class PlayerForcedDisconnectTest {
    private val events = EventBus()
    private val playerList = PlayerList()
    private val exceptionHandler = mockk<GameExceptionHandler>(relaxed = true)
    private val logoutProcessor = mockk<PlayerLogoutProcessor>(relaxed = true)
    private val engineQueues = mockk<PlayerEngineQueueProcessor>(relaxed = true)
    private val accountRegistry = mockk<AccountRegistry>(relaxed = true)
    private val process =
        PlayerLogoutProcess(
            eventBus = events,
            playerList = ShuffledPlayerList(playerList),
            accountRegistry = accountRegistry,
            exceptionHandler = exceptionHandler,
            logoutProcessor = logoutProcessor,
            engineQueues = engineQueues,
        )
    private val player = Player().apply { currentMapClock = OUT_OF_COMBAT_CLOCK }

    @Test
    fun `a kick while a logout waits on a queue does not stall the logout`() {
        playerList[1] = player
        player.queue(BLOCKING_QUEUE, 5)
        player.manualLogout = true

        process.process()
        assertTrue(player.pendingLogout)
        assertFalse(player.loggingOut)

        player.forceDisconnect = true
        process.process()

        verify(exactly = 0) { exceptionHandler.handle(any(), any()) }
        assertFalse(player.forceDisconnect)
        assertTrue(player.pendingLogout)

        player.queueList.iterator()?.apply {
            next()
            remove()
            cleanUp()
        }
        process.process()

        assertFalse(player.pendingLogout)
        assertTrue(player.loggingOut)
        assertTrue(player.closeClient)
        verify(exactly = 1) { logoutProcessor.process(player) }
    }

    private companion object {
        const val BLOCKING_QUEUE = "queue.herblore_clean"

        /** Past both the combat and prevent-logout windows, so the logout is not blocked. */
        const val OUT_OF_COMBAT_CLOCK = 1000

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}
