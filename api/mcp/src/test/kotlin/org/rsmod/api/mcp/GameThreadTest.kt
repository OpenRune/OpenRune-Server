package org.rsmod.api.mcp

import java.util.concurrent.CompletableFuture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class GameThreadTest {
    private val gameThread = GameThread()

    @Test
    fun `runs work on the thread that drains it and hands back the result`() {
        val answer = CompletableFuture.supplyAsync { gameThread.call { Thread.currentThread() } }
        while (!answer.isDone) {
            gameThread.runWaiting()
        }
        assertEquals(Thread.currentThread(), answer.get())
    }

    @Test
    fun `drops work the game did not get to in time`() {
        var ran = false
        assertThrows(IllegalStateException::class.java) {
            gameThread.call(timeoutMs = 1) { ran = true }
        }
        gameThread.runWaiting()
        assertFalse(ran)
    }
}
