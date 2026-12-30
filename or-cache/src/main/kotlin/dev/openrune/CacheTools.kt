package dev.openrune

import com.displee.cache.CacheLibrary
import com.github.michaelbull.logging.InlineLogger
import dev.openrune.cache.CacheDelegate
import dev.openrune.cache.gameval.GameValHandler
import dev.openrune.cache.tools.Builder
import dev.openrune.cache.tools.CacheEnvironment
import dev.openrune.cache.tools.CacheTool
import dev.openrune.cache.tools.autocert.AutoCertSettings
import dev.openrune.cache.tools.autocert.CertCandidateScanner
import dev.openrune.cache.tools.cacheTool
import dev.openrune.cache.tools.cs2.PackCs2
import dev.openrune.cache.tools.cs2.UnpackDefaultCs2
import dev.openrune.cache.tools.gameval.GameValAssigner
import dev.openrune.cache.tools.iftype.PackIfType
import dev.openrune.cache.tools.incremental.CacheVerification
import dev.openrune.cache.tools.incremental.IncrementalSession
import dev.openrune.cache.tools.tasks.CacheTask
import dev.openrune.cache.tools.tasks.TaskType
import dev.openrune.cache.tools.tasks.impl.PackModels
import dev.openrune.cache.tools.tasks.impl.PackSprites
import dev.openrune.cache.tools.tasks.impl.PackWorldMap
import dev.openrune.codegen.startEnumGeneration
import dev.openrune.codegen.startGeneration
import dev.openrune.definition.GameValGroupTypes
import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.toml.DbTableToml
import dev.openrune.definition.type.DBRowType
import dev.openrune.definition.type.DBTableType
import dev.openrune.definition.type.EnumType
import dev.openrune.definition.util.CacheVarLiteral
import dev.openrune.filesystem.Cache
import dev.openrune.gamevals.GameValMaxIdManifest
import dev.openrune.gamevals.GameValProvider
import dev.openrune.gamevals.GamevalDumper
import dev.openrune.gamevals.GeneratedGameVals
import dev.openrune.map.packing.MapPackers
import dev.openrune.pack.PluginPacks
import dev.openrune.tables.bindDbResolveContext
import dev.openrune.tables.registerDbTableSupport
import dev.openrune.toml.rsconfig.rsconfig
import dev.openrune.toml.tomlMapper
import dev.openrune.tools.FreeGamevals
import dev.openrune.tools.GamevalChecker
import dev.openrune.tools.LocSpawnDumper
import dev.openrune.tools.MinifyServerCache
import dev.openrune.tools.PackServerConfig
import dev.openrune.tools.ProjectGamevalNames
import dev.openrune.tools.SeqDumper
import dev.openrune.tools.ShortestPathTransports
import dev.openrune.tools.SlayerTargetMonsterLoader
import dev.openrune.tools.VarbitVarpRangeCheck
import dev.openrune.types.SlayerNpcData
import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import kotlin.system.exitProcess

private val logger = InlineLogger()

private val projectRoot = File("..")

fun getCacheLocation(): String = File("../.data/", "cache/LIVE").path

fun getServerCacheLocation(): String = File("../.data/", "cache/SERVER").path

fun getCs2Location(): File = DirectoryConstants.CS2_PATH.toFile()

val revision: Triple<Int, Int, String> = readRevision()

fun main(args: Array<String>) {
    if (args.isEmpty()) {
        println("Usage: <buildType>")
        exitProcess(1)
    }

    val command = args.first().uppercase()

    if (command == "CLEAN_CS2") {
        withBuildLock { DirectoryConstants.cleanCs2() }
        return
    }

    if (command == "DUMP_SEQS") {
        GameValProvider.load("../")
        SeqDumper.dump(
            Cache.load(File(getServerCacheLocation()).toPath()),
            args.drop(1).flatMap { it.split(',') }.map(String::trim).filter(String::isNotEmpty),
        )
        return
    }

    if (command == "DUMP_LOCS") {
        GameValProvider.load("../")
        LocSpawnDumper.dump(
            Cache.load(File(getCacheLocation()).toPath()),
            Cache.load(File(getServerCacheLocation()).toPath()),
            revision.first,
            args.drop(1).flatMap { it.split(',') }.map(String::trim).filter(String::isNotEmpty),
        )
        return
    }

    if (command == "EXPORT_BASE_GAMEVALS") {
        exportBaseGamevals()
        return
    }

    if (command == "DOWNLOAD_TRANSPORTS") {
        downloadTransports(args.getOrNull(1)?.let(::File))
        return
    }

    if (command == "CHECK_GAMEVALS") {
        checkGamevals(args)
        return
    }

    if (command == "CHECK_DBTABLES") {
        checkDbTables()
        return
    }

    if (command == "CHECK_DBTABLE_FORMAT") {
        checkDbTableFormat(args.drop(1))
        return
    }

    if (command == "FREE_GAMEVALS") {
        FreeGamevals.report(
            provider = GameValProvider.loadIsolated("../"),
            cache = Cache.load(File(getCacheLocation()).toPath()),
            table = args[1],
            count = args[2].toInt(),
            consecutive = "--consecutive" in args,
        )
        return
    }

    val type = TaskType.valueOf(command)
    registerCacheLiterals()
    withBuildLock { downloadRev(type) }
}

