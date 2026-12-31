package org.rsmod.api.net.rsprot.websocket.tls

import com.github.michaelbull.logging.InlineLogger
import io.netty.handler.ssl.SslContext
import io.netty.handler.ssl.SslContextBuilder
import java.io.File
import java.time.Duration
import java.time.Instant
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.rsmod.api.server.config.WebSocketTlsConfig

/**
 * Keeps an [SslContext] ready for the WebSocket bridge's TLS listener, either loaded from an
 * operator-supplied certificate ([WebSocketTlsConfig.certPath]/[WebSocketTlsConfig.keyPath]) or
 * obtained/renewed automatically from an ACME CA (see [AcmeCertificateProvisioner]) — whichever
 * the config asks for. [current] is read fresh for every new connection (see
 * `WebSocketBridgeService`'s channel initializer), so a background renewal naturally takes effect
 * for the next connection without needing to touch any already-established one.
 */
internal class WebSocketTlsManager(private val config: WebSocketTlsConfig) {
    private val logger = InlineLogger()
    private val provisioner = AcmeCertificateProvisioner(config)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val automatic = config.certPath == null

    private var watchJob: Job? = null
    private var source: CertificateFiles? = null
    private var fingerprint: String? = null
    private var lastRenewalAttempt: Instant? = null
    private var lastWarnedDaysLeft: Long? = null

    @Volatile private var current: SslContext? = null

    fun current(): SslContext? = current

    /**
     * Loads/obtains the initial certificate — must complete before the bridge binds its TLS
     * listener, so this is called synchronously (suspending) from `WebSocketBridgeService.startup`
     * rather than kicked off in the background.
     */
    suspend fun start() {
        val files = loadOrObtain()
        current = withContext(Dispatchers.IO) { buildContext(files) }
        source = files
        fingerprint = files.fingerprint()
        watchJob = scope.launch { watchLoop() }
    }

    fun stop() {
        watchJob?.cancel()
        scope.cancel()
    }

    private suspend fun loadOrObtain(): CertificateFiles {
        val manualCertPath = config.certPath
        val manualKeyPath = config.keyPath
        if (manualCertPath != null && manualKeyPath != null) {
            logger.info { "WebSocket bridge TLS using operator-supplied certificate: $manualCertPath" }
            return CertificateFiles(File(manualCertPath), File(manualKeyPath))
        }

        val existing = provisioner.currentCertificateFiles()
        if (existing != null) {
            logger.info { "WebSocket bridge TLS reusing existing certificate for '${config.domain}'." }
            return existing
        }
        return provisioner.provision()
    }

    private suspend fun watchLoop() {
        while (currentCoroutineContext().isActive) {
            delay(CHECK_INTERVAL_MS)
            try {
                reloadIfChanged()
                renewIfDue()
                warnIfExpiring()
            } catch (cancellation: CancellationException) {
                // `delay` reports shutdown this way. Letting the generic handler below swallow it
                // would leave the loop spinning on an already-cancelled job instead of stopping.
                throw cancellation
            } catch (t: Throwable) {
                logger.error(t) { "WebSocket bridge TLS check failed; keeping the current certificate." }
            }
        }
    }

    private suspend fun reloadIfChanged() {
        val files = source ?: return
        if (!files.exists()) {
            return
        }
        val latest = files.fingerprint()
        if (latest == fingerprint) {
            return
        }
        val rebuilt = withContext(Dispatchers.IO) { buildContext(files) }
        current = rebuilt
        fingerprint = latest
        lastWarnedDaysLeft = null
        logger.info {
            "WebSocket bridge TLS certificate changed on disk and was reloaded; new connections " +
                "use it from now on."
        }
    }

    private suspend fun renewIfDue() {
        if (!automatic || provisioner.currentCertificateFiles() != null) {
            return
        }
        val lastAttempt = lastRenewalAttempt
        val now = Instant.now()
        if (lastAttempt != null && Duration.between(lastAttempt, now) < RENEWAL_RETRY_INTERVAL) {
            return
        }
        lastRenewalAttempt = now
        logger.info { "WebSocket bridge TLS certificate is due for renewal, requesting a new one..." }
        val files = provisioner.provision()
        current = withContext(Dispatchers.IO) { buildContext(files) }
        source = files
        fingerprint = files.fingerprint()
        lastWarnedDaysLeft = null
        logger.info { "WebSocket bridge TLS certificate renewed." }
    }

    private fun warnIfExpiring() {
        val files = source ?: return
        val expiry = certificateExpiry(files.certChainFile) ?: return
        val daysLeft = Duration.between(Instant.now(), expiry).toDays()
        if (daysLeft > WARN_DAYS || daysLeft == lastWarnedDaysLeft) {
            return
        }
        lastWarnedDaysLeft = daysLeft
        val advice =
            if (automatic) {
                "renewal is failing; check that ${config.challengePort} is reachable from the " +
                    "internet for the HTTP-01 challenge"
            } else {
                "renew websocket.tls.cert-path and the bridge will pick it up without a restart"
            }
        if (daysLeft <= CRITICAL_DAYS) {
            logger.error { "WebSocket bridge TLS certificate expires in $daysLeft day(s): $advice." }
        } else {
            logger.warn { "WebSocket bridge TLS certificate expires in $daysLeft day(s): $advice." }
        }
    }

    private fun buildContext(files: CertificateFiles): SslContext =
        SslContextBuilder.forServer(files.certChainFile, files.keyFile).build()

    private companion object {
        private const val CHECK_INTERVAL_MS = 5 * 60 * 1000L
        private val RENEWAL_RETRY_INTERVAL: Duration = Duration.ofHours(6)
        private const val WARN_DAYS = 14L
        private const val CRITICAL_DAYS = 3L
    }
}
