package org.rsmod.tools.mcp.recordings

import java.io.DataInputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

internal data class RecordingHeader(val revision: Int, val worldType: String)

internal data class RecordingRef(val id: String, val revision: Int, val worldType: String) {
    /** Special worlds and other revisions can behave differently. */
    fun proves(revision: Int): Boolean = this.revision == revision && worldType == NORMAL_WORLD
}

internal data class TextHit(val kind: String, val text: String, val recordings: List<RecordingRef>)

/**
 * [hits] is incomplete once more texts matched than are worth listing. [unreadable] files, like a
 * saved error page, are not part of [searched].
 */
internal data class TextSearch(
    val searched: Int,
    val unreadable: Int,
    val hits: List<TextHit>,
    val capped: Boolean,
)

internal const val NORMAL_WORLD = "normal"

/** The downloaded recordings. Reads the parts of `recording.bin` that need no packet decoder. */
internal class LocalRecordings(private val dir: Path) {
    fun bin(id: String): Path? = dir.resolve(id).resolve(BIN).takeIf { Files.isRegularFile(it) }

    fun ids(): List<String> =
        if (!Files.isDirectory(dir)) {
            emptyList()
        } else {
            Files.list(dir).use { files ->
                files.map { it.fileName.toString() }.filter { bin(it) != null }.toList()
            }
        }

    fun binCount(): Int = ids().size

    fun hasLocalRecordings(): Boolean = binCount() > 0

    fun hasFullArchive(): Boolean = binCount() >= FULL_ARCHIVE_BINS

    fun headers(): List<Pair<String, RecordingHeader>> =
        ids().mapNotNull { id ->
            val path = bin(id) ?: return@mapNotNull null
            runCatching { id to header(path) }.getOrNull()
        }

    fun header(bin: Path): RecordingHeader =
        DataInputStream(Files.newInputStream(bin).buffered()).use { input ->
            input.readInt() // header version
            val revision = input.readInt()
            input.skipNBytes(SUB_REVISION_TO_WORLD)
            RecordingHeader(revision, worldType(input.readInt()))
        }

    /**
     * Finds [query] in the strings of every recording, ignoring case, and lists those that prove
     * something about [revision] first. They are plain text in the file, but nothing around them
     * tells the tick without decoding.
     */
    suspend fun search(query: String, revision: Int): TextSearch {
        val needle = Needle(query)
        val found = ConcurrentHashMap<Pair<String, String>, MutableSet<RecordingRef>>()
        val searched = AtomicInteger()
        val unreadable = AtomicInteger()
        val ids =
            if (Files.isDirectory(dir)) {
                Files.list(dir).use { files -> files.map { it.fileName.toString() }.toList() }
            } else {
                emptyList()
            }
        coroutineScope {
            val parts = ids.chunked((ids.size / SEARCH_THREADS + 1).coerceAtLeast(1))
            parts
                .map { part ->
                    async(Dispatchers.IO) {
                        for (id in part) {
                            val bin = bin(id) ?: continue
                            val (recording, texts) =
                                try {
                                    val header = header(bin)
                                    RecordingRef(id, header.revision, header.worldType) to
                                        needle.textsIn(Files.readAllBytes(bin))
                                } catch (_: IOException) {
                                    unreadable.incrementAndGet()
                                    continue
                                }
                            searched.incrementAndGet()
                            for (text in texts) {
                                if (found.size < MAX_TEXTS || found.containsKey(text)) {
                                    val recordings =
                                        found.getOrPut(text) { ConcurrentHashMap.newKeySet() }
                                    recordings += recording
                                }
                            }
                        }
                    }
                }
                .awaitAll()
        }
        // The interface repeats the text of a dialogue line without its speaker.
        val spoken =
            found.keys.filter { it.first == "dialogue" }.mapTo(HashSet()) {
                it.second.substringAfter(": ")
            }
        val hits =
            found
                .filterKeys { (kind, text) -> kind != "text" || text !in spoken }
                .map { (text, recordings) ->
                    val provingFirst =
                        recordings.sortedWith(
                            compareByDescending<RecordingRef> { it.proves(revision) }
                                .thenByDescending { it.worldType == NORMAL_WORLD }
                                .thenByDescending { it.revision }
                                .thenBy { it.id },
                        )
                    TextHit(text.first, text.second, provingFirst)
                }
                .sortedWith(
                    compareByDescending<TextHit> { hit ->
                            hit.recordings.count { it.proves(revision) }
                        }
                        .thenByDescending { it.recordings.size }
                        .thenBy { it.text },
                )
        return TextSearch(
            searched.get(),
            unreadable.get(),
            hits,
            capped = found.size >= MAX_TEXTS,
        )
    }

