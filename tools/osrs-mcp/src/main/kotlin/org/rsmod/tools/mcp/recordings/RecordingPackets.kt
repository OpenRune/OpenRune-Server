package org.rsmod.tools.mcp.recordings

import com.fasterxml.jackson.databind.JsonNode

data class PacketLine(
    val tick: Int,
    val name: String,
    val text: String,
)

object RecordingPackets {
    private val PACKET = Regex("""\[([a-z0-9_]+)]""")

    private val SEQUENCE = setOf("sequence", "loc_anim", "if_setanim")
    private val SPOTANIM = setOf("spotanim", "spotanim_specific")
    private val PROJECTILE = setOf("map_projanim", "map_projanim_v5", "projanim")
    private val SOUND =
        setOf(
            "sound_area",
            "sound_area_v2",
            "synth_sound",
            "midi_song",
            "midi_song_v2",
            "jingle",
            "ambient_sound",
            "ambientsound_stop",
        )
    private val MESSAGE = setOf("message_game", "message_private", "mesbox")
    private val INTERFACE =
        setOf("if_opensub", "if_openmain", "if_settext", "if_setnpchead", "if_setobject")

    fun parseLines(context: JsonNode?): List<PacketLine> {
        val lines = context?.path("lines") ?: return emptyList()
        if (!lines.isArray) {
            return emptyList()
        }
        return lines.mapNotNull { node ->
            val text = node.path("text").asText("")
            val name = PACKET.find(text)?.groupValues?.get(1) ?: return@mapNotNull null
            PacketLine(tick = node.path("tick").asInt(), name = name, text = text.trim())
        }
    }

    fun groupOf(name: String): String? =
        when (name) {
            in SEQUENCE -> "sequence"
            in SPOTANIM -> "spotanim"
            in PROJECTILE -> "projectile"
            in SOUND -> "sound"
            in MESSAGE -> "message"
            in INTERFACE -> "interface"
            else -> null
        }

    fun formatActionGroups(lines: List<PacketLine>): String = buildString {
        val groups = listOf("sequence", "spotanim", "projectile", "sound", "message", "interface")
        for (group in groups) {
            val hits = lines.filter { groupOf(it.name) == group }
            if (hits.isEmpty()) {
                continue
            }
            appendLine("$group ${hits.size}")
            hits.forEach { appendLine("t${it.tick} ${it.text}") }
        }
    }.trimEnd()

    fun findTick(body: JsonNode, needle: String): Int? {
        needle.toIntOrNull()?.let { return it }
        val query = needle.trim()
        if (query.isEmpty()) {
            return null
        }
        body.path("events").forEach { event ->
            val text = event.path("text").asText("")
            val key = event.path("key").asText("")
            if (text.contains(query, ignoreCase = true) || key.contains(query, ignoreCase = true)) {
                return event.path("tick").asInt()
            }
        }
        parseLines(body.path("context")).forEach { line ->
            if (line.text.contains(query, ignoreCase = true)) {
                return line.tick
            }
        }
        return null
    }
}