private fun checkDbTableFormat(args: List<String>) {
    registerCacheLiterals()
    GameValProvider.load("../")
    val reportDir = File("build/reports/dbtable-format")
    val base = args.firstOrNull { !it.startsWith("--") } ?: "origin/main"
    val status = dev.openrune.tools.DbTableFormatCheck.run(projectRoot.canonicalFile, reportDir, base)
    if (status != 0) exitProcess(status)
}

private fun checkDbTables() {
    registerCacheLiterals()
    GameValProvider.load("../")
    val packs = PluginPacks.discover(projectRoot)
    val cacheFile = File(getCacheLocation())
    val cache = if (cacheFile.exists()) Cache.load(cacheFile.toPath()) else null
    try {
        bindDbResolveContext(cache, revision.first, loadSlayerData())
        val diagnostics = DbTableToml.validateDirectories(packs.dbTableDirectories())
        diagnostics.forEach { println(it) }
        val errors = diagnostics.count { it.severity == dev.openrune.definition.diagnostics.DiagnosticSeverity.ERROR }
        println("Checked db tables: $errors error${if (errors == 1) "" else "s"}, ${diagnostics.size - errors} warning${if (diagnostics.size - errors == 1) "" else "s"}")
        if (errors > 0) exitProcess(1)
    } finally {
        cache?.close()
    }
}

private fun checkGamevals(args: Array<String>) {
    val snapshot = args.firstOrNull { it.startsWith("--snapshot-dir=") }
        ?.substringAfter('=')?.let(::File)
    val provider = loadGamevalProvider(snapshot)
    val generated =
        if (snapshot == null) {
            emptySet()
        } else {
            registerCacheLiterals()
            ConstantProvider.load(provider)
            val packs = PluginPacks.discover(projectRoot)
            val tables = tablesToPack(cache = null)
            ProjectGamevalNames.collect(provider, packs.active, tables)
        }
    val result =
        GamevalChecker.check(
            root = projectRoot.canonicalFile,
            provider = provider,
            reportFile = File("build/reports/gamevals/gameval-report.txt"),
            generated = generated,
        )
    if ("--fail" in args && (result.missing.isNotEmpty() || result.unassigned.isNotEmpty())) {
        exitProcess(1)
    }
}

private fun registerCacheLiterals() {
    CacheVarLiteral.registerExternal(253, '[', name = "PROJANIM")
    CacheVarLiteral.registerExternal(254, ']', name = "VARBIT")
    registerDbTableSupport()
}

private fun revisionLabel(): String =
    if (revision.second < 0) "${revision.first}" else "${revision.first}.${revision.second}"

private fun exportBaseGamevals() {
    val output = File("build/reports/base-gamevals")
    val work = File("build/base-gamevals-cache")
    val live = File(work, "LIVE")
    downloadOsrsCache(live, File(work, "SERVER"))
    GamevalDumper.dumpGamevals(Cache.load(live.toPath()), revision.first, output)
    GameValMaxIdManifest.writeTo(
        File(output, "max-ids.toml"),
        GameValMaxIdManifest.readMaxIdsFromDats(output),
        revision.first,
    )
    File(output, "revision.txt").writeText("${revisionLabel()}\n")
}

private fun withBuildLock(block: () -> Unit) {
    val lockFile = Path.of(System.getProperty("java.io.tmpdir"), "openrune-buildcache.lock")
    // Leave the file in place so waiting and newly started processes lock the same file.
    FileChannel.open(lockFile, CREATE, WRITE, NOFOLLOW_LINKS).use { channel ->
        val lock =
            channel.tryLock()
                ?: run {
                    logger.info { "Another cache build is running; waiting for it to finish..." }
                    channel.lock()
                }
        lock.use { block() }
    }
}

