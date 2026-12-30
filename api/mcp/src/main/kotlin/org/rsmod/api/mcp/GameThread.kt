package org.rsmod.api.mcp

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** Lets request threads read and change the game safely, between two game cycles. */
public class GameThread {
    private val waiting = ConcurrentLinkedQueue<FutureTask<*>>()

    /**
     * Runs [block] on the game thread and waits for its result. Work the game did not get to in
     * time is dropped, so a call reported as failed never takes effect later.
     */
    public fun <T> call(timeoutMs: Long = TIMEOUT_MS, block: () -> T): T {
        val task = FutureTask(block)
        waiting += task
        try {
            return task.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        } catch (_: TimeoutException) {
            error("The game did not answer within $timeoutMs ms.")
        } finally {
            task.cancel(false)
            waiting -= task
        }
    }

    internal fun runWaiting() {
        while (true) {
            val task = waiting.poll() ?: return
            task.run()
        }
    }

    private companion object {
        private const val TIMEOUT_MS = 5000L
    }
}
