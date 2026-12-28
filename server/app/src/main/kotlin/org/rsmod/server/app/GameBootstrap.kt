package org.rsmod.server.app

import com.github.michaelbull.logging.InlineLogger
import jakarta.inject.Inject
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.rsmod.api.db.jdbc.EmbeddedSameInstancePostgres
import org.rsmod.api.net.central.OpenRuneCentralWorldLink
import org.rsmod.api.net.central.embed.CentralEmbeddedLifecycle
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.server.services.Service
import org.rsmod.server.services.ServiceManager

class GameBootstrap @Inject constructor(
    services: Set<Service>,
    private val serverConfig: ServerConfig,
    private val centralEmbedded: CentralEmbeddedLifecycle,
    private val openRuneCentral: OpenRuneCentralWorldLink,
) {
    private val logger = InlineLogger()
    private val serviceManager = ServiceManager.create(services)

    private val teardownOwner = AtomicBoolean(false)
    private val teardownComplete = CountDownLatch(1)

    /** Published by the owner before it starts, so non-owners wait on its budget and not theirs. */
    @Volatile
    private var teardownWaitSecs: Long = ownerWaitSecs(NORMAL_TIMEOUT_SECS)

    suspend fun startupUntilReady(): Thread {
        EmbeddedSameInstancePostgres.ensureStarted(serverConfig)
        try {
            centralEmbedded.startIfConfigured()
            openRuneCentral.startInboundWatch()
            val startupResult = serviceManager.awaitStartup()
            if (startupResult is ServiceManager.StartResult.Error) {
                throw startupResult.throwable
            }
            val shutdownHook = Thread({ teardown(HOOK_TIMEOUT_SECS) }, "ShutdownHook")
            Runtime.getRuntime().addShutdownHook(shutdownHook)
            return shutdownHook
        } catch (t: Throwable) {
            runCatching { centralEmbedded.stopIfRunning() }
            EmbeddedSameInstancePostgres.stop()
            throw t
        }
    }

    /**
     * Blocks the calling thread until shutdown is requested, tears the server down, then returns
     * once nothing is left that could keep the JVM alive.
     *
     * Teardown is deliberately not started here: this thread only waits for the *request*, so that
     * whichever of this thread and the shutdown hook arrives first owns the whole sequence and the
     * other waits for it. Previously both ran their own tail, and the loser could stop Central and
     * PostgreSQL while the winner was still saving players through them.
     */
    fun awaitShutdown(shutdownHook: Thread) {
        serviceManager.awaitShutdownRequest()
        teardown(NORMAL_TIMEOUT_SECS)
        // A hook that already ran, or one running right now, cannot be removed.
        runCatching { Runtime.getRuntime().removeShutdownHook(shutdownHook) }
    }

    suspend fun startup() {
        val hook = startupUntilReady()
        awaitShutdown(hook)
    }

    /** Requests a graceful shutdown, unblocking whichever thread is in [awaitShutdown]. */
    internal fun requestShutdown() {
        serviceManager.shutdown()
    }

    /**
     * Stops every service, then Central, then the embedded database, exactly once.
     *
     * Callers that do not win ownership block until the owner is finished rather than proceeding
     * concurrently, so the ordering above holds no matter who triggers shutdown (a `::shutdown`
     * command, an IDE Stop, or a service failure).
     */
    private fun teardown(timeoutSecs: Int) {
        if (!teardownOwner.compareAndSet(false, true)) {
            awaitTeardownByOwner()
            return
        }
        teardownWaitSecs = ownerWaitSecs(timeoutSecs)
        val watchdog = startForceExitWatchdog(forceExitAfterMs(timeoutSecs))
        try {
            serviceManager.shutdown()
            // A shutdown report with errors still stops the database gracefully.
            runCatching {
                serviceManager.awaitShutdownOrThrow(
                    signalTimeoutSecs = timeoutSecs,
                    cleanupTimeoutSecs = timeoutSecs,
                    shutdownTimeoutSecs = timeoutSecs,
                )
            }
            runCatching { centralEmbedded.stopIfRunning() }
            runCatching { openRuneCentral.stopInboundWatch() }
            EmbeddedSameInstancePostgres.stop()
        } catch (_: Throwable) {
            EmbeddedSameInstancePostgres.forceStopNow()
        } finally {
            teardownComplete.countDown()
            watchdog.interrupt()
        }
    }

    private fun awaitTeardownByOwner() {
        val ownerFinished =
            runCatching { teardownComplete.await(teardownWaitSecs, TimeUnit.SECONDS) }
                .getOrDefault(false)
        if (!ownerFinished) {
            logger.warn { "Timed out waiting for shutdown to complete; forcing database stop." }
            EmbeddedSameInstancePostgres.forceStopNow()
        }
    }

    /**
     * The watchdog is the last line of defence for an IDE Stop: it force-kills the database and
     * halts the JVM if a service refuses to stop, so a hung shutdown cannot leave a stray
     * postmaster holding the data directory for the next boot.
     *
     * [deadlineMs] must exceed the teardown's own timeout budget, or it would halt a slow but
     * healthy shutdown part-way through saving players.
     */
    private fun startForceExitWatchdog(deadlineMs: Long): Thread =
        Thread(
                {
                    try {
                        Thread.sleep(deadlineMs)
                        logger.error { "Shutdown exceeded ${deadlineMs}ms; halting JVM." }
                        EmbeddedSameInstancePostgres.forceStopNow()
                        Runtime.getRuntime().halt(1)
                    } catch (_: InterruptedException) {
                        // Shutdown finished before the watchdog fired.
                    }
                },
                "shutdown-watchdog",
            )
            .apply {
                isDaemon = true
                start()
            }

    private fun ServiceManager.awaitShutdownOrThrow(
        signalTimeoutSecs: Int = 30,
        cleanupTimeoutSecs: Int = 30,
        shutdownTimeoutSecs: Int = 30,
    ) {
        val result =
            awaitShutdown(
                signalTimeoutSecs = signalTimeoutSecs,
                cleanupTimeoutSecs = cleanupTimeoutSecs,
                shutdownTimeoutSecs = shutdownTimeoutSecs,
            )
        if (result is ServiceManager.ShutdownResult.Report && result.errors.isNotEmpty()) {
            throw result.errors.first()
        }
    }

    private companion object {
        /** An IDE Stop runs on the OS's clock, so the hook trades save time for exiting in time. */
        private const val HOOK_TIMEOUT_SECS = 5
        private const val NORMAL_TIMEOUT_SECS = 30

        /** Slack beyond the budget below, covering Central and the database stopping. */
        private const val TEARDOWN_SLACK_SECS = 5L

        /** Teardown spends at most [timeoutSecs] on each of its three phases. */
        private fun budgetSecs(timeoutSecs: Int): Long = timeoutSecs * 3L

        private fun forceExitAfterMs(timeoutSecs: Int): Long =
            (budgetSecs(timeoutSecs) + TEARDOWN_SLACK_SECS) * 1000L

        /** Non-owners wait past the owner's own deadline so the owner always finishes first. */
        private fun ownerWaitSecs(timeoutSecs: Int): Long =
            budgetSecs(timeoutSecs) + TEARDOWN_SLACK_SECS * 2
    }
}
