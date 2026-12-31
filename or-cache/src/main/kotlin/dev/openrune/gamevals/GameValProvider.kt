package dev.openrune.gamevals

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.definition.constants.GameValWrite
import dev.openrune.definition.constants.GamevalConflicts
import dev.openrune.definition.constants.MutableMappingProvider
import dev.openrune.definition.constants.UnassignedGameVal
import dev.openrune.definition.constants.use
import dev.openrune.rscm.RSCMType
import it.unimi.dsi.fastutil.ints.IntOpenHashSet
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import kotlin.io.use

class GameValProvider(
    private val gamevalResources: ClassLoader? = GameValProvider::class.java.classLoader,
) : MutableMappingProvider {

    override val mappings: MutableMap<String, MutableMap<String, Int>> = mutableMapOf()
    val maxBaseID: MutableMap<String, Int> = mutableMapOf()

    private val sources: MutableMap<Pair<String, String>, File> = mutableMapOf()
    private val formats: MutableMap<File, SourceFormat> = mutableMapOf()
    private val unassigned: MutableList<UnassignedGameVal> = mutableListOf()

    private var generatedFile: File? = null

    private val usedValues: MutableMap<String, IntOpenHashSet> = mutableMapOf()

    private var conflicts = GamevalConflicts.Collector()

    private val logger = InlineLogger()

    companion object {
        const val UNASSIGNED_ID = -1

        fun sourceFiles(
            rootDir: String,
            binaryDir: File = File("${rootDir}.data/gamevals-binary"),
        ): Array<File> =
            arrayOf(
                File(binaryDir, "gamevals.dat"),
                File(binaryDir, GeneratedGameVals.FILE_NAME),
                Paths.get("${rootDir}content").toFile(),
                Paths.get("${rootDir}api").toFile(),
                Paths.get("${rootDir}.data", "gamevals").toFile(),
            )

        fun load(rootDir: String = "") {
            GameValProvider().use(*sourceFiles(rootDir))
        }

        fun loadIsolated(
            rootDir: String = "",
            binaryDir: File = File("${rootDir}.data/gamevals-binary"),
        ): GameValProvider {
            val provider = GameValProvider()
            provider.load(*sourceFiles(rootDir, binaryDir))
            return provider
        }
    }

    override fun load(vararg files: File) {
        require(files.isNotEmpty()) { "Expected at least gamevals.dat to load from" }

        sources.clear()
        formats.clear()
        unassigned.clear()
        usedValues.clear()
        conflicts = GamevalConflicts.Collector()

        val timings = if (logger.isDebugEnabled) LinkedHashMap<String, Long>() else null

        timings.step("dat") { decodeGameValDat(files[0]) }

        generatedFile = files.getOrNull(1)
        timings.step("generated-dat") {
            generatedFile?.takeIf { it.exists() }?.let {
                decodeGameValDat(it, updateMaxBaseId = false)
            }
        }

        val contentDir = files.getOrNull(2)?.takeIf { it.exists() && it.isDirectory }
        val apiDir = files.getOrNull(3)?.takeIf { it.exists() && it.isDirectory }
        val gamevalsDir = files.getOrNull(4)?.takeIf { it.exists() && it.isDirectory }

        val sourceTomls =
            timings.step("source-scan") {
                listOfNotNull(contentDir, apiDir).flatMap(::findGameValTomls)
            }
        timings.step("source-parse") { sourceTomls.forEach(::processGameValToml) }

        timings.step("rscm") {
            gamevalsDir?.walk()
                ?.filter(File::isFile)
                ?.forEach(::processRSCMFile)
        }

        timings.step("classpath-toml") { loadClasspathGameValTomls() }

        timings.step("collect-unassigned") { collectUnassigned() }

        reportConflicts()

        if (timings != null) {
            logger.debug {
                "Gameval load: " + timings.entries.joinToString { (k, v) -> "$k=${v}ms" }
            }
        }
    }

    /**
     * Finds the `gamevals.toml` files under [dir], in sorted order so the ids handed to `-1`
     * placeholders do not depend on filesystem enumeration order.
     *
     * `File.walk` costs a `stat` per entry; on this tree (~4.8k source files for 86 matches) the NIO
     * walk is about twice as fast because Windows returns the attributes with the directory entry.
     */
    private fun findGameValTomls(dir: File): List<File> {
        val found = ArrayList<File>()
        Files.walkFileTree(
            dir.toPath(),
            object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(
                    path: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult =
                    if (path.fileName.toString() in GENERATED_DIRS) {
                        FileVisitResult.SKIP_SUBTREE
                    } else {
                        FileVisitResult.CONTINUE
                    }

                override fun visitFile(path: Path, attrs: BasicFileAttributes): FileVisitResult {
                    if (attrs.isRegularFile && path.fileName.toString() == "gamevals.toml") {
                        found += path.toFile()
                    }
                    return FileVisitResult.CONTINUE
                }

                override fun visitFileFailed(path: Path, exc: IOException): FileVisitResult =
                    FileVisitResult.CONTINUE
            },
        )
        found.sortBy { it.invariantSeparatorsPath }
        return found
    }

    private inline fun <T> MutableMap<String, Long>?.step(name: String, block: () -> T): T {
        if (this == null) {
            return block()
        }
        val start = System.nanoTime()
        val result = block()
        put(name, (System.nanoTime() - start) / 1_000_000)
        return result
    }

    private fun collectUnassigned() {
        unassigned.clear()
        mappings.forEach { (table, entries) ->
            entries.forEach { (fullKey, value) ->
                if (value != UNASSIGNED_ID) return@forEach
                val key = fullKey.removePrefix("$table.")
                sources[table to key]?.let { unassigned += UnassignedGameVal(table, key, it) }
            }
        }
    }

    override fun unassignedGameVals(): List<UnassignedGameVal> = unassigned.toList()

    override fun maxBaseId(table: String): Int = maxBaseID[table] ?: -1

    override fun sourceOf(table: String, key: String): File? = sources[table to key]

    override fun writeGameVals(entries: List<GameValWrite>) {
        val (generated, declared) = entries.partition { it.generated }

        declared.groupBy { it.source }.forEach { (file, fileEntries) ->
            requireNotNull(file) {
                "No source file for declared gameval(s): ${fileEntries.joinToString { it.key }}"
            }
            writeFile(file, fileEntries)
        }

        if (generated.isNotEmpty()) {
            writeGeneratedDat(generated)
        }

        entries.forEach { entry ->
            mappings.getOrPut(entry.table) { mutableMapOf() }["${entry.table}.${entry.key}"] = entry.id
            // This writes straight into `mappings`, so the uniqueness index has to follow it.
            if (entry.id != UNASSIGNED_ID) {
                usedValues[entry.table]?.add(entry.id)
            }
            if (!entry.generated) {
                entry.source?.let { sources[entry.table to entry.key] = it }
            }
        }

        unassigned.removeAll { placeholder ->
            declared.any { it.table == placeholder.table && it.key == placeholder.key }
        }
    }

    private fun writeGeneratedDat(entries: List<GameValWrite>) {
        val tables = entries
            .groupBy { it.table }
            .mapValues { (_, rows) -> rows.sortedBy { it.id }.map { "${it.key}=${it.id}" } }

        GeneratedGameVals.replaceTables(tables)
    }

    private fun writeFile(file: File, entries: List<GameValWrite>) {
        when (formats[file] ?: SourceFormat.of(file)) {
            SourceFormat.TOML -> writeTomlFile(file, entries)
            SourceFormat.RSCM -> writeRscmFile(file, entries)
        }
    }

    private fun writeTomlFile(file: File, entries: List<GameValWrite>) {
        val separator = file.lineSeparator()
        val lines = file.readLinesOrEmpty()

        fun indexOfKey(table: String, key: String): Int {
            var current: String? = null
            lines.forEachIndexed { index, line ->
                val trimmed = line.trim()
                GAMEVALS_SECTION_REGEX.find(trimmed)?.let {
                    current = it.groupValues[1]
                    return@forEachIndexed
                }
                if (current == table && parseGameValTomlEntry(trimmed, file.name)?.first == key) {
                    return index
                }
            }
            return -1
        }

        fun endOfSection(table: String): Int {
            val header = lines.indexOfFirst {
                GAMEVALS_SECTION_REGEX.find(it.trim())?.groupValues?.get(1) == table
            }
            if (header == -1) return -1
            var last = header
            for (index in header + 1 until lines.size) {
                if (GAMEVALS_SECTION_REGEX.matches(lines[index].trim())) break
                if (lines[index].isNotBlank()) last = index
            }
            return last
        }

        entries.filter { it.after == null }.forEach { entry ->
            val index = indexOfKey(entry.table, entry.key)
            require(index != -1) {
                "Cannot assign '${entry.key}' in ${file.name}: it is not declared under [gamevals.${entry.table}]"
            }
            lines[index] = "${entry.key} = ${entry.id}"
        }

        entries.filter { it.after != null }.forEach { entry ->
            val anchor = indexOfKey(entry.table, entry.after!!)
            val line = "${entry.key} = ${entry.id}"
            when {
                anchor != -1 -> lines.add(anchor + 1, line)
                endOfSection(entry.table) != -1 -> lines.add(endOfSection(entry.table) + 1, line)
                else -> {
                    if (lines.isNotEmpty() && lines.last().isNotBlank()) lines.add("")
                    lines.add("[gamevals.${entry.table}]")
                    lines.add(line)
                }
            }
        }

        file.parentFile?.mkdirs()
        file.writeText(lines.joinToString(separator, postfix = separator))
    }

    private fun writeRscmFile(file: File, entries: List<GameValWrite>) {
        val separator = file.lineSeparator()
        val lines = file.readLinesOrEmpty()

        fun indexOfKey(key: String): Int = lines.indexOfFirst { line ->
            line.isNotBlank() && runCatching { parseRSCMV2Line(line, 0).first }.getOrNull() == key
        }

        entries.filter { it.after == null }.forEach { entry ->
            val index = indexOfKey(entry.key)
            require(index != -1) {
                "Cannot assign '${entry.key}' in ${file.name}: the key is not declared in that file"
            }
            lines[index] = "${entry.key}=${entry.id}"
        }

        entries.filter { it.after != null }.forEach { entry ->
            val anchor = indexOfKey(entry.after!!)
            val line = "${entry.key}=${entry.id}"
            if (anchor == -1) lines.add(line) else lines.add(anchor + 1, line)
        }

        file.parentFile?.mkdirs()
        file.writeText(lines.joinToString(separator, postfix = separator))
    }

    private fun processGameValToml(file: File) {
        formats[file] = SourceFormat.TOML
        file.inputStream().use { stream -> processGameValToml(stream, file) }
    }

    private fun loadClasspathGameValTomls() {
        val loader = gamevalResources ?: return
        loader.getResources("gamevals.toml").asSequence().forEach { url ->
            url.openStream().use { stream -> processGameValToml(stream, file = null) }
        }
    }

    private fun isClasspathFillIn(table: String, key: String, value: Int): Boolean {
        val tableMappings = mappings.getValue(table)
        return value != UNASSIGNED_ID &&
            !tableMappings.containsKey("$table.$key") &&
            !tableMappings.containsValue(value)
    }

    /** A null [file] is a classpath resource: it only adds assigned keys no source declared. */
    private fun processGameValToml(input: InputStream, file: File?) {
        var currentTable: String? = null

        input.bufferedReader().useLines { lines ->
            lines.forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    return@forEach
                }

                GAMEVALS_SECTION_REGEX.find(trimmed)?.let { match ->
                    currentTable = match.groupValues[1].takeIf { it in RSCMType.RSCM_PREFIXES }
                    return@forEach
                }

                val table = currentTable ?: return@forEach
                val (key, value) =
                    parseGameValTomlEntry(trimmed, file?.name ?: "gamevals.toml") ?: return@forEach

                mappings.putIfAbsent(table, mutableMapOf())
                val (parsedKey, parsedValue) = parseRSCMV2Line("$key=$value", 0)
                if (file == null && !isClasspathFillIn(table, parsedKey, parsedValue)) {
                    return@forEach
                }
                putMapping(table, parsedKey, parsedValue, file)
            }
        }
    }

    private fun parseGameValTomlEntry(line: String, source: String): Pair<String, Int>? {
        if (line.startsWith("[") || line.startsWith("#")) {
            return null
        }

        val equalsIndex = line.indexOf('=')
        if (equalsIndex <= 0) {
            return null
        }

        val key = line.substring(0, equalsIndex).trim()
        val value = line.substring(equalsIndex + 1).trim().toIntOrNull()
        if (value == null) {
            return null
        }

        if (key.isEmpty()) {
            throw IllegalArgumentException("Invalid empty key in $source: '$line'")
        }

        return key to value
    }

    private fun processRSCMFile(file: File) {
        val table = file.nameWithoutExtension
        val lines = file.readLines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return

        formats[file] = SourceFormat.RSCM
        mappings.putIfAbsent(table, mutableMapOf())

        lines.forEachIndexed { lineNumber, line ->
            try {
                val (key, value) = parseRSCMV2Line(line, lineNumber + 1)
                putMapping(table, key, value, file)
            } catch (e: Exception) {
                throw IllegalArgumentException("Failed to parse line ${lineNumber + 1} in ${file.name}: '$line'", e)
            }
        }
    }

    private fun putMapping(table: String, key: String, value: Int, file: File?) {
        val tableMappings = mappings[table]
            ?: throw IllegalArgumentException("Table '$table' does not exist in mappings.")
        val fullKey = "$table.$key"

        fun remember() = run { if (file != null) sources[table to key] = file }

        if (value == UNASSIGNED_ID) {
            if (tableMappings[fullKey] != null && tableMappings[fullKey] != UNASSIGNED_ID) return
            tableMappings[fullKey] = UNASSIGNED_ID
            remember()
            return
        }

        val maxID = maxBaseID[table] ?: -1
        require(value > maxID) {
            "Custom value '$value' for key '$key' in table '$table' must exceed the current max base ID $maxID. " +
                "Cannot override existing osrs IDs."
        }

        val existingValueForKey = tableMappings[fullKey]
        if (existingValueForKey != null && existingValueForKey != UNASSIGNED_ID) {
            if (existingValueForKey == value) {
                remember()
                return
            }
            // Keep reading. Stopping here would hide every later collision until the next build.
            conflicts.add(table, key, existingValueForKey, sourceLabel(table, key, null))
            conflicts.add(table, key, value, sourceLabel(table, key, file))
            return
        }

        if (!usedValuesFor(table, tableMappings).add(value)) {
            val existing = tableMappings.entries.first { it.value == value }
            val existingName = existing.key.substringAfter('.', existing.key)
            conflicts.add(table, existingName, value, sourceLabel(table, existingName, null))
            conflicts.add(table, key, value, sourceLabel(table, key, file))
            return
        }

        tableMappings[fullKey] = value
        remember()
    }

    private fun sourceLabel(table: String, key: String, file: File?): String =
        file?.path ?: sources[table to key]?.path ?: "classpath:gamevals.toml"

    private fun reportConflicts() {
        val found = conflicts.conflicts()
        if (found.isEmpty()) return
        throw IllegalArgumentException(
            buildString {
                append("Conflicting gamevals:")
                found.forEach { append('\n').append("  ").append(it.message) }
            },
        )
    }

    /**
     * The ids already taken in [table], so the uniqueness check in [putMapping] is a set probe.
     *
     * It used to scan every entry of the table per insert, which is ~35k comparisons for `obj`, and
     * every symbol in a `gamevals.toml` or `.rscm` file pays it - about a second of boot between the
     * two passes. The remaining linear scan only runs on the throw path, to name the clashing key.
     *
     * Built from the table on first use, which is after [decodeGameValDat] has inserted the base
     * symbols directly, and maintained by [putMapping] and [writeGameVals] after that.
     */
    private fun usedValuesFor(table: String, tableMappings: Map<String, Int>): IntOpenHashSet =
        usedValues.getOrPut(table) {
            val set = IntOpenHashSet(tableMappings.size)
            for (value in tableMappings.values) {
                if (value != UNASSIGNED_ID) {
                    set.add(value)
                }
            }
            set
        }

    private fun parseRSCMV2Line(line: String, lineNumber: Int): Pair<String, Int> = when {
        line.contains("=") -> {
            val parts = line.split("=")
            require(parts.size == 2) { "Invalid line format at $lineNumber: '$line'. Expected 'key=value'" }
            parts[0].trim() to parts[1].trim().toInt()
        }
        line.contains(":") -> {
            val parts = line.split(":")
            require(parts.size == 2) { "Invalid sub-property format at $lineNumber: '$line'. Expected 'key:subprop=value'" }
            val key = parts[0].trim()
            val valueParts = parts[1].trim().split("=")
            require(valueParts.size == 2) { "Invalid sub-property value format at $lineNumber: '${parts[1]}'" }
            key to valueParts[1].trim().toInt()
        }
        else -> throw IllegalArgumentException(
            "Invalid line format at $lineNumber: '$line'. Expected 'key=value' or 'key:subprop=value'"
        )
    }

    private fun decodeGameValDat(datFile: File, updateMaxBaseId: Boolean = true) {
        GameValDat.read(datFile).forEach { (tableName, entries) ->
            mappings.putIfAbsent(tableName, mutableMapOf())

            entries.forEach { itemString ->
                try {
                    val (key, value) = parseRSCMV2Line(itemString, 0)
                    val inserted = mappings[tableName]?.putIfAbsent("$tableName.$key", value)
                    if (inserted == null) sources[tableName to key] = datFile
                } catch (e: Exception) {
                    throw IllegalArgumentException(
                        "Failed to parse item in table '$tableName' from ${datFile.name}: '$itemString'", e
                    )
                }
            }

            if (updateMaxBaseId) {
                maxBaseID[tableName] = mappings[tableName]?.values?.maxOrNull() ?: -1
            }
        }
    }

    override fun getSupportedExtensions(): List<String> = listOf(".rscm", ".rscm2")

    private enum class SourceFormat {
        TOML,
        RSCM;

        companion object {
            fun of(file: File): SourceFormat =
                if (file.name.endsWith(".toml")) TOML else RSCM
        }
    }
}

private val GENERATED_DIRS = setOf("build", "out", "target")

private fun File.lineSeparator(): String =
    if (exists() && readText().contains("\r\n")) "\r\n" else "\n"

private fun File.readLinesOrEmpty(): MutableList<String> =
    if (exists()) readLines().toMutableList() else mutableListOf()

private val GAMEVALS_SECTION_REGEX = Regex("^\\s*\\[gamevals\\.([^.\\]]+)\\]\\s*$")
