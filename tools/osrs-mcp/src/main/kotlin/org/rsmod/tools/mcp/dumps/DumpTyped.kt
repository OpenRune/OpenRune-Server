package org.rsmod.tools.mcp.dumps

import kotlin.math.ceil

data class DumpParam(
    val id: Int,
    val name: String,
    val type: String?,
    val default: String?,
    val body: String,
)

data class DumpEnum(
    val id: Int,
    val name: String,
    val inputType: String?,
    val outputType: String?,
    val default: String?,
    val values: List<Pair<String, String>>,
    val body: String,
)

data class DumpSeqDuration(
    val id: Int,
    val name: String,
    val frames: Int,
    val clientCycles: Int,
    val ticks: Int,
    val body: String,
)

object DumpTyped {
    private val GAMEVAL_TABLES =
        setOf(
            "obj",
            "namedobj",
            "loc",
            "npc",
            "component",
            "enum",
            "struct",
            "seq",
            "spotanim",
            "inv",
            "stat",
            "midi",
            "dbrow",
            "dbtable",
            "varp",
            "varbit",
            "interface",
        )

    fun params(text: String): Map<Int, DumpParam> =
        DumpNpcIndex.parse(text).mapValues { (_, entry) ->
            DumpParam(
                id = entry.id,
                name = entry.name,
                type = field(entry.body, "type"),
                default = field(entry.body, "default"),
                body = entry.body,
            )
        }

    fun enums(text: String): Map<Int, DumpEnum> =
        DumpNpcIndex.parse(text).mapValues { (_, entry) ->
            val values =
                entry.body.lineSequence()
                    .map { it.trim() }
                    .filter { it.startsWith("val=") }
                    .map { line ->
                        val raw = line.substringAfter("val=")
                        val key = raw.substringBefore(',')
                        val value = raw.substringAfter(',', missingDelimiterValue = "")
                        key to value
                    }
                    .toList()
            DumpEnum(
                id = entry.id,
                name = entry.name,
                inputType = field(entry.body, "inputtype"),
                outputType = field(entry.body, "outputtype"),
                default = field(entry.body, "default"),
                values = values,
                body = entry.body,
            )
        }

    fun seqDuration(entry: DumpEntry): DumpSeqDuration {
        val delays =
            entry.body.lineSequence()
                .map { it.trim() }
                .filter { it.startsWith("delay") && it.contains('=') }
                .mapNotNull { it.substringAfter('=').trim().toIntOrNull() }
                .toList()
        val frames =
            entry.body.lineSequence().count { it.trim().startsWith("frame") && it.contains('=') }
        val cycles = delays.sum()
        return DumpSeqDuration(
            id = entry.id,
            name = entry.name,
            frames = frames,
            clientCycles = cycles,
            ticks = tickDuration(delays),
            body = entry.body,
        )
    }

    fun formatParam(current: DumpPin, param: DumpParam): String = buildString {
        append("${param.id} ${param.name} type=${param.type ?: "-"} default=${param.default ?: "-"}")
        val type = param.type?.lowercase()
        if (type != null && type in GAMEVAL_TABLES) {
            append(" gameval=$type")
        }
        append(" @${current.sha.take(12)}")
    }

    fun formatEnum(current: DumpPin, enum: DumpEnum): String = buildString {
        append("${enum.id} ${enum.name} ${enum.inputType ?: "-"}->${enum.outputType ?: "-"}")
        if (enum.values.isEmpty()) {
            append(" values=none")
        } else {
            append(" ")
            append(enum.values.joinToString(",") { "${it.first}=${it.second}" })
        }
        append(" @${current.sha.take(12)}")
    }

    fun formatSeq(current: DumpPin, seq: DumpSeqDuration): String =
        "${seq.id} ${seq.name} ${seq.ticks}t ${seq.clientCycles}c ${seq.frames}f @${current.sha.take(12)}"

    fun formatDbRow(current: DumpPin, entry: DumpEntry): String = buildString {
        append("${entry.id} ${entry.name}")
        field(entry.body, "table")?.let { append(" table=$it") }
        val data =
            entry.body.lineSequence()
                .map { it.trim() }
                .filter { it.startsWith("data=") }
                .map { it.substringAfter("data=") }
                .toList()
        if (data.isNotEmpty()) {
            append(" ")
            append(data.joinToString(";"))
        }
        append(" @${current.sha.take(12)}")
    }

    fun formatDbTable(current: DumpPin, entry: DumpEntry): String = buildString {
        append("${entry.id} ${entry.name}")
        val columns =
            entry.body.lineSequence()
                .map { it.trim() }
                .filter { it.startsWith("column=") }
                .map { it.substringAfter("column=") }
                .toList()
        if (columns.isNotEmpty()) {
            append(" cols=")
            append(columns.joinToString(","))
        }
        append(" @${current.sha.take(12)}")
    }

    fun formatStruct(current: DumpPin, entry: DumpEntry): String = buildString {
        append("${entry.id} ${entry.name}")
        val params =
            entry.body.lineSequence()
                .map { it.trim() }
                .filter { it.startsWith("param=") }
                .map { it.substringAfter("param=") }
                .toList()
        if (params.isNotEmpty()) {
            append(" ")
            append(params.joinToString(";"))
        }
        append(" @${current.sha.take(12)}")
    }

    fun formatInv(current: DumpPin, entry: DumpEntry): String =
        "${entry.id} ${entry.name} size=${field(entry.body, "size") ?: "?"} @${current.sha.take(12)}"


    internal fun tickDuration(delays: List<Int>): Int {
        if (delays.isEmpty()) {
            return 0
        }
        val valid = delays.dropLastWhile { it > 30 }
        val buffer = if (valid.size != delays.size) 5 else 0
        val durationMs = (valid.sum() + buffer) * 20
        return ceil(durationMs / 600.0).toInt()
    }

    private fun field(body: String, key: String): String? =
        body.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("$key=") }
            ?.substringAfter('=')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
}
