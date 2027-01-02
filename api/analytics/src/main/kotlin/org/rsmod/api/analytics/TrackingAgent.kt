package org.rsmod.api.analytics

import com.github.michaelbull.logging.InlineLogger
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPOutputStream
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.game.entity.Player

@Singleton
public class TrackingAgent
@Inject
constructor(
    private val config: ServerConfig,
) {
    private val logger = InlineLogger()
    private val started = AtomicBoolean(false)
    private val spool = DurableEventSpool(Path.of(".data/analytics-spool"))
    private val outbound = ConcurrentLinkedQueue<PendingRecord>()
    private val sender =
        Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "analytics-tracking-sender").apply { isDaemon = true }
        }
    private val http =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build()
    private val lastSuccessAt = AtomicLong(0)
    private val consecutiveFailures = AtomicLong(0)

    public fun start() {
        if (!started.compareAndSet(false, true)) return
        spool.open()
        sender.scheduleWithFixedDelay({ flushSafe() }, 1, 1, TimeUnit.SECONDS)
        logger.info { "Analytics tracking agent started (world=${config.world})" }
    }

    public fun stop() {
        if (!started.compareAndSet(true, false)) return
        drainOutbound()
        flushSafe()
        sender.shutdown()
        try {
            sender.awaitTermination(10, TimeUnit.SECONDS)
        } catch (_: InterruptedException) {
            sender.shutdownNow()
            Thread.currentThread().interrupt()
        }
        drainOutbound()
    }

    public fun record(
        player: Player?,
        eventType: String,
        payloadJson: String,
        worldType: String = player?.worldType?.key ?: "main",
    ) {
        enqueue(
            eventType = eventType,
            payloadJson = payloadJson,
            worldType = worldType,
            accountId = player?.accountId,
            characterId = player?.characterId,
        )
    }

    public fun recordSystem(eventType: String, payloadJson: String) {
        record(null, eventType, payloadJson, "main")
    }

    public fun recordIds(
        accountId: Int?,
        characterId: Int?,
        eventType: String,
        payloadJson: String,
        worldType: String = "main",
    ) {
        enqueue(
            eventType = eventType,
            payloadJson = payloadJson,
            worldType = worldType,
            accountId = accountId,
            characterId = characterId,
        )
    }

    public fun pendingCount(): Long = spool.pendingCount() + outbound.size

    public fun spoolBytes(): Long = spool.diskBytes()

    public fun ingestDelayMs(): Long {
        val last = lastSuccessAt.get()
        return if (last == 0L) 0L else (System.currentTimeMillis() - last).coerceAtLeast(0)
    }

    private fun enqueue(
        eventType: String,
        payloadJson: String,
        worldType: String,
        accountId: Int?,
        characterId: Int?,
    ) {
        if (!started.get()) return
        outbound.add(
            PendingRecord(
                eventId = UuidV7.next().toString(),
                eventType = eventType,
                occurredAt = System.currentTimeMillis(),
                worldType = worldType,
                accountId = accountId,
                characterId = characterId,
                payloadJson = payloadJson,
            ),
        )
    }

    private fun drainOutbound() {
        while (true) {
            val pending = outbound.poll() ?: return
            try {
                spool.append { sequence ->
                    AnalyticsEvent(
                        eventId = pending.eventId,
                        sequence = sequence,
                        eventType = pending.eventType,
                        occurredAt = pending.occurredAt,
                        worldType = pending.worldType,
                        accountId = pending.accountId,
                        characterId = pending.characterId,
                        payloadJson = pending.payloadJson,
                    )
                }
            } catch (e: Exception) {
                logger.warn(e) { "Failed to spool analytics event ${pending.eventType}" }
            }
        }
    }

    private fun flushSafe() {
        try {
            flush()
        } catch (e: Exception) {
            consecutiveFailures.incrementAndGet()
            logger.warn(e) { "Analytics flush failed; events remain on the local spool" }
        }
    }

    private fun flush() {
        drainOutbound()
        val central = config.central ?: return
        val host = central.host.ifBlank { if (central.sameInstance) "127.0.0.1" else return }
        val pending = spool.pending(BATCH_SIZE)
        if (pending.isEmpty()) return
        val body = buildBatchJson(config.world, pending)
        val gzip = gzip(body)
        val uri = URI.create("http://$host:${central.httpPort}/internal/analytics/ingest")
        val worldKey =
            System.getenv("OPENRUNE_WORLD_KEY")?.trim()?.takeIf { it.isNotEmpty() }
                ?: central.worldKey
        val request =
            HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(8))
                .header("Content-Type", "application/json")
                .header("Content-Encoding", "gzip")
                .header("X-World-Id", config.world.toString())
                .header("X-World-Key", worldKey)
                .POST(HttpRequest.BodyPublishers.ofByteArray(gzip))
                .build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299) {
            consecutiveFailures.incrementAndGet()
            val detail =
                if (response.statusCode() == 404) {
                    "Central has no /internal/analytics/ingest; rebuild and restart with a Central build that includes analytics ingest"
                } else {
                    response.body().take(200)
                }
            logger.warn { "Analytics ingest HTTP ${response.statusCode()} $uri: $detail" }
            sleepBackoff()
            return
        }
        val acked = extractAck(response.body()) ?: return
        spool.acknowledge(acked)
        lastSuccessAt.set(System.currentTimeMillis())
        consecutiveFailures.set(0)
        val disk = spool.diskBytes()
        if (disk > DISK_WARN_BYTES) {
            logger.warn { "Analytics spool is ${disk} bytes with ${spool.pendingCount()} pending events" }
        }
    }

    private fun sleepBackoff() {
        val failures = consecutiveFailures.get().coerceAtMost(6)
        val sleepMs = (500L * (1L shl failures.toInt())).coerceAtMost(30_000L)
        try {
            Thread.sleep(sleepMs)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun buildBatchJson(worldId: Int, events: List<AnalyticsEvent>): String =
        buildString {
            append("{\"worldId\":").append(worldId).append(",\"events\":[")
            events.forEachIndexed { index, event ->
                if (index > 0) append(',')
                append(event.toJsonLine())
            }
            append("]}")
        }

    private fun gzip(text: String): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(text.toByteArray(Charsets.UTF_8)) }
        return out.toByteArray()
    }

    private fun extractAck(body: String): Long? {
        val token = "\"ackedSequence\":"
        val start = body.indexOf(token)
        if (start < 0) return null
        val from = start + token.length
        var end = from
        while (end < body.length && (body[end].isDigit() || body[end] == '-')) end++
        return body.substring(from, end).toLongOrNull()
    }

    private data class PendingRecord(
        val eventId: String,
        val eventType: String,
        val occurredAt: Long,
        val worldType: String,
        val accountId: Int?,
        val characterId: Int?,
        val payloadJson: String,
    )

    private companion object {
        const val BATCH_SIZE = 500
        const val DISK_WARN_BYTES = 512L * 1024L * 1024L
    }
}
