package dev.openrune.net

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.filesystem.Cache
import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap
import java.io.Closeable
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import kotlin.math.min

/**
 * Pre-encodes every JS5 group response so connecting clients can be served without touching the
 * cache files again.
 *
 * All responses share one contiguous buffer and an int->(offset, length) index, rather than a heap
 * [ByteBuf] per group. The payload bytes are the same either way, but keeping ~118k of them off the
 * Java heap stops the collector from having to trace and copy a quarter gigabyte that never
 * changes, and it removes three objects of per-group bookkeeping.
 *
 * That buffer is a **memory mapping of [BLOB_FILE_NAME]**, not an anonymous direct allocation. The
 * encoded form is a pure function of the cache, so it is written once next to it and mapped on
 * later boots: the ~216MB stops being private committed memory and becomes file-backed pages the OS
 * can evict, and a boot that reuses the blob skips re-reading and re-encoding every group. A
 * `MappedByteBuffer` is direct and has no backing array, exactly like the anonymous buffer it
 * replaces, so nothing downstream in netty sees a difference.
 *
 * Staleness is caught by a digest of the cache's own version table - the master index holding every
 * archive's CRC, so it changes whenever any archive does - together with [FORMAT_VERSION], which
 * must be bumped if [encodeInto] or the header layout ever changes. A mismatch, a short file or a
 * missing magic just regenerates; the magic is written last, so a crash mid-write cannot leave a
 * blob that looks valid.
 */
object CacheJs5GroupProvider {
    lateinit var huffmanData: ByteArray

    private val index = Int2LongOpenHashMap(EXPECTED_GROUP_CAPACITY).apply { defaultReturnValue(-1L) }

    private var storage: ByteBuf? = null

    fun provide(archive: Int, group: Int): ByteBuf? {
        val packed = index.get(bitpack(archive, group))
        if (packed == -1L) {
            return null
        }
        val store = storage ?: return null
        val offset = (packed ushr OFFSET_SHIFT).toInt()
        val length = (packed and LENGTH_MASK).toInt()
        return store.slice(offset, length)
    }

    fun load(path: Path) {
        val cache = Cache.load(path)
        try {
            huffmanData = cache.data(10, 1)!!
            val fingerprint = fingerprintOf(cache.versionTable)
            val blobFile = path.resolveSibling(BLOB_FILE_NAME)

            mapExisting(blobFile, fingerprint)?.let {
                storage = it
                logMapped(it)
                return
            }

            val lock = acquireGenerateLock(blobFile)
            try {
                if (lock != null) {
                    mapExisting(blobFile, fingerprint)?.let {
                        storage = it
                        logMapped(it)
                        return
                    }
                }
                encodeAndStore(cache, blobFile, fingerprint)
            } finally {
                lock?.close()
            }
        } finally {
            cache.close()
        }
    }

    private fun logMapped(mapped: ByteBuf) {
        logger.info {
            "Mapped ${index.size} JS5 responses from $BLOB_FILE_NAME " +
                "(${mapped.capacity() / 1024 / 1024}MB file-backed)"
        }
    }

    /**
     * Serialises generation across processes sharing the data directory. Without it two boots that
     * both find no valid blob each call [generate], and the loser's `TRUNCATE_EXISTING` shortens the
     * file the winner is still writing through its mapping, faulting it with an `InternalError`.
     *
     * The lock is held on a sibling file rather than the blob itself, because the blob is mapped
     * for the lifetime of the process. For the same reason the writer cannot encode into a temporary
     * file and atomically move it into place: Windows refuses to move a file while a mapping of it
     * is live, and Java cannot release a mapping on demand.
     *
     * Returns null when the directory cannot be locked at all, which leaves the previous
     * uncoordinated behaviour rather than stopping the boot.
     */
    private fun acquireGenerateLock(blobFile: Path): Closeable? =
        try {
            blobFile.parent?.let(Files::createDirectories)
            val channel =
                FileChannel.open(
                    blobFile.resolveSibling("$BLOB_FILE_NAME.lock"),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE,
                )
            val lock = channel.lock()
            Closeable {
                lock.release()
                channel.close()
            }
        } catch (e: IOException) {
            logger.warn(e) { "Could not lock $BLOB_FILE_NAME generation; encoding uncoordinated." }
            null
        } catch (e: OverlappingFileLockException) {
            logger.warn(e) { "$BLOB_FILE_NAME is already being generated by this process." }
            null
        }

