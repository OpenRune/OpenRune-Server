package org.rsmod.tools.mcp.recordings

import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class RecordingDecoderTest {
    @Test
    fun `decodes a 243 recording into dialogue and ticks`() {
        val dir = Files.createTempDirectory("decode-recording")
        val bin = dir.resolve("recording.bin")
        Files.write(bin, sample243())
        val decoded = RecordingDecoder.decode(bin)
        assertEquals(243, decoded.revision)
        assertEquals(1, decoded.ticks)
        assertContains(decoded.transcript, "[message_game] type=dialogue, message=\"Hans|Hello.\"")
        assertContains(decoded.transcript, "[0]")
    }

    @Test
    fun `walks a downloaded 243 recording when one is present`() {
        val data =
            System.getenv("LOCALAPPDATA")?.let { Path.of(it) }
                ?: Path.of(System.getProperty("user.home"), "AppData", "Local")
        val sample =
            data.resolve("OpenRune/osrs-mcp/recordings")
                .resolve("000328e0496b4325a9a5520f7b23ac7d")
                .resolve("recording.bin")
        if (!Files.isRegularFile(sample)) {
            return
        }
        val decoded = RecordingDecoder.decode(sample)
        assertEquals(243, decoded.revision)
        assertEquals(true, decoded.ticks > 0)
        assertContains(decoded.transcript, "Welcome to Old School RuneScape.")
    }

    internal fun sample243(): ByteArray {
        val out = ByteArrayOutputStream()
        fun p1(v: Int) = out.write(v and 0xFF)
        fun p2(v: Int) {
            p1(v shr 8)
            p1(v)
        }
        fun p4(v: Int) {
            p2(v shr 16)
            p2(v)
        }
        fun p8(v: Long) {
            p4((v shr 32).toInt())
            p4(v.toInt())
        }
        fun pjstr(s: String) {
            s.forEach { p1(it.code) }
            p1(0)
        }
        fun midi(v: Int) {
            val bytes = ArrayList<Int>()
            var value = v
            bytes += value and 0x7F
            value = value ushr 7
            while (value > 0) {
                bytes.add(0, (value and 0x7F) or 0x80)
                value = value ushr 7
            }
            bytes.forEach { p1(it) }
        }
        p4(1)
        p4(243)
        p4(1)
        p1(4)
        p1(5)
        p8(0)
        p2(301)
        p4(1)
        p1(3)
        pjstr("oldschool.runescape.com")
        pjstr("-")
        p2(1)
        p2(0)
        pjstr("Native")
        p4(0)
        val message = "Hans|Hello."
        val payload = ByteArrayOutputStream()
        payload.write(114)
        payload.write(0)
        message.forEach { payload.write(it.code) }
        payload.write(0)
        val body = payload.toByteArray()
        midi(1)
        p1(119)
        p1(body.size)
        out.write(body)
        midi(1)
        p1(23)
        return out.toByteArray()
    }
}