fun downloadRev(type: TaskType) {
    logger.info { "Using Revision: $revision" }

    if (type == TaskType.FRESH_INSTALL) {
        freshInstall()
        buildCache(TaskType.BUILD, force = true)
        return
    }

    buildCache(type)
}

@Suppress("DEPRECATION")
private fun downloadOsrsCache(live: File, server: File) {
    val rev = revision
    Builder(
        type = TaskType.FRESH_INSTALL,
        cacheLocation = live,
        serverCacheLocation = server,
    )
        .revision(rev.first)
        .subRevision(rev.second)
        .removeXteas(false)
        .environment(CacheEnvironment.valueOf(rev.third))
        .build()
        .initialize()
}

private fun freshInstall() {
    downloadOsrsCache(File(getCacheLocation()), File(getServerCacheLocation()))
    File(getServerCacheLocation(), "xteas.json").delete()

    IncrementalSession.clearState(File(getCacheLocation()), incrementalStateFile(TaskType.BUILD))
    IncrementalSession.clearState(
        File(getServerCacheLocation()),
        incrementalStateFile(TaskType.SERVER_CACHE_BUILD),
    )

    logger.info { "Dumping gamevals from the fresh cache" }
    GamevalDumper.dumpGamevals(Cache.load(File(getCacheLocation()).toPath()), revision.first)
}

private fun downloadTransports(snapshot: File? = null) {
    val target = projectRoot.resolve("content/travel/map-transports/src/main/resources/transports")
    ShortestPathTransports.download(target, File("build/reports/transports"), loadGamevalProvider(snapshot))
}

private fun loadGamevalProvider(snapshot: File?): GameValProvider {
    if (snapshot == null) return GameValProvider.loadIsolated("../")
    require(File(snapshot, "revision.txt").readText().trim() == revisionLabel()) {
        "Gameval snapshot revision does not match ${revisionLabel()}"
    }
    require(
        File(snapshot, "gamevals.dat").isFile &&
            File(snapshot, GeneratedGameVals.FILE_NAME).isFile,
    ) { "Incomplete gameval snapshot: $snapshot" }
    return GameValProvider.loadIsolated("../", snapshot)
}

fun buildCache(type: TaskType, force: Boolean = false) {
    // RuneLite drops its script overlays (bank tags, chat) when Jagex's bytes change.
    PackCs2.rewriteAllLibraries = false
    registerCacheLiterals()
    GameValProvider.load("../")

    val packs = PluginPacks.discover(projectRoot)
    packs.validate()

    // One open for the whole live build: the reads before packing and the pack itself share it.
    val library = if (type == TaskType.BUILD) {
        CacheLibrary(File(getCacheLocation()).absolutePath, clearDataAfterUpdate = true)
    } else {
        null
    }
    try {
        val live = if (library == null) null else CacheDelegate(library)
        if (type == TaskType.BUILD) {
            assignPlaceholderGamevals(packs, live!!)
        }

        VarbitVarpRangeCheck.validate(listOf(File("../.data/raw-cache")) + packs.configDirectories())

        val cs2Overrides = packs.cs2Overrides(
            DirectoryConstants.CS2_PATH.toFile(),
            ConstantProvider.getCurrentProviders().filterIsInstance<GameValProvider>().firstOrNull(),
        )

        bindDbResolveContext(live, revision.first, loadSlayerData())
        val packTasks = packs.buildPackTasks(
            if (live != null) tablesToPack(live) else tablesToPack(),
            cs2Overrides,
        )
        newCacheTool(type, packTasks, library).initialize()

        if (type == TaskType.BUILD) {
            buildServerCache(packTasks, packs)
        }
    } finally {
        library?.close()
    }

    finalizeServerCache(force)
}

/**
 * The cache tool assigns `-1` gamevals too, but only once it is built. The db tables and CS2 symbols
 * handed to it resolve their ids before that and would be packed as -1.
 */
private fun assignPlaceholderGamevals(packs: PluginPacks, cache: Cache) {
    val provider = ConstantProvider.loadedProviders().filterIsInstance<GameValProvider>().first()
    if (provider.unassignedGameVals().isEmpty()) return

    val settings = AutoCertSettings(listOf(File("../.data/raw-cache/")) + packs.configDirectories())
    val candidates = CertCandidateScanner(settings).scan(cache, revision.first)

    GameValAssigner.assign(candidates, settings).assigned
        .filterNot { it.generated }
        .forEach { logger.info { "Assigned ${it.table}.${it.key} = ${it.id}" } }
}