    private fun encodeAndStore(cache: Cache, blobFile: Path, fingerprint: ByteArray) {
        val pending = collectGroups(cache)
        var total = 0L
        for (entry in pending) {
            entry.offset = total.toInt()
            entry.length = encodedLength(entry.payloadLength())
            total += entry.length
        }
        require(total <= Int.MAX_VALUE) { "JS5 payload too large to store contiguously: $total" }

        populateIndex(pending)
        val megabytes = total / 1024 / 1024
        storage =
            try {
                generate(blobFile, fingerprint, pending, total.toInt()).also {
                    logger.info {
                        "Encoded ${index.size} JS5 responses into $BLOB_FILE_NAME " +
                            "(${megabytes}MB file-backed)"
                    }
                }
            } catch (e: IOException) {
                // A full disk or a read-only data directory must not stop the world booting;
                // the anonymous buffer costs ~216MB of committed memory but behaves identically.
                logger.warn(e) {
                    "Could not write $BLOB_FILE_NAME; holding JS5 responses in memory instead."
                }
                fallbackToMemory(pending, total.toInt(), megabytes)
            } catch (e: InternalError) {
                // A write through a mapping of a file truncated underneath us faults as an
                // InternalError, not an IOException, so it needs catching separately to degrade.
                logger.warn(e) {
                    "Faulted writing $BLOB_FILE_NAME; holding JS5 responses in memory instead."
                }
                fallbackToMemory(pending, total.toInt(), megabytes)
            }
    }

    private fun fallbackToMemory(
        pending: List<PendingGroup>,
        total: Int,
        megabytes: Long,
    ): ByteBuf =
        encodeInMemory(pending, total).also {
            logger.info { "Encoded ${index.size} JS5 responses (${megabytes}MB off-heap)" }
        }

    private fun collectGroups(cache: Cache): List<PendingGroup> {
        val pending = ArrayList<PendingGroup>(EXPECTED_GROUP_CAPACITY)
        pending += PendingGroup(255, 255, cache.versionTable, stripVersion = false)
        for (archiveIndex in cache.indices()) {
            for (group in cache.archives(archiveIndex)) {
                val data = cache.sector(archiveIndex, group) ?: continue
                pending += PendingGroup(archiveIndex, group, data, stripVersion = true)
            }
        }
        for (archiveIndex in cache.indices()) {
            if (archiveIndex == 255) continue
            val data = cache.sector(255, archiveIndex) ?: continue
            pending += PendingGroup(255, archiveIndex, data, stripVersion = false)
        }
        return pending
    }

    private fun mapExisting(file: Path, fingerprint: ByteArray): ByteBuf? {
        if (!Files.isRegularFile(file)) {
            return null
        }
        try {
            FileChannel.open(file, StandardOpenOption.READ).use { channel ->
                val size = channel.size()
                if (size < HEADER_BYTES) {
                    return null
                }
                val header = ByteBuffer.allocate(HEADER_BYTES)
                if (channel.read(header, 0) < HEADER_BYTES) {
                    return null
                }
                header.flip()
                if (header.getInt(0) != MAGIC || header.getInt(4) != FORMAT_VERSION) {
                    return null
                }
                val groupCount = header.getInt(8)
                val payloadOffset = header.getInt(12)
                val payloadLength = header.getInt(16)
                val stored = ByteArray(FINGERPRINT_BYTES)
                header.position(FINGERPRINT_OFFSET)
                header.get(stored)
                if (!stored.contentEquals(fingerprint)) {
                    return null
                }
                if (groupCount < 0 ||
                    payloadOffset != HEADER_BYTES + groupCount * INDEX_ENTRY_BYTES ||
                    size != payloadOffset.toLong() + payloadLength
                ) {
                    return null
                }

                val whole = channel.map(FileChannel.MapMode.READ_ONLY, 0, size)
                readIndex(whole, groupCount)
                return readOnlyPayload(whole, payloadOffset, payloadLength)
            }
        } catch (e: IOException) {
            logger.warn(e) { "Could not map $BLOB_FILE_NAME; re-encoding JS5 responses." }
            return null
        }
    }

    private fun generate(
        file: Path,
        fingerprint: ByteArray,
        pending: List<PendingGroup>,
        total: Int,
    ): ByteBuf {
        val payloadOffset = HEADER_BYTES + pending.size * INDEX_ENTRY_BYTES
        val fileSize = payloadOffset.toLong() + total

        file.parent?.let(Files::createDirectories)
        val whole =
            FileChannel.open(
                    file,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.READ,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                )
                .use { channel -> channel.map(FileChannel.MapMode.READ_WRITE, 0, fileSize) }

        val store = Unpooled.wrappedBuffer(whole.slice(payloadOffset, total))
        // Absolute writes into disjoint regions, so groups can be encoded in parallel without
        // sharing the buffer's writer index.
        pending.parallelStream().forEach { entry -> encodeInto(store, entry) }

        pending.forEachIndexed { slot, entry ->
            val base = HEADER_BYTES + slot * INDEX_ENTRY_BYTES
            whole.putInt(base, bitpack(entry.archive, entry.group))
            whole.putInt(base + 4, entry.offset)
            whole.putInt(base + 8, entry.length)
        }

        whole.putInt(4, FORMAT_VERSION)
        whole.putInt(8, pending.size)
        whole.putInt(12, payloadOffset)
        whole.putInt(16, total)
        for (i in fingerprint.indices) {
            whole.put(FINGERPRINT_OFFSET + i, fingerprint[i])
        }
        whole.force()
        whole.putInt(0, MAGIC)
        whole.force()

        return readOnlyPayload(whole, payloadOffset, total)
    }

