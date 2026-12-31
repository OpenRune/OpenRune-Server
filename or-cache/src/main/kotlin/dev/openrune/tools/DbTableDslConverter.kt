package dev.openrune.tools

import java.io.File

/**
 * Best-effort conversion of a Kotlin db-table DSL file into one TOML file per table.
 *
 * It understands the usual `dbTable` / `column` / `row` / `columnRSCM` shape, including a
 * `for (row in ROWS)` loop over a `listOf(Row(...))`. Anything it cannot read is left for the
 * packed-table encoder.
 */
object DbTableDslConverter {

    data class Converted(val tableName: String, val toml: String, val source: File)

    fun convert(file: File): List<Converted> {
        val text = file.readText()
        if (!DSL.containsMatchIn(text)) return emptyList()
        val constants = CONST.findAll(text).associate { it.groupValues[1] to it.groupValues[2].toInt() }
        val tables = mutableListOf<Converted>()
        TABLE.findAll(text).forEach { match ->
            val tableName = match.groupValues[1]
            val serverOnly = match.groupValues[2].contains("serverOnly = true")
            val body = blockBody(text, match.range.last) ?: return@forEach
            tables += Converted(tableName, render(tableName, serverOnly, body, constants, text), file)
        }
        PRODUCTION.findAll(text).forEach { match ->
            val tableName = match.groupValues[1]
            val serverOnly = match.groupValues[2].contains("serverOnly = true")
            val body = blockBody(text, match.range.last) ?: return@forEach
            tables += Converted(tableName, renderProduction(tableName, serverOnly, body, constants), file)
        }
        return tables
    }

    private fun render(
        tableName: String,
        serverOnly: Boolean,
        body: String,
        constants: Map<String, Int>,
        fileText: String,
    ): String {
        val columns = linkedMapOf<Int, Column>()
        COLUMN.findAll(body).forEach { match ->
            val name = match.groupValues[1]
            val id = resolveId(match.groupValues[2], constants) ?: return@forEach
            val types = TYPE.findAll(match.groupValues[3]).map { it.groupValues[1] }.toList()
            if (types.isNotEmpty()) columns[id] = Column(name, types)
        }
        val out = StringBuilder()
        out.appendLine("[[dbtable.$tableName]]")
        if (serverOnly) out.appendLine("isServerOnly = true")
        out.appendLine()
        out.appendLine("[columns]")
        columns.toSortedMap().forEach { (_, column) ->
            out.appendLine("${column.name} = ${encodeTypes(column.types)}")
        }
        out.appendLine()

        ROW.findAll(body).forEach { match ->
            val rowName = match.groupValues[1].substringAfter('.')
            val rowBody = blockBody(body, match.range.last) ?: return@forEach
            writeRow(out, rowName, rowBody, columns, constants)
        }

        LOOP.findAll(body).forEach { match ->
            val item = match.groupValues[1]
            val listName = match.groupValues[2]
            val loopBody = blockBody(body, match.range.last) ?: return@forEach
            expandLoop(fileText, listName, item, loopBody, columns, constants).forEach { (rowName, rowBody) ->
                writeRow(out, rowName, rowBody, columns, constants)
            }
        }
        return out.toString().trimEnd() + "\n"
    }

    private fun renderProduction(
        tableName: String,
        serverOnly: Boolean,
        body: String,
        constants: Map<String, Int>,
    ): String {
        val out = StringBuilder()
        out.appendLine("[[dbtable.$tableName]]")
        if (serverOnly) out.appendLine("isServerOnly = true")
        out.appendLine("serializer = \"production\"")
        out.appendLine()
        ROW.findAll(body).forEach { match ->
            val rowName = match.groupValues[1].substringAfter('.')
            val rowBody = blockBody(body, match.range.last) ?: return@forEach
            out.appendLine("[[dbrow.$rowName]]")
            PRODUCTION_CALL.findAll(rowBody).forEach { call ->
                PRODUCTION_FIELD.findAll(call.groupValues[1]).forEach { field ->
                    out.appendLine("${field.groupValues[1]} = ${field.groupValues[2].trim()}")
                }
            }
            columnSets(rowBody).forEach { (idToken, raw) ->
                val id = resolveId(idToken, constants) ?: return@forEach
                out.appendLine("col_$id = ${tomlValue(raw)}")
            }
            out.appendLine()
        }
        return out.toString().trimEnd() + "\n"
    }

    private fun writeRow(
        out: StringBuilder,
        rowName: String,
        rowBody: String,
        columns: Map<Int, Column>,
        constants: Map<String, Int>,
    ) {
        out.appendLine("[[dbrow.$rowName]]")
        columnSets(rowBody).forEach { (idToken, raw) ->
            val id = resolveId(idToken, constants) ?: return@forEach
            val column = columns[id] ?: return@forEach
            out.appendLine("${column.name} = ${tomlValue(raw, column.types)}")
        }
        out.appendLine()
    }

    private fun expandLoop(
        fileText: String,
        listName: String,
        item: String,
        loopBody: String,
        columns: Map<Int, Column>,
        constants: Map<String, Int>,
    ): List<Pair<String, String>> {
        val list = Regex("""(?:val|var)\s+$listName\s*=\s*listOf\(([\s\S]*?)\)\s*(?:\n|$)""")
            .find(fileText)
            ?.groupValues
            ?.get(1)
            ?: return emptyList()
        val rows = mutableListOf<Pair<String, String>>()
        ROW_CTOR.findAll(list).forEach { ctor ->
            val args = splitArgs(ctor.groupValues[1])
            val fields = rowFields(fileText)
            if (fields.isEmpty() || args.size < fields.size) return@forEach
            val values = fields.zip(args).toMap()
            val rowName = values["row"]?.trim('"')?.substringAfter('.') ?: return@forEach
            var expanded = loopBody
            values.forEach { (field, value) ->
                expanded = expanded.replace("$item.$field", value)
            }
            rows += rowName to expanded
        }
        return rows
    }

