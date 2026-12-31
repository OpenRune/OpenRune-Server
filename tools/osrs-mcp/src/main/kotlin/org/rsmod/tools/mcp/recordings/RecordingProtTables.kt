package org.rsmod.tools.mcp.recordings

internal data class Prot(val name: String, val size: Int)

internal class ProtTable(val server: Map<Int, Prot>, val client: Map<Int, Prot>)

internal object RecordingProtTables {
    private val tables = HashMap<Int, ProtTable>()

    fun of(revision: Int): ProtTable =
        tables.getOrPut(revision) { load(revision) }

    private fun load(revision: Int): ProtTable {
        val path = "recordings/prot-$revision.txt"
        val stream =
            RecordingProtTables::class.java.classLoader.getResourceAsStream(path)
                ?: error("No packet table for revision $revision.")
        val server = HashMap<Int, Prot>()
        val client = HashMap<Int, Prot>()
        stream.bufferedReader().useLines { lines ->
            for (line in lines) {
                if (line.isBlank()) {
                    continue
                }
                val parts = line.split(' ')
                val opcode = parts[1].toInt()
                val prot = Prot(parts[2], parts[3].toInt())
                if (parts[0] == "S") {
                    server[opcode] = prot
                } else {
                    client[opcode] = prot
                }
            }
        }
        return ProtTable(server, client)
    }
}
