package org.rsmod.api.player.protect

import dev.openrune.ServerCacheManager
import net.rsprot.protocol.game.outgoing.varp.VarpSmall
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.vars.runLocked
import org.rsmod.api.player.vars.varMoveSpeed
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.movement.MoveSpeed

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ToggleRunTest {
    private val client = RecordingClient()
    private val player =
        Player().apply {
            client = this@ToggleRunTest.client
            processedMapClock = 1
            runEnergy = 10_000
        }
    private val access =
        ProtectedAccess(player, GameCoroutine("run-test"), ProtectedAccessContextFactory.empty())

    @Test
    fun `toggles run on and off`() {
        access.toggleRun()
        assertEquals(MoveSpeed.Run, player.varMoveSpeed)

        access.toggleRun()
        assertEquals(MoveSpeed.Walk, player.varMoveSpeed)
        assertEquals(listOf(1, 0), client.sentVarps)
    }

    @Test
    fun `a locked toggle only tells the client that run is still off`() {
        player.runLocked = true

        access.toggleRun()

        assertEquals(MoveSpeed.Walk, player.varMoveSpeed)
        assertEquals(listOf(0), client.sentVarps)
    }

    private class RecordingClient : Client<Any, Any> {
        val sentVarps = mutableListOf<Int>()

        override fun write(message: Any) {
            if (message is VarpSmall) sentVarps += message.value
        }

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(243).close()
        }
    }
}