    private fun rowFields(fileText: String): List<String> {
        val match = Regex("""data class \w+\(([\s\S]*?)\)""").find(fileText) ?: return emptyList()
        return match.groupValues[1].split(',').mapNotNull { part ->
            Regex("""(?:val|var)\s+(\w+)""").find(part)?.groupValues?.get(1)
        }
    }

    private fun tomlValue(raw: String, types: List<String> = emptyList()): String {
        val text = raw.trim().removeSuffix(",")
        MAPPING_LIST.find(text)?.let { match ->
            val symbols = STRING.findAll(match.groupValues[1]).map { "\"${it.groupValues[1]}\"" }.toList()
            return formatList(symbols)
        }
        if (text.startsWith("listOf(") && text.endsWith(")")) {
            val items = splitArgs(text.removePrefix("listOf(").removeSuffix(")")).map { tomlValue(it, types) }
            return formatList(items)
        }
        if (text == "true" || text == "false") return text
        if (text.startsWith("\"") && text.endsWith("\"")) return text
        if (types.singleOrNull() == "BOOLEAN") {
            return if (text == "1" || text == "true") "true" else "false"
        }
        return text
    }

    private fun encodeTypes(types: List<String>): String =
        when {
            types.size == 1 -> "\"${types[0]}\""
            types.distinct().size == 1 -> "{ type = \"${types[0]}\", count = ${types.size} }"
            else -> types.joinToString(", ", "[", "]") { "\"$it\"" }
        }

    private fun formatList(values: List<String>): String =
        when {
            values.size <= 1 -> values.joinToString(", ", "[", "]")
            values.size == 2 -> values.joinToString(", ", "[", "]")
            else -> values.joinToString(",\n    ", "[\n    ", ",\n]")
        }

    private fun resolveId(token: String, constants: Map<String, Int>): Int? =
        token.toIntOrNull() ?: constants[token]

    private fun blockBody(text: String, openBraceIndex: Int): String? {
        val start = text.indexOf('{', openBraceIndex)
        if (start < 0) return null
        var depth = 0
        for (i in start until text.length) {
            when (text[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return text.substring(start + 1, i)
                }
            }
        }
        return null
    }

    private fun columnSets(body: String): List<Pair<String, String>> {
        val sets = mutableListOf<Pair<String, String>>()
        val call = Regex("""column(?:RSCM)?\(""")
        call.findAll(body).forEach { match ->
            val open = body.indexOf('(', match.range.first)
            val close = matchingParen(body, open) ?: return@forEach
            val args = splitArgs(body.substring(open + 1, close))
            if (args.size >= 2) {
                sets += args[0] to args.drop(1).joinToString(", ")
            }
        }
        return sets
    }

    private fun matchingParen(text: String, open: Int): Int? {
        var depth = 0
        var quote = false
        for (i in open until text.length) {
            val ch = text[i]
            when {
                ch == '"' && (i == 0 || text[i - 1] != '\\') -> quote = !quote
                !quote && ch == '(' -> depth++
                !quote && ch == ')' -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return null
    }

    private fun splitArgs(text: String): List<String> {
        val args = mutableListOf<String>()
        val current = StringBuilder()
        var depth = 0
        var quote = false
        text.forEach { ch ->
            when {
                ch == '"' -> {
                    quote = !quote
                    current.append(ch)
                }
                !quote && (ch == '(' || ch == '[' || ch == '{') -> {
                    depth++
                    current.append(ch)
                }
                !quote && (ch == ')' || ch == ']' || ch == '}') -> {
                    depth--
                    current.append(ch)
                }
                !quote && ch == ',' && depth == 0 -> {
                    args += current.toString().trim()
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotBlank()) args += current.toString().trim()
        return args.filter { it.isNotEmpty() }
    }

    private data class Column(val name: String, val types: List<String>)

    private val DSL = Regex("""\b(?:dbTable|productionTable)\s*\(""")
    private val TABLE = Regex("""dbTable\(\s*"dbtable\.([A-Za-z0-9_]+)"([^)]*)\)""")
    private val PRODUCTION = Regex("""productionTable\(\s*"dbtable\.([A-Za-z0-9_]+)"([^)]*)\)""")
    private val CONST = Regex("""const val ([A-Z0-9_]+)\s*=\s*(\d+)""")
    private val COLUMN = Regex("""column\(\s*"([^"]+)"\s*,\s*([A-Za-z0-9_]+)\s*,\s*([^)]+)\)""")
    private val TYPE = Regex("""VarType\.([A-Z0-9_]+)""")
    private val ROW = Regex("""row\(\s*"((?:dbrow\.)?[A-Za-z0-9_]+)"""")
    private val LOOP = Regex("""for\s*\(\s*(\w+)\s+in\s+(\w+)\s*\)""")
    private val STRING = Regex(""""([^"]+)"""")
    private val MAPPING_LIST = Regex("""listOf\(([\s\S]*?)\)\s*\.map\s*\{\s*ConstantProvider\.getMapping""")
    private val ROW_CTOR = Regex("""\w+\(([\s\S]*?)\)""")
    private val PRODUCTION_CALL = Regex("""production\s*\{([\s\S]*?)\}""")
    private val PRODUCTION_FIELD = Regex("""(input|statReq|xp|output|category)\s*=\s*([^\n]+)""")
}
