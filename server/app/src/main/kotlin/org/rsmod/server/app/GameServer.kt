package org.rsmod.server.app

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.michaelbull.logging.InlineLogger
import com.google.inject.AbstractModule
import com.google.inject.Guice
import com.google.inject.Injector
import com.google.inject.util.Modules
import dev.openrune.DirectoryConstants
import dev.openrune.ServerCacheManager
import dev.openrune.filesystem.Cache
import dev.openrune.map.GameMapDecoder
import dev.openrune.map.GameMapSpawnSink
import dev.openrune.map.MapSingletons
import dev.openrune.map.npc.MapNpcDefinition
import dev.openrune.map.obj.MapObjDefinition
import java.nio.file.Path
import java.text.DecimalFormat
import kotlin.io.path.Path
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.system.exitProcess
import kotlin.time.Duration
import kotlin.time.TimeSource
import kotlin.time.measureTimedValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.rsmod.api.game.process.PluginScriptBootGate
import org.rsmod.api.net.rsprot.NetworkFactory
import org.rsmod.api.realm.Realm
import org.rsmod.api.repo.EntityDelayedProcess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.WorldTypeScriptContext
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.game.entity.Npc
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.obj.Obj
import org.rsmod.game.obj.ObjEntity
import org.rsmod.game.obj.ObjScope
import org.rsmod.game.world.WorldType
import org.rsmod.game.world.WorldTypeGate
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.loader.ExternalPluginLoader
import org.rsmod.plugin.module.PluginModule
import org.rsmod.plugin.scan.PluginClasspathScan
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.server.install.GameNetworkRsaGenerator
import org.rsmod.server.install.GameServerLogbackCopy
import org.rsmod.server.shared.loader.PluginModuleLoader
import org.rsmod.server.shared.loader.PluginScriptLoader
import org.rsmod.server.shared.loader.reportSlowPlugins

fun main(args: Array<String>) {
    tuneRsprotMemory()
    GameServer().main(args)
}

private fun tuneRsprotMemory() {
    setPropertyIfAbsent("net.rsprot.protocol.internal.spotanimListCapacity", "16")
}

private fun setPropertyIfAbsent(key: String, value: String) {
    if (System.getProperty(key) == null) {
        System.setProperty(key, value)
    }
}

