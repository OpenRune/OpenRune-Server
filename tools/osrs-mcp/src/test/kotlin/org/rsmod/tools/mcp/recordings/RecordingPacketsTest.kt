package org.rsmod.tools.mcp.recordings

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RecordingPacketsTest {
    private val mapper = jacksonObjectMapper()

    @Test
    fun `groups sequence spotanim projectile sound and message packets`() {
        val context =
            mapper.readTree(
                """
                {
                  "lines": [
                    {"tick": 10, "text": " [sequence] id=human_walk (819)"},
                    {"tick": 10, "text": " [spotanim] id=123"},
                    {"tick": 11, "text": " [map_projanim_v5] id=15"},
                    {"tick": 11, "text": " [sound_area_v2] id=4"},
                    {"tick": 12, "text": " [message_game] type=game, message=\"You swing your pick at the rock.\""},
                    {"tick": 12, "text": " [run] player=1"}
                  ]
                }
                """.trimIndent(),
            )
        val lines = RecordingPackets.parseLines(context)
        val grouped = RecordingPackets.formatActionGroups(lines)
        assertContains(grouped, "sequence 1")
        assertContains(grouped, "spotanim 1")
        assertContains(grouped, "projectile 1")
        assertContains(grouped, "sound 1")
        assertContains(grouped, "message 1")
        assertContains(grouped, "You swing your pick at the rock.")
        assertEquals("sequence", RecordingPackets.groupOf("sequence"))
        assertNull(RecordingPackets.groupOf("run"))
    }

    @Test
    fun `finds a tick from event text`() {
        val body =
            mapper.readTree(
                """
                {
                  "events": [
                    {"tick": 32, "kind": "dialogue", "key": "speaker:Cook", "text": "Cook: What am I to do?"}
                  ],
                  "context": { "lines": [] }
                }
                """.trimIndent(),
            )
        assertEquals(32, RecordingPackets.findTick(body, "What am I to do?"))
        assertEquals(40, RecordingPackets.findTick(body, "40"))
        assertNull(RecordingPackets.findTick(body, "missing line"))
    }
}
