package org.rsmod.tools.mcp

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.rsmod.tools.mcp.dumps.DumpStore
import org.rsmod.tools.mcp.recordings.RecordingStore

class EvidenceRuntime(
    private val http: HttpClient = defaultHttpClient(),
) {
    val dumps = DumpStore(http)
    val recordings = RecordingStore(http)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dumpsReady = CompletableDeferred<Unit>()

    @Volatile var bootMessage: String = "Evidence sources have not started."
        private set

    @Volatile private var started = false

    fun startInBackground(downloadAll: Boolean = false) {
        started = true
        if (RepoPaths.offline()) {
            bootMessage = "OSRS_MCP_OFFLINE is set; skipped dump and recording sync."
            dumpsReady.complete(Unit)
            return
        }
        val revision = runCatching { RepoPaths.revision() }.getOrElse { "?" }
        bootMessage = "Checking revision $revision and syncing evidence sources..."
        scope.launch {
            bootMessage =
                runCatching { sync(downloadAll) }
                    .fold(
                        onSuccess = { it },
                        onFailure = { "Evidence sync failed: ${it.message}" },
                    )
            dumpsReady.complete(Unit)
            System.err.println("[osrs-mcp] $bootMessage")
        }
    }

    suspend fun awaitDumps() {
        if (dumps.pinReady()) {
            return
        }
        if (!started) {
            started = true
            runCatching { dumps.sync() }
            dumpsReady.complete(Unit)
            return
        }
        withTimeoutOrNull(120_000) { dumpsReady.await() }
    }

    suspend fun sync(downloadAll: Boolean = false): String {
        dumps.sync()
        recordings.sync(downloadAll = downloadAll)
        return status()
    }

    fun status(): String = buildString {
        append("rev ${runCatching { RepoPaths.revision() }.getOrElse { "?" }}")
        if (!dumps.pinReady() && !RepoPaths.offline()) {
            append(" dump-downloading")
        }
        appendLine()
        appendLine(dumps.status())
        append(recordings.status())
    }

    companion object {
        fun defaultHttpClient(): HttpClient =
            HttpClient(CIO) {
                install(HttpTimeout) {
                    requestTimeoutMillis = 120_000
                    connectTimeoutMillis = 15_000
                    socketTimeoutMillis = 120_000
                }
                defaultRequest { header("User-Agent", "OpenRune-osrs-mcp/0.2.0") }
            }
    }
}