class GameServer(private val skipTypeVerificationOverride: Boolean? = null) :
    CliktCommand(name = "server") {
    private val logger = InlineLogger()

    private val vanillaCacheDir: Path
        get() = DirectoryConstants.CACHE_PATH.resolve("LIVE")

    private val gameConfig: Path
        get() = Path("game.yml")

    private val gameCacheDir: Path
        get() = DirectoryConstants.CACHE_PATH.resolve("SERVER")

    private val rsaKey: Path
        get() = DirectoryConstants.DATA_PATH.resolve("game.key")

    private val skipTypeVerificationOption: Boolean by
        option(
                "--skip-type-verification",
                help = "Skip identity hash verification for cache type resolver.",
            )
            .flag(default = false)

    private lateinit var serverConfig: ServerConfig

    // When the app is run in integration tests, the GameServer is constructed directly and Clikt
    // args are not parsed. In that case, we fall back to the explicit override to avoid accessing
    // the uninitialized `skipTypeVerificationOption` delegate.
    private val skipTypeVerification: Boolean
        get() = skipTypeVerificationOverride ?: skipTypeVerificationOption

    override fun run() {
        val bootMark = TimeSource.Monotonic.markNow()
        ensureProperInstallation()
        startApplication(bootMark)
        exitProcess(0)
    }

    private fun startApplication(bootMark: TimeSource.Monotonic.ValueTimeMark) {
        val phases = LinkedHashMap<String, Duration>()
        try {
            val pluginModules = timedPhase(phases, "plugin-modules") { loadModules() }
            val injector =
                timedPhase(phases, "guice") {
                    Guice.createInjector(
                        Modules.combine(GameServerModule, *pluginModules.toTypedArray()),
                    )
                }
            prepareGame(injector, phases)
            startupGame(injector, phases, bootMark)
        } catch (_: ServerRestartException) {}
    }

    fun createInjector(): Injector {
        val pluginModules = loadModules()
        val modules = Modules.combine(GameServerModule, *pluginModules.toTypedArray())
        return Guice.createInjector(modules)
    }

    fun prepareGame(injector: Injector) {
        prepareGame(injector, phases = null)
    }

    private fun prepareGame(injector: Injector, phases: MutableMap<String, Duration>?) {
        serverConfig = timedPhase(phases, "config") { loadConfig(injector) }
        val or2cache =
            timedPhase(phases, "cache") { ServerCacheManager.init(serverConfig.revision) }
        timedPhase(phases, "map") { loadMap(or2cache, injector) }
        if (phases == null) {
            loadScripts(injector)
        }
    }

    private fun loadModules(): Collection<AbstractModule> {
        logger.info { "Loading plugin modules..." }
        return PluginModuleLoader.load(PluginModule::class.java) +
            ExternalPluginLoader.loadModulesAtBoot()
    }

    private fun loadMap(or2cache: Cache, injector: Injector) {
        logger.info { "Loading game map and collision flags..." }
        val npcRepo = injector.getInstance(NpcRepository::class.java)
        val objRepo = injector.getInstance(ObjRepository::class.java)

        val sink =
            object : GameMapSpawnSink {
                override fun onNpcSpawn(def: MapNpcDefinition, coords: CoordGrid) {
                    val type = ServerCacheManager.getNpc(def.id) ?: return
                    val npc = Npc(type, coords)
                    def.facing?.let { npc.respawnDir = it }
                    npcRepo.addDelayed(npc, spawnDelay = 0, duration = Int.MAX_VALUE)
                }

                override fun onObjSpawn(def: MapObjDefinition, coords: CoordGrid) {
                    val type =
                        ServerCacheManager.getItem(def.id)
                            ?: error("Invalid obj type: $def ($coords)")
                    val entity =
                        ObjEntity(type.id, count = def.count, scope = ObjScope.Perm.id)
                    val obj =
                        Obj(
                            coords,
                            entity,
                            creationCycle = 0,
                            receiverId = Obj.NULL_OBSERVER_ID,
                        )
                    objRepo.addDelayed(obj, spawnDelay = 0, duration = Int.MAX_VALUE)
                }
            }

        GameMapDecoder.decodeAll(sink, or2cache)

        val sharedZones = MapSingletons.collision.shareEmptyZones()

        val locZoneStorage = injector.getInstance(LocZoneStorage::class.java)
        logger.info {
            "Loaded ${DecimalFormat().format(locZoneStorage.mapZoneCount())} static zones and " +
                "${DecimalFormat().format(locZoneStorage.mapLocCount())} locs."
        }
        logger.debug {
            "Collapsed ${DecimalFormat().format(sharedZones)} all-zero collision zones."
        }
    }

    private fun loadConfig(injector: Injector): ServerConfig {
        val config = injector.getInstance(ServerConfig::class.java)
        logger.info {
            "Loaded server config: ${config.name} (world ${config.world}, ${config.environment})"
        }
        logger.debug { "Server config: $config" }
        return config
    }

    private fun loadScripts(injector: Injector) {
        logger.info { "Loading plugin scripts..." }
        val scriptLoader = injector.getInstance(PluginScriptLoader::class.java)
        val scripts =
            scriptLoader.load(PluginScript::class.java, injector) +
                ExternalPluginLoader.loadScriptsAtBoot(injector)
        val scriptContext = injector.getInstance(ScriptContext::class.java)
        val served = WorldType.supportedFrom(serverConfig.worldTypes)

        // Applies to plugins reloaded at runtime too, not just this boot pass.
        ExternalPluginLoader.scriptContextResolver = { script, context ->
            resolveScriptContext(script, context, served)
        }

        val timings = mutableListOf<Pair<String, Duration>>()
        var skipped = 0
        for (script in scripts) {
            val context = resolveScriptContext(script, scriptContext, served)
            if (context == null) {
                skipped++
                logger.debug {
                    "Skipped ${script::class.java.name}: world types not served by this world " +
                        "(${script.worldTypes.joinToString { it.key }})"
                }
                continue
            }
            val (_, duration) = measureTimedValue { startupPluginScript(script, context) }
            timings += script::class.java.name to duration
        }
        if (skipped > 0) {
            logger.info { "Skipped $skipped plugin script(s) scoped to other world types." }
        }
        logger.debug {
            val slowest =
                timings.sortedByDescending { it.second }.take(10).joinToString { (name, dur) ->
                    "$name=$dur"
                }
            "Slowest script startup() calls: $slowest"
        }
        reportSlowPlugins(logger, timings, "script startup()")
        logger.debug {
            val total = timings.sumOf { it.second.inWholeMilliseconds }
            "Script startup() total: ${total}ms across ${timings.size} script(s)"
        }
        // Queued here rather than in loadMap so these spawns go through the same delayed flush as
        // the cache's map spawns, and so onNpcSpawn handlers already exist.
        val spawnMark = TimeSource.Monotonic.markNow()
        injector.getInstance(WorldTypeNpcSpawns::class.java).spawnAll(served.map { it.key })
        val worldTypeSpawns = spawnMark.elapsedNow()

        // Map spawns are queued via addDelayed during loadMap so onNpcSpawn handlers exist
        // first. Flush them here before opening login so players never see entities pop in.
        logger.debug { "Spawning map entities..." }
        val flushMark = TimeSource.Monotonic.markNow()
        injector.getInstance(EntityDelayedProcess::class.java).flush()
        logger.debug {
            "Entity spawning: world-type-spawns=$worldTypeSpawns, map-flush=${flushMark.elapsedNow()}"
        }
        injector.getInstance(PluginScriptBootGate::class.java).markReady()
        val started = scripts.size - skipped
        logger.info { "Loaded $started script${if (started == 1) "" else "s"}." }
        PluginClasspathScan.release()
    }

    private fun startupGame(
        injector: Injector,
        phases: MutableMap<String, Duration>,
        bootMark: TimeSource.Monotonic.ValueTimeMark,
    ) {
        logger.info { "Loading server bootstrap..." }
        lateinit var bootstrap: GameBootstrap
        timedPhase(phases, "bootstrap-get") {
            bootstrap = injector.getInstance(GameBootstrap::class.java)
        }

        lateinit var shutdownHook: Thread
        runBlocking {
            val scriptsDeferred = async(Dispatchers.Default) {
                timedPhase(phases, "scripts") { loadScripts(injector) }
            }
            timedPhase(phases, "services-start") {
                shutdownHook = bootstrap.startupUntilReady()
            }
            scriptsDeferred.await()
        }

        val total = bootMark.elapsedNow()
        logger.info { readySummary(injector, total) }
        logger.debug {
            val breakdown = phases.entries.joinToString { (name, duration) -> "$name=$duration" }
            "Boot phases: $breakdown"
        }

        if (PluginClasspathScan.release()) {
            logger.debug { "Released boot classpath scan." }
        }

        bootstrap.awaitShutdown(shutdownHook)
    }

    /**
     * The single line replacing rsprot's bind/revision/client-type trio and the realm config line.
     * [Realm.config] is populated by a startup service, so a world that somehow reaches here without
     * one still reports everything else.
     */
    private fun readySummary(injector: Injector, bootDuration: Duration): String {
        val network = injector.getInstance(NetworkFactory::class.java)
        val realm = injector.getInstance(Realm::class.java)
        val clients =
            network.supportedClientTypes.joinToString {
                it.name.lowercase().replaceFirstChar(Char::uppercase)
            }
        val devMode = runCatching { realm.config.devMode }.getOrNull()
        return "Server ready in $bootDuration | world ${serverConfig.world} | " +
            "revision ${serverConfig.revision} | port ${network.ports.joinToString()} | " +
            "clients: $clients | dev mode: ${devMode ?: "unknown"}"
    }

    /** The context [script] registers through, or `null` if this world serves none of its modes. */
    private fun resolveScriptContext(
        script: PluginScript,
        context: ScriptContext,
        served: Collection<WorldType>,
    ): ScriptContext? {
        if (!WorldTypeGate.servedBy(served, script.worldTypes)) {
            return null
        }
        return WorldTypeScriptContext.forScript(script, context)
    }

    private fun startupPluginScript(script: PluginScript, context: ScriptContext) {
        with(script) { context.startup() }
    }

    private inline fun <T> timedPhase(
        phases: MutableMap<String, Duration>?,
        name: String,
        block: () -> T,
    ): T {
        val (result, duration) = measureTimedValue(block)
        phases?.put(name, duration)
        return result
    }

    /**
     * Checks if all configurations required to run the server properly are in place. If not, the
     * appropriate installation tasks are run before resuming the normal game app boot-up.
     */
    private fun ensureProperInstallation() {
        val gameCacheDirExists = gameCacheDir.isDirectory()
        val vanillaCacheDirExists = vanillaCacheDir.isDirectory()
        val validRsaKey = rsaKey.isRegularFile()

        if (!vanillaCacheDirExists || !gameCacheDirExists || !gameConfig.exists()) {
            error("Please run the install task first: gradlew install")
        }

        if (!validRsaKey) {
            GameServerLogbackCopy().main(emptyArray())
            GameNetworkRsaGenerator().main(emptyArray())
            return
        }
    }

    /**
     * Thrown to immediately abort the current server startup process when a cache update requires a
     * server restart.
     *
     * After performing the necessary cache update and calling `startApplication` to restart the
     * server, this exception is thrown to ensure that no further initialization occurs in the
     * current execution context. It is caught at the top level and safely ignored.
     */
    private class ServerRestartException : Exception()
}
