package org.rsmod.tools.mcp.recordings

import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.GZIPInputStream

/** Turns the text RSProx prints for a recording into the JSON rsprox.com answers with. */
internal object RecordingTranscript {
    private val mapper = jacksonObjectMapper()
    private val CYCLE = Regex("""\[(\d+)]""")
    private val PACKET = Regex("""\[([a-z0-9_]+)]""")
    private val MESSAGE = Regex("""\[message_game] type=(\w+), message="(.*)"""")
    private val SYMBOL = Regex("""\bid=([^\s,()]+)""")

    /** These change every tick or so and would bury the rest. */
    private val CLOCKS = setOf("map_clock", "date_vars")

    /** Dialogue lines further apart than this belong to separate conversations on rsprox.com. */
    private const val CONVERSATION_GAP = 5

    fun range(recording: ObjectNode, transcript: Path, from: Int, to: Int): ObjectNode {
        val body = mapper.createObjectNode()
        body.set<ObjectNode>("recording", recording)
        body.putObject("range").put("from", from).put("to", to)
        val events = body.putArray("events")
        val lines = body.putObject("context").putArray("lines")
        var leftOut = 0
        var inventory: ObjectNode? = null
        forEachLine(transcript, from, to) { tick, line ->
            lines.addObject().put("tick", tick).put("text", line)
            val text = line.trim()
            val slots = inventory
            if (slots != null && text.startsWith("- ")) {
                slots.put("text", slots.path("text").asText() + text.replaceFirst("-", ";"))
            } else if (text != "[objs]") {
                val event = addEvent(events, tick, text)
                inventory = event?.takeIf { it.path("kind").asText() == "inv" }
                if (event == null) {
                    leftOut++
                }
            }
        }
        body.put("left_out", leftOut)
        return body
    }

    fun summary(recording: ObjectNode, transcript: Path): ObjectNode {
        val body = mapper.createObjectNode()
        body.set<ObjectNode>("recording", recording)
        val conversations = body.putObject("highlights").putArray("conversations")
        var last: ObjectNode? = null
        forEachLine(transcript, from = 0, to = Int.MAX_VALUE) { tick, line ->
            val message = message(line.trim())?.takeIf { it.first == "dialogue" }
            if (message != null) {
                val current = last?.takeIf { tick - it.path("to").asInt() <= CONVERSATION_GAP }
                last =
                    current?.put("to", tick)
                        ?: conversations
                            .addObject()
                            .put("from", tick)
                            .put("to", tick)
                            .put("text", message.second)
            }
        }
        return body
    }

    private fun addEvent(events: ArrayNode, tick: Int, line: String): ObjectNode? {
        val message = message(line)
        val kind = message?.first ?: kindOf(line) ?: return null
        val symbol = SYMBOL.find(line)?.groupValues?.get(1)
        val isClock = symbol in CLOCKS || symbol.orEmpty().startsWith("date_")
        if (isClock) {
            return null
        }
        val event = events.addObject().put("tick", tick).put("kind", kind)
        event.put("text", message?.second ?: line)
        if (message == null && symbol != null) {
            event.put("key", "$kind:$symbol")
        }
        return event
    }

    private fun kindOf(line: String): String? {
        val packet = PACKET.matchAt(line, 0)?.groupValues?.get(1) ?: return null
        return when {
            packet.startsWith("varp") -> "varp"
            packet == "varbit" -> "varbit"
            packet == "runclientscript" -> "script"
            packet.startsWith("if_open") || packet.startsWith("if_close") -> "interface"
            packet.startsWith("update_inv") -> "inv"
            packet.startsWith("update_stat") -> "stat"
            packet.startsWith("rebuild") -> "region"
            packet == "add" && line.startsWith("[add] npc=") -> "npc"
            packet == "teleport" || packet == "teleport_speed" -> "marker"
            else -> null
        }
    }

    /** Kind and text of a game message. Dialogue comes as `speaker|text`. */
    private fun message(line: String): Pair<String, String>? {
        val (type, text) = MESSAGE.matchEntire(line)?.destructured ?: return null
        return when (type) {
            "dialogue" -> type to text.replaceFirst("|", ": ")
            "mesbox" -> type to text
            else -> "message" to text
        }
    }

    private fun forEachLine(transcript: Path, from: Int, to: Int, action: (Int, String) -> Unit) {
        GZIPInputStream(Files.newInputStream(transcript)).bufferedReader().use { reader ->
            var tick = -1
            for (line in reader.lineSequence()) {
                val cycle = if (line.startsWith("[")) CYCLE.matchEntire(line) else null
                if (cycle != null) {
                    tick = cycle.groupValues[1].toInt()
                    if (tick > to) return
                } else if (tick >= from && line.isNotBlank()) {
                    action(tick, line)
                }
            }
        }
    }
}
