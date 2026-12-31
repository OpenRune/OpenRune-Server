package org.rsmod.tools.mcp.dumps

data class DumpEntry(
    val id: Int,
    val name: String,
    val body: String,
)

object DumpNpcIndex {
    private val HEADER = Regex("""^//\s*(\d+)\s*$""")
    private val SYMBOL = Regex("""^\[(.+)]\s*$""")

    fun parse(text: String): Map<Int, DumpEntry> {
        val entries = linkedMapOf<Int, DumpEntry>()
        var currentId: Int? = null
        var currentName = ""
        val body = StringBuilder()

        fun flush() {
            val id = currentId ?: return
            entries[id] = DumpEntry(id = id, name = currentName.ifBlank { "($id)" }, body = body.toString().trimEnd())
        }

        for (raw in text.lineSequence()) {
            val line = raw.trimEnd()
            val header = HEADER.matchEntire(line)
            if (header != null) {
                flush()
                currentId = header.groupValues[1].toInt()
                currentName = ""
                body.clear()
                body.appendLine(line)
                continue
            }
            if (currentId == null) {
                continue
            }
            body.appendLine(line)
            val symbol = SYMBOL.matchEntire(line.trim())
            if (symbol != null && currentName.isBlank()) {
                currentName = symbol.groupValues[1]
            }
            if (line.startsWith("name=")) {
                currentName = line.substringAfter("name=").trim()
            }
        }
        flush()
        return entries
    }

    fun search(entries: Map<Int, DumpEntry>, query: String?, id: Int?, limit: Int): List<DumpEntry> {
        val normalized = query?.trim()?.lowercase().orEmpty()
        return entries.values
            .asSequence()
            .filter { id == null || it.id == id }
            .filter {
                normalized.isBlank() ||
                    it.name.lowercase().contains(normalized) ||
                    it.body.lowercase().contains(normalized) ||
                    it.id.toString() == normalized
            }
            .sortedBy { it.id }
            .take(limit.coerceIn(1, 50))
            .toList()
    }
}
