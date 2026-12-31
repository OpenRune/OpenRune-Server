package org.rsmod.tools.mcp.dumps

import java.nio.file.Files
import java.nio.file.Path
import org.rsmod.tools.mcp.EvidenceRuntime

class InterfaceDump(private val runtime: EvidenceRuntime) {
    fun dumpInterface(name: String): String {
        val pin = runtime.dumps.pin ?: return runtime.dumps.downloadingMessage()
        val dir = Path.of(pin.path).resolve("interface")
        if (!Files.isDirectory(dir)) {
            return "Pinned dump is missing interface/ at $dir."
        }
        val file = findInterface(dir, name) ?: return "No interface matched '$name' in the pinned dump."
        val text = Files.readString(file)
        val relative = "interface/${file.fileName}"
        return formatInterface(pin, relative, text)
    }

    fun dumpCs2(name: String, limit: Int): String {
        val pin = runtime.dumps.pin ?: return runtime.dumps.downloadingMessage()
        val dir = Path.of(pin.path).resolve("script")
        if (!Files.isDirectory(dir)) {
            return "Pinned dump is missing script/ at $dir."
        }
        val needle = name.trim().lowercase().removePrefix("clientscript.")
        val hits =
            Files.list(dir).use { stream ->
                stream
                    .filter { Files.isRegularFile(it) }
                    .filter { it.fileName.toString().lowercase().contains(needle) }
                    .sorted()
                    .limit(limit.coerceIn(1, 20).toLong())
                    .toList()
            }
        if (hits.isEmpty()) {
            return "No clientscript matched '$name' in the pinned dump."
        }
        return buildString {
            appendLine("Pinned dump: ${pin.label} rev ${pin.revision} @ ${pin.sha}")
            hits.forEach { file ->
                val relative = "script/${file.fileName}"
                appendLine(pin.citation(relative, file.fileName.toString()))
                val text = Files.readString(file)
                val clipped = if (text.length > 3_000) text.take(3_000) + "\n..." else text
                appendLine(clipped)
                appendLine()
            }
        }.trimEnd()
    }

    private fun findInterface(dir: Path, name: String): Path? {
        val needle = name.trim().lowercase().removePrefix("interface.").removeSuffix(".if3")
        val files =
            Files.list(dir).use { stream ->
                stream.filter { Files.isRegularFile(it) }.toList()
            }
        files.firstOrNull { it.fileName.toString().equals("$needle.if3", ignoreCase = true) }
            ?.let { return it }
        files.firstOrNull { it.fileName.toString().equals(name.trim(), ignoreCase = true) }
            ?.let { return it }
        needle.toIntOrNull()?.let { id ->
            files.firstOrNull { file ->
                Files.readString(file).lineSequence().take(4).any { line ->
                    line.trim() == "// $id" || line.contains("interface $id")
                }
            }?.let { return it }
        }
        return files.firstOrNull { it.fileName.toString().lowercase().contains(needle) }
    }

    private fun formatInterface(pin: DumpPin, relative: String, text: String): String {
        val components = parseComponents(text)
        return buildString {
            appendLine(pin.citation(relative, pin.sha))
            appendLine("Components: ${components.size}")
            components.forEach { component ->
                append("${component.id} ${component.name} type=${component.type}")
                component.parent?.let { append(" parent=$it") }
                if (component.x != null || component.y != null) {
                    append(" pos=${component.x ?: 0},${component.y ?: 0}")
                }
                if (component.width != null || component.height != null) {
                    append(" size=${component.width ?: "?"}x${component.height ?: "?"}")
                }
                component.text?.let { append(" text=$it") }
                if (component.ops.isNotEmpty()) {
                    append(" ops=${component.ops.joinToString("|")}")
                }
                component.onLoad?.let { append(" onload=$it") }
                appendLine()
            }
        }.trimEnd()
    }

    internal fun parseComponents(text: String): List<DumpComponent> {
        val components = mutableListOf<DumpComponent>()
        var current: MutableDumpComponent? = null
        fun flush() {
            current?.let { components += it.freeze() }
            current = null
        }
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            val dumpHeader = DUMP_HEADER.matchEntire(line)
            if (dumpHeader != null) {
                flush()
                current =
                    MutableDumpComponent(
                        id = "${dumpHeader.groupValues[1]}:${dumpHeader.groupValues[2]}",
                    )
                continue
            }
            if (line == "[[component]]") {
                flush()
                current = MutableDumpComponent(id = components.size.toString())
                continue
            }
            val component = current ?: continue
            val symbol = SYMBOL.matchEntire(line)
            if (symbol != null && component.name.isBlank()) {
                component.name = symbol.groupValues[1]
                continue
            }
            val key = line.substringBefore('=', missingDelimiterValue = "")
            val value = line.substringAfter('=', missingDelimiterValue = "")
            when (key) {
                "name" -> component.name = value.trim().trim('"')
                "type" -> component.type = value.trim().trim('"')
                "layer", "parent" -> component.parent = value.trim().trim('"')
                "x" -> component.x = value.trim().toIntOrNull()
                "y" -> component.y = value.trim().toIntOrNull()
                "width" -> component.width = value.trim().toIntOrNull()
                "height" -> component.height = value.trim().toIntOrNull()
                "text" -> component.text = value.trim().trim('"')
                "onload", "on_load" -> component.onLoad = value.trim()
                "options" ->
                    component.ops +=
                        value.trim().removePrefix("[").removeSuffix("]").split(',').map {
                            it.trim().trim('"')
                        }.filter { it.isNotEmpty() }
                else ->
                    if (key.startsWith("op") && value.isNotBlank()) {
                        component.ops += value.trim()
                    }
            }
        }
        flush()
        return components
    }

    internal data class DumpComponent(
        val id: String,
        val name: String,
        val type: String,
        val parent: String?,
        val x: Int?,
        val y: Int?,
        val width: Int?,
        val height: Int?,
        val text: String?,
        val ops: List<String>,
        val onLoad: String?,
    )

    private class MutableDumpComponent(val id: String) {
        var name: String = ""
        var type: String = ""
        var parent: String? = null
        var x: Int? = null
        var y: Int? = null
        var width: Int? = null
        var height: Int? = null
        var text: String? = null
        var onLoad: String? = null
        val ops = mutableListOf<String>()

        fun freeze(): DumpComponent =
            DumpComponent(
                id = id,
                name = name.ifBlank { id },
                type = type.ifBlank { "unknown" },
                parent = parent,
                x = x,
                y = y,
                width = width,
                height = height,
                text = text,
                ops = ops.toList(),
                onLoad = onLoad,
            )
    }

    private companion object {
        private val DUMP_HEADER = Regex("""^//\s*(\d+):(\d+)\s*$""")
        private val SYMBOL = Regex("""^\[(.+)]\s*$""")
    }
}
