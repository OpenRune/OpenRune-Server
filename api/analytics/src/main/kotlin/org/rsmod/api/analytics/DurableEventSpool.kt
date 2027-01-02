package org.rsmod.api.analytics

import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.io.path.exists

/**
 * Append-only durable spool. Sequence numbers and the last contiguous Central ack survive restarts.
 * Important events are never dropped to make room; callers observe [pendingCount] and disk usage.
 */
public class DurableEventSpool(private val directory: Path) {
    private val lock = ReentrantLock()
    private val eventsFile = directory.resolve("events.jsonl")
    private val metaFile = directory.resolve("meta.txt")

    var nextSequence: Long = 1
        private set

    var ackedSequence: Long = 0
        private set

    fun open() {
        lock.withLock {
            Files.createDirectories(directory)
            if (!metaFile.exists()) {
                persistMeta()
            } else {
                val lines = Files.readAllLines(metaFile, StandardCharsets.UTF_8)
                nextSequence = lines.getOrNull(0)?.toLongOrNull() ?: 1L
                ackedSequence = lines.getOrNull(1)?.toLongOrNull() ?: 0L
            }
            if (!eventsFile.exists()) {
                Files.writeString(eventsFile, "", StandardCharsets.UTF_8)
            }
            val maxSeq = readAllUnlocked().maxOfOrNull { it.sequence } ?: 0L
            if (maxSeq >= nextSequence) {
                nextSequence = maxSeq + 1
                persistMeta()
            }
        }
    }

    fun append(build: (sequence: Long) -> AnalyticsEvent): AnalyticsEvent =
        lock.withLock {
            val event = build(nextSequence)
            Files.writeString(
                eventsFile,
                event.toJsonLine() + "\n",
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND,
            )
            nextSequence += 1
            persistMeta()
            event
        }

    fun pending(limit: Int): List<AnalyticsEvent> =
        lock.withLock {
            if (limit <= 0 || !eventsFile.exists()) return emptyList()
            val pending = ArrayList<AnalyticsEvent>(limit.coerceAtMost(64))
            Files.newBufferedReader(eventsFile, StandardCharsets.UTF_8).use { reader ->
                while (pending.size < limit) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank()) continue
                    val event = AnalyticsEvent.fromJsonLine(line) ?: continue
                    if (event.sequence > ackedSequence) {
                        pending += event
                    }
                }
            }
            pending
        }

    fun acknowledge(sequence: Long) {
        lock.withLock {
            if (sequence <= ackedSequence) return
            ackedSequence = sequence
            persistMeta()
            compactUnlocked()
        }
    }

    fun pendingCount(): Long = lock.withLock { (nextSequence - 1 - ackedSequence).coerceAtLeast(0) }

    fun diskBytes(): Long =
        lock.withLock {
            var total = 0L
            if (eventsFile.exists()) total += Files.size(eventsFile)
            if (metaFile.exists()) total += Files.size(metaFile)
            total
        }

    private fun compactUnlocked() {
        val remaining = readAllUnlocked().filter { it.sequence > ackedSequence }
        val body =
            remaining.joinToString(separator = "\n", postfix = if (remaining.isEmpty()) "" else "\n") {
                it.toJsonLine()
            }
        writeAtomic(eventsFile, body)
    }

    private fun readAllUnlocked(): List<AnalyticsEvent> {
        if (!eventsFile.exists()) return emptyList()
        return Files.readAllLines(eventsFile, StandardCharsets.UTF_8).mapNotNull { line ->
            if (line.isBlank()) null else AnalyticsEvent.fromJsonLine(line)
        }
    }

    private fun persistMeta() {
        writeAtomic(metaFile, "$nextSequence\n$ackedSequence\n")
    }

    private fun writeAtomic(target: Path, body: String) {
        val temp = target.resolveSibling("${target.fileName}.tmp")
        Files.writeString(temp, body, StandardCharsets.UTF_8)
        try {
            Files.move(
                temp,
                target,
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