    private fun encodeInMemory(pending: List<PendingGroup>, total: Int): ByteBuf {
        val store = Unpooled.directBuffer(total, total)
        pending.parallelStream().forEach { entry -> encodeInto(store, entry) }
        store.writerIndex(total)
        return Unpooled.unreleasableBuffer(store)
    }

    private fun populateIndex(pending: List<PendingGroup>) {
        index.clear()
        for (entry in pending) {
            index.put(
                bitpack(entry.archive, entry.group),
                (entry.offset.toLong() shl OFFSET_SHIFT) or entry.length.toLong(),
            )
        }
    }

    private fun readIndex(whole: ByteBuffer, groupCount: Int) {
        index.clear()
        for (slot in 0 until groupCount) {
            val base = HEADER_BYTES + slot * INDEX_ENTRY_BYTES
            val key = whole.getInt(base)
            val offset = whole.getInt(base + 4)
            val length = whole.getInt(base + 8)
            index.put(key, (offset.toLong() shl OFFSET_SHIFT) or length.toLong())
        }
    }

    private fun readOnlyPayload(whole: ByteBuffer, offset: Int, length: Int): ByteBuf =
        Unpooled.unreleasableBuffer(
            Unpooled.wrappedBuffer(whole.slice(offset, length).asReadOnlyBuffer())
        )

    private fun fingerprintOf(versionTable: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(versionTable)

    private class PendingGroup(
        val archive: Int,
        val group: Int,
        val data: ByteArray,
        val stripVersion: Boolean,
    ) {
        var offset: Int = 0
        var length: Int = 0

        fun payloadLength(): Int {
            var length = data.size
            if (stripVersion && length >= 2) {
                length -= 2
            }
            require(length >= 1) { "JS5 sector too short for $archive:$group (size=${data.size})" }
            return length
        }
    }

    private fun encodedLength(payloadLength: Int): Int {
        val remaining = payloadLength - 1
        val trailingBlocks =
            if (remaining > BYTES_BEFORE_BLOCK) {
                (remaining - BYTES_BEFORE_BLOCK + BYTES_AFTER_BLOCK - 1) / BYTES_AFTER_BLOCK
            } else {
                0
            }
        return BLOCK_HEADER_SIZE + remaining + trailingBlocks
    }

    private fun encodeInto(store: ByteBuf, entry: PendingGroup) {
        val data = entry.data
        var writeIndex = entry.offset
        var pos = 0
        val compression = data[pos++].toInt() and 0xFF
        var remaining = entry.payloadLength() - 1

        store.setByte(writeIndex++, entry.archive)
        store.setMedium(writeIndex, entry.group)
        writeIndex += GROUP_SIZE
        store.setByte(writeIndex++, compression)

        var chunk = min(remaining, BYTES_BEFORE_BLOCK)
        store.setBytes(writeIndex, data, pos, chunk)
        writeIndex += chunk
        pos += chunk
        remaining -= chunk

        while (remaining > 0) {
            store.setByte(writeIndex++, 0xFF)
            chunk = min(remaining, BYTES_AFTER_BLOCK)
            store.setBytes(writeIndex, data, pos, chunk)
            writeIndex += chunk
            pos += chunk
            remaining -= chunk
        }

        check(writeIndex - entry.offset == entry.length) {
            "JS5 encode length mismatch for ${entry.archive}:${entry.group}"
        }
    }

    public const val BLOB_FILE_NAME: String = "js5-blob.bin"

    /** Bump whenever [encodeInto] or the header/index layout changes. */
    private const val FORMAT_VERSION = 1
    private const val MAGIC = 0x4A533542 // "JS5B"
    private const val FINGERPRINT_OFFSET = 20
    private const val FINGERPRINT_BYTES = 32
    private const val HEADER_BYTES = 64
    private const val INDEX_ENTRY_BYTES = 12

    private const val EXPECTED_GROUP_CAPACITY = 131_072
    private const val OFFSET_SHIFT = 32
    private const val LENGTH_MASK = 0xFFFFFFFFL
    private const val BLOCK_SIZE = 512
    private const val GROUP_SIZE = 3
    private const val BLOCK_HEADER_SIZE = 1 + GROUP_SIZE + 1
    private const val BLOCK_DELIMITER_SIZE = 1
    private const val BYTES_BEFORE_BLOCK = BLOCK_SIZE - BLOCK_HEADER_SIZE
    private const val BYTES_AFTER_BLOCK = BLOCK_SIZE - BLOCK_DELIMITER_SIZE

    private val logger = InlineLogger()

    internal fun bitpack(archive: Int, group: Int): Int {
        require(archive and 0xFF.inv() == 0) { "invalid archive $archive:$group" }
        require(group and 0xFFFFFF.inv() == 0) { "invalid group $archive:$group" }

        return ((archive and 0xFF) shl 24) or (group and 0xFFFFFF)
    }
}
