package dev.openrune.tools

import dev.openrune.definition.constants.GamevalConventions
import dev.openrune.definition.dbtables.DBTable
import java.io.File

/**
 * Fails when a change adds or edits db tables with the old Kotlin DSL, and writes the TOML those
 * tables should use instead.
 */
object DbTableFormatCheck {

    private val ALLOWED = setOf(
        "or-cache/src/main/kotlin/dev/openrune/tables/production/ProductionTable.kt",
        "or-cache/src/main/kotlin/dev/openrune/tables/production/ProductionRowBuilder.kt",
        "or-cache/src/main/kotlin/dev/openrune/tables/production/ProductionColumns.kt",
        "or-cache/src/main/kotlin/dev/openrune/tables/production/ProductionSerializer.kt",
    )

    fun run(projectRoot: File, reportDir: File, base: String = "origin/main"): Int {
        GamevalConventions.useOsrsNaming()
        val sources = dslSources(projectRoot, base)
        reportDir.mkdirs()
        val convertedDir = File(reportDir, "converted")
        convertedDir.deleteRecursively()
        convertedDir.mkdirs()

        val converted = mutableListOf<DbTableDslConverter.Converted>()
        sources.forEach { file ->
            converted += DbTableDslConverter.convert(file)
        }
        converted.forEach { item ->
            File(convertedDir, "${item.tableName}.toml").writeText(item.toml)
        }

        val report = buildReport(projectRoot, sources, emptyList<DBTable>(), converted, convertedDir)
        File(reportDir, "report.txt").writeText(report)
        print(report)
        return if (sources.isEmpty()) 0 else 1
    }

    private fun dslSources(root: File, base: String): List<File> {
        val hits = mutableListOf<File>()
        changedKotlin(root, base).forEach { relative ->
            if (relative in ALLOWED) return@forEach
            if ("/src/test/" in "/$relative" || "/src/integration/" in "/$relative") return@forEach
            val file = File(root, relative)
            if (!file.isFile) return@forEach
            val text = file.readText()
            if (DSL.containsMatchIn(text) || packedOverride(text)) {
                hits += file
            }
        }
        return hits.sortedBy { it.relativeTo(root).invariantSeparatorsPath }
    }

    private fun changedKotlin(root: File, base: String): List<String> {
        val names = linkedSetOf<String>()
        val merge = git(root, "merge-base", base, "HEAD").trim()
        if (merge.isNotEmpty()) {
            names += git(root, "diff", "--name-only", "--diff-filter=ACMR", merge, "HEAD", "--", "*.kt")
                .lineSequence().filter { it.endsWith(".kt") }
        }
        names += git(root, "diff", "--name-only", "--diff-filter=ACMR", "HEAD", "--", "*.kt")
            .lineSequence().filter { it.endsWith(".kt") }
        names += git(root, "ls-files", "--others", "--exclude-standard", "--", "*.kt")
            .lineSequence().filter { it.endsWith(".kt") }
        return names.map { it.replace('\\', '/') }.sorted()
    }

    private fun git(root: File, vararg args: String): String {
        val process = ProcessBuilder(listOf("git", *args))
            .directory(root)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText()
        val code = process.waitFor()
        return if (code == 0) output else ""
    }

    private fun buildReport(
        root: File,
        sources: List<File>,
        packed: List<DBTable>,
        converted: List<DbTableDslConverter.Converted>,
        convertedDir: File,
    ): String = buildString {
        if (sources.isEmpty() && packed.isEmpty()) {
            appendLine("No new db tables use the old Kotlin DSL.")
            return@buildString
        }
        appendLine("New db tables must use the TOML format, not the old Kotlin DSL.")
        appendLine()
        appendLine("Write one table per file under pack/src/main/resources/pack/dbtables/.")
        appendLine("Leave PluginPack.dbTables() empty; the packer loads that directory automatically.")
        appendLine("Use RSCM symbols rather than raw ids, and put defaults on the column.")
        appendLine()
        if (sources.isNotEmpty()) {
            appendLine("Changed files that add or edit Kotlin DSL tables:")
            sources.forEach { file ->
                appendLine("- ${file.relativeTo(root).invariantSeparatorsPath}")
            }
            appendLine()
        }
        if (packed.isNotEmpty()) {
            appendLine("Packed Kotlin tables:")
            packed.forEach { table ->
                appendLine("- dbtable.${table.rscmName ?: table.tableId}")
            }
            appendLine()
        }
        if (converted.isNotEmpty()) {
            appendLine("Converted TOML:")
            converted.distinctBy { it.tableName }.forEach { item ->
                val suggested = suggestedPath(item)
                appendLine()
                appendLine("## ${item.tableName}.toml")
                if (suggested != null) appendLine("Put this at $suggested")
                appendLine()
                appendLine("```toml")
                append(item.toml.trimEnd())
                appendLine()
                appendLine("```")
            }
            appendLine()
            appendLine("The same files are in ${convertedDir.path}.")
        } else {
            appendLine("The old DSL could not be converted automatically. Rewrite each table as TOML.")
        }
    }

    private fun suggestedPath(item: DbTableDslConverter.Converted): String? {
        val path = item.source.invariantSeparatorsPath
        val pack = Regex("""(.*/pack)/src/main/kotlin/""").find(path)?.groupValues?.get(1)
        if (pack != null) return "$pack/src/main/resources/pack/dbtables/${item.tableName}.toml"
        val module = Regex("""(.*/content/.+?)/src/main/""").find(path)?.groupValues?.get(1)
        if (module != null) return "$module/pack/src/main/resources/pack/dbtables/${item.tableName}.toml"
        return "pack/src/main/resources/pack/dbtables/${item.tableName}.toml"
    }

    private fun packedOverride(text: String): Boolean {
        val match = PACKED_TABLES.find(text) ?: return false
        val body = text.substring(match.range.last).take(240)
        return !body.contains("emptyList()")
    }

    private val DSL = Regex("""\b(?:dbTable|productionTable)\s*\(""")
    private val PACKED_TABLES = Regex("""override\s+fun\s+dbTables\s*\(""")
    private val SKIP_DIRS = setOf(".git", ".gradle", "build", "out", ".idea", "node_modules")
}
