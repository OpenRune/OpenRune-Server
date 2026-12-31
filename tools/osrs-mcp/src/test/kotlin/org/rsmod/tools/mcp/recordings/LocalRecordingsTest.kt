package org.rsmod.tools.mcp.recordings

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.GZIPOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

class LocalRecordingsTest {
    @Test
    fun `text search tells dialogue, menus and other text apart`() = runBlocking {
        val dir = Files.createTempDirectory("local-recordings")
        writeRecording(dir, "a", 243, "Hans|Hello there.", "Hello<br>there.", "Hello?|Bye.", "Say hello")
        writeRecording(dir, "b", 243, "Hans|Hello there.")
        writeRecording(dir, "c", 242, "Hans|Hello there.", "Oh, hello")
        val found = LocalRecordings(dir).search("HELLO", revision = 243)
        val (a, b) = listOf(RecordingRef("a", 243, "normal"), RecordingRef("b", 243, "normal"))
        val c = RecordingRef("c", 242, "normal")
        assertEquals(3, found.searched)
        assertEquals(
            listOf(
                TextHit("dialogue", "Hans: Hello there.", listOf(a, b, c)),
                TextHit("options", "Hello? | Bye.", listOf(a)),
                TextHit("text", "Say hello", listOf(a)),
                TextHit("text", "Oh, hello", listOf(c)),
            ),
            found.hits,
        )
    }

    @Test
    fun `an unreadable file is skipped and special worlds come last`() = runBlocking {
        val dir = Files.createTempDirectory("local-recordings")
        writeRecording(dir, "a", 243, "Hans|Hello there.", worldFlags = DEADMAN_WORLD)
        writeRecording(dir, "b", 243, "Hans|Hello there.")
        val broken = Files.createDirectories(dir.resolve("broken")).resolve("recording.bin")
        Files.writeString(broken, "Too many requests")
        val found = LocalRecordings(dir).search("hello", revision = 243)
        assertEquals(2, found.searched)
        assertEquals(1, found.unreadable)
        val normalFirst =
            listOf(RecordingRef("b", 243, "normal"), RecordingRef("a", 243, "deadman"))
        assertEquals(listOf(TextHit("dialogue", "Hans: Hello there.", normalFirst)), found.hits)
        val header = LocalRecordings(dir).header(dir.resolve("a").resolve("recording.bin"))
        assertEquals(RecordingHeader(revision = 243, world = 345, worldType = "deadman"), header)
    }

    @Test
    fun `a transcript becomes events and conversations`() {
        val transcript = Files.createTempFile("transcript", ".txt.gz")
        val text =
            """
            |[4]
            |    [message_game] type=dialogue, message="Hans|Hello."
            |[9]
            |    [message_game] type=dialogue, message="Me|Goodbye."
            |    [varp_large] id=map_clock (3079), old=1, new=2
            |    [varbit] id=busy (12393), old=0, new=1
            |    [update_inv_partial] com=-1:64209, id=inv (93)
            |        [objs]
            |            - slot=2, id=-1, count=0
            |[15]
            |    [message_game] type=dialogue, message="Hans|Still here?"
            """
                .trimMargin()
        GZIPOutputStream(Files.newOutputStream(transcript)).use { it.write(text.toByteArray()) }
        val recording = jacksonObjectMapper().createObjectNode()

        val conversations =
            RecordingTranscript.summary(recording, transcript).at("/highlights/conversations")
        assertEquals(
            listOf("4-9 Hans: Hello.", "15-15 Hans: Still here?"),
            conversations.map {
                "${it["from"].asInt()}-${it["to"].asInt()} ${it["text"].asText()}"
            },
        )

        val range = RecordingTranscript.range(recording, transcript, from = 5, to = 14)
        assertEquals(
            listOf(
                "dialogue Me: Goodbye.",
                "varbit [varbit] id=busy (12393), old=0, new=1",
                "inv [update_inv_partial] com=-1:64209, id=inv (93); slot=2, id=-1, count=0",
            ),
            range["events"].map { "${it["kind"].asText()} ${it["text"].asText()}" },
        )
        assertEquals(1, range["left_out"].asInt())
    }
}

internal const val DEADMAN_WORLD = (1 shl 29) or 1

internal fun writeRecording(
    dir: Path,
    id: String,
    revision: Int,
    vararg texts: String,
    worldFlags: Int = 1,
) {
    val bytes = ByteArrayOutputStream()
    DataOutputStream(bytes).use { out ->
        out.writeInt(1)
        out.writeInt(revision)
        out.writeInt(1)
        out.writeByte(4)
        out.writeByte(5)
        out.writeLong(0)
        out.writeShort(345)
        out.writeInt(worldFlags)
        texts.forEach { text ->
            out.writeByte(0)
            out.write(text.toByteArray())
        }
        out.writeByte(0)
    }
    val recording = Files.createDirectories(dir.resolve(id))
    Files.write(recording.resolve("recording.bin"), bytes.toByteArray())
}