private fun buildServerCache(packTasks: List<CacheTask>, packs: PluginPacks) {
    val serverTasks = packTasks.filterNot {
        it is PackCs2 || it is UnpackDefaultCs2 || it is PackIfType ||
            it is PackModels || it is PackSprites || it is PackWorldMap
    }
    val serverOnly = listOf(
        PackServerConfig(
            revision.first,
            File("../.data/raw-cache/server"),
            extraDirectories = packs.configDirectories(),
        ),
        MapPackers(),
    )

    newCacheTool(TaskType.SERVER_CACHE_BUILD, serverOnly + serverTasks).initialize()
}

private fun finalizeServerCache(force: Boolean = false) {
    val cache = Cache.load(File(getServerCacheLocation()).toPath())
    GamevalDumper.dumpCols(cache, revision.first)
    GamevalDumper.dumpComponents(cache, revision.first)

    val tableTypes =
        GameValHandler.readGameVal(GameValGroupTypes.TABLETYPES, cache = cache, revision.first)

    val rows = mutableMapOf<Int, DBRowType>()
    OsrsCacheProvider.DBRowDecoder().load(cache, rows)

    val enums = mutableMapOf<Int, EnumType>()
    OsrsCacheProvider.EnumDecoder().load(cache, enums)

    val dbTables = mutableMapOf<Int, DBTableType>()
    OsrsCacheProvider.DBTableDecoder().load(cache, dbTables)

    startGeneration(tableTypes, rows, enums, dbTables, force)
    startEnumGeneration(enums, force)
}

fun tablesToPack(): List<DBTable> {
    val cache = Cache.load(File(getCacheLocation()).toPath())
    return try {
        tablesToPack(cache)
    } finally {
        cache.close()
    }
}

fun tablesToPack(cache: Cache?): List<DBTable> {
    bindDbResolveContext(cache, revision.first, loadSlayerData())
    return emptyList()
}

private fun loadSlayerData(): Map<Int, SlayerNpcData> =
    SlayerTargetMonsterLoader.loadNpcSlayerData(
        File("../.data/raw-cache/server/slayer"),
        tomlMapper { rsconfig { enableConstantProvider() } },
    )

private fun newCacheTool(type: TaskType, packTasks: List<CacheTask>, library: CacheLibrary? = null): CacheTool {
    val rev = revision.first
    val subRev = revision.second
    return cacheTool {
        taskType = type
        revision(rev)
        subRevision(subRev)
        cache(getCacheLocation())
        serverCache(getServerCacheLocation())
        autoCert = type == TaskType.BUILD

        if (type == TaskType.SERVER_CACHE_BUILD) {
            serverEmptyIndices = MinifyServerCache.STRIPPED_INDICES
        }

        incremental = true
        incrementalDatabase(incrementalStateFile(type).path)

        verification =
            if (type == TaskType.SERVER_CACHE_BUILD) CacheVerification.OUTPUT_CRC
            else CacheVerification.FINGERPRINT

        progress = CombinedProgress()
        this.library = library

        tasks { packTasks.forEach { +it } }
    }
}

private fun incrementalStateFile(type: TaskType): File {
    val name = if (type == TaskType.SERVER_CACHE_BUILD) "incremental_server" else "incremental_live"
    return File("../.data/cache", name)
}

fun readRevision(): Triple<Int, Int, String> {
    val file =
        listOf("../game.yml", "../game.example.yml").map(::File).firstOrNull { it.exists() }
            ?: error("No game.yml or game.example.yml found")

    val lines = file.readLines()
    val revisionLine =
        lines.firstOrNull { it.trimStart().startsWith("revision:") }
            ?: error("No revision line found in ${file.name}")

    val revisionStr = revisionLine.substringAfter("revision:").trim()
    val match =
        Regex("""^(\d+)(?:\.(\d+))?$""").matchEntire(revisionStr)
            ?: error("Invalid revision format: '$revisionStr'")

    val major = match.groupValues[1].toInt()
    val minor = match.groupValues.getOrNull(2)?.toIntOrNull() ?: -1

    val envLine = lines.firstOrNull { it.trimStart().startsWith("environment:") }
    val environment =
        envLine?.substringAfter("environment:")?.trim()?.removeSurrounding("\"")?.ifBlank { "live" }
            ?: "live"

    return Triple(major, minor, environment.uppercase())
}