    /** Names the worlds rsprox.com does not count as normal. */
    private fun worldType(flags: Int): String =
        SPECIAL_WORLDS.firstOrNull { (bit, _) -> flags and (1 shl bit) != 0 }?.second ?: NORMAL_WORLD

    private class Needle(query: String) {
        private val bytes = ByteArray(query.length) { fold(query[it].code.toByte()) }
        private val skip = IntArray(256) { bytes.size }

        init {
            for (i in 0 until bytes.size - 1) {
                skip[bytes[i].toInt() and 0xFF] = bytes.size - 1 - i
            }
        }

        fun textsIn(data: ByteArray): Set<Pair<String, String>> {
            val texts = HashSet<Pair<String, String>>()
            var at = indexIn(data, 0)
            while (at >= 0) {
                var start = at
                while (start > 0 && at - start < MAX_TEXT && isPrintable(data[start - 1])) start--
                var end = at + bytes.size
                while (end < data.size && end - at < MAX_TEXT && isPrintable(data[end])) end++
                texts += describe(String(data, start, end - start, Charsets.ISO_8859_1))
                at = indexIn(data, end)
            }
            return texts
        }

        /** Boyer-Moore-Horspool, as there are gigabytes to go through. */
        private fun indexIn(data: ByteArray, from: Int): Int {
            val last = bytes.size - 1
            var end = from + last
            while (end < data.size) {
                val tail = fold(data[end])
                if (tail == bytes[last] && matches(data, end - last)) {
                    return end - last
                }
                end += skip[tail.toInt() and 0xFF]
            }
            return -1
        }

        private fun matches(data: ByteArray, at: Int): Boolean =
            bytes.indices.all { fold(data[at + it]) == bytes[it] }

        /** Dialogue is sent as `speaker|text` and a menu as `option|option|...`. */
        private fun describe(raw: String): Pair<String, String> {
            val parts = raw.split('|')
            val hasSpeaker = parts.size == 2 && SPEAKER.matches(parts[0])
            return when {
                hasSpeaker -> "dialogue" to "${parts[0]}: ${parts[1]}"
                parts.size > 1 -> "options" to parts.joinToString(" | ")
                else -> "text" to raw.replace("<br>", " ")
            }
        }
    }

    private companion object {
        private const val BIN = "recording.bin"
        internal const val FULL_ARCHIVE_BINS = 1000
        private const val SUB_REVISION_TO_WORLD = 4L + 1 + 1 + 8 + 2
        private const val SEARCH_THREADS = 4
        private const val MAX_TEXTS = 2000
        private const val MAX_TEXT = 500
        private val SPEAKER = Regex("""[^<>]{0,39}[^<>.?!,]""")

        /** Bits of the world flags the server sends. */
        private val SPECIAL_WORLDS =
            listOf(
                8 to "speedrun",
                16 to "beta",
                25 to "nosave",
                26 to "tournament",
                27 to "fresh_start",
                29 to "deadman",
                30 to "seasonal",
            )

        private fun fold(byte: Byte): Byte =
            if (byte in 'A'.code..'Z'.code) (byte + 32).toByte() else byte

        private fun isPrintable(byte: Byte): Boolean = byte in 32..126
    }
}
