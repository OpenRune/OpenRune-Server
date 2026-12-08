package org.rsmod.api.game.process.player

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.player.events.PlayerQueueEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class PlayerWeakQueueTimingTest {
    @ParameterizedTest
    @CsvSource("0, 1", "1, 1", "2, 1", "0, 3", "1, 3", "2, 3")
    fun `ordinary queues do not change weak continuation clocks`(ordinaryQueues: Int, delay: Int) {
        val player = Player()
        val events = EventBus()
        val factory = mockk<ProtectedAccessContextFactory>()
        every { factory.create() } returns ProtectedAccessContextFactory.empty()
        val processor = PlayerQueueProcessor(events, ProtectedAccessLauncher(factory))
        val firedAt = mutableListOf<Int>()
        events.subscribeSuspend<ProtectedAccess, PlayerQueueEvents.Protected<*>>(
            PlayerQueueEvents.Protected::class.java,
            "queue.herblore_clean".asRSCM(RSCMType.QUEUE).toLong(),
        ) {
            firedAt += player.currentMapClock
            if (firedAt.size < 3) {
                player.weakQueue("queue.herblore_clean", delay)
            }
        }
        repeat(ordinaryQueues) { player.longQueueDiscard("queue.preserve_activation", 20) }
        player.weakQueue("queue.preserve_activation", 20)
        player.weakQueue("queue.herblore_clean", 1)

        val gap = delay - 1
        for (tick in 0..gap * 2) {
            player.currentMapClock = tick
            processor.process(player)
            val expected = (0..2).map { it * gap }.filter { it <= tick }
            assertEquals(expected, firedAt)
            assertEquals(ordinaryQueues, player.queueList.size)
            val ordinary = player.queueList.iterator()
            while (ordinary?.hasNext() == true) {
                assertEquals(19 - tick, ordinary.next().remainingCycles)
            }
            ordinary?.cleanUp()
            val weak = checkNotNull(player.weakQueueList.iterator())
            assertEquals(19 - tick, weak.next().remainingCycles)
            weak.cleanUp()
        }
        assertTrue(player.weakQueueList.count("queue.herblore_clean") == 0)
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}
