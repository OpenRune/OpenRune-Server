package org.rsmod.tools.mcp.recordings

import java.io.File
import java.io.IOException
import java.net.URLClassLoader
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.FileTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPOutputStream
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull

internal sealed interface Transcription {
    data class Ready(val file: Path, val version: String) : Transcription

    data class Failed(val reason: String) : Transcription
}

/**
 * Decodes a `recording.bin` with the transcriber of the installed RSProx, in a process of its own.
 * The text is kept per RSProx version, as a new version can print packets differently.
 */
internal class RsproxTranscriber(
    dataDir: Path,
    private val repository: Path =
        Path.of(System.getProperty("user.home"), ".rsprox", "launcher", "repository"),
) {
    private val transcripts = dataDir.resolve("transcripts")
    private val home = dataDir.resolve("transcriber")
    private val config = home.resolve(".rsprox")
    private val work = config.resolve("binary")

    /** Recordings RSProx gave up on, by transcript, until their file changes. */
    private val undecodable = ConcurrentHashMap<Path, FileTime>()

    @Volatile private var lastHang: TimeSource.Monotonic.ValueTimeMark? = null

    fun version(): String? = RsproxInstall.find(repository)?.version

    suspend fun transcribe(id: String, bin: Path): Transcription {
        val rsprox =
            RsproxInstall.find(repository) ?: return Transcription.Failed("RSProx is not installed")
        val transcript = transcripts.resolve(rsprox.version).resolve("$id.txt.gz")
        if (!Files.isRegularFile(transcript)) {
            if (lastHang?.let { it.elapsedNow() < HANG_PAUSE } == true) {
                return Transcription.Failed("decoding hung less than $HANG_PAUSE ago")
            }
            if (undecodable[transcript] == Files.getLastModifiedTime(bin)) {
                return Transcription.Failed("RSProx ${rsprox.version} could not decode it before")
            }
            val failure = decode(rsprox, id, bin, transcript)
            if (failure != null) {
                return Transcription.Failed(failure)
            }
        }
        return Transcription.Ready(transcript, rsprox.version)
    }

    /** Returns why it failed, or null once [transcript] is there. */
    private suspend fun decode(
        rsprox: RsproxInstall,
        id: String,
        bin: Path,
        transcript: Path,
    ): String? {
        Files.createDirectories(work)
        val lockFile = home.resolve("lock")
        FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE).use {
            val lock =
                withTimeoutOrNull(LOCK_TIMEOUT) { awaitLock(it) }
                    ?: return "another MCP server is still decoding"
            return lock.use {
                if (Files.isRegularFile(transcript)) {
                    null
                } else {
                    try {
                        runInterruptible(Dispatchers.IO) { run(rsprox, id, bin, transcript) }
                    } catch (e: IOException) {
                        "decoding failed, $e"
                    } catch (e: ReflectiveOperationException) {
                        "RSProx ${rsprox.version} is not supported, $e"
                    }
                }
            }
        }
    }

    private suspend fun awaitLock(channel: FileChannel): FileLock {
        while (true) {
            val lock =
                try {
                    channel.tryLock()
                } catch (_: OverlappingFileLockException) {
                    null
                }
            if (lock != null) {
                return lock
            }
            delay(LOCK_RETRY)
        }
    }

    private fun run(rsprox: RsproxInstall, id: String, bin: Path, transcript: Path): String? {
        val name = "$id-${ProcessHandle.current().pid()}"
        val input = work.resolve("$name.bin")
        val output = work.resolve("$name.txt")
        val log = home.resolve("transcriber.log")
        deleteLeftovers()
        try {
            writeConfig(rsprox)
            Files.copy(bin, input)
            // Not `+`, which would add the path name by name.
            val classpath = rsprox.jars.plusElement(TranscriberProcess.classpath())
            val command =
                listOf(
                    javaExecutable(),
                    "-Xmx1g",
                    "-Duser.home=$home",
                    "-cp",
                    classpath.joinToString(File.pathSeparator),
                    TranscriberProcess::class.java.name,
                    ProcessHandle.current().pid().toString(),
                    name,
                )
            val process =
                ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(log.toFile())
                    .start()
            if (!process.finishes()) {
                lastHang = TimeSource.Monotonic.markNow()
                return "decoding took longer than $DECODE_TIMEOUT"
            }
            if (process.exitValue() != 0 || !Files.isRegularFile(output)) {
                undecodable[transcript] = Files.getLastModifiedTime(bin)
                return "RSProx ${rsprox.version} could not decode it, see $log"
            }
            compress(output, transcript)
            return null
        } finally {
            deleteLeftovers()
        }
    }

    private fun Process.finishes(): Boolean {
        try {
            return waitFor(DECODE_TIMEOUT.inWholeSeconds, TimeUnit.SECONDS)
        } finally {
            if (isAlive) {
                destroyForcibly().waitFor(5, TimeUnit.SECONDS)
            }
        }
    }

    private fun compress(output: Path, transcript: Path) {
        Files.createDirectories(transcript.parent)
        val temp = Files.createTempFile(transcript.parent, transcript.fileName.toString(), ".tmp")
        try {
            GZIPOutputStream(Files.newOutputStream(temp)).use { Files.copy(output, it) }
            moveInto(transcript, temp)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    /** RSProx hides many packets by default, and an absent varp would read as an unchanged one. */
    private fun writeConfig(rsprox: RsproxInstall) {
        val filters =
            URLClassLoader(rsprox.jars.map { it.toUri().toURL() }.toTypedArray()).use { loader ->
                val filter = Class.forName(FILTER_CLASS, false, loader)
                filter.fields.filter { it.isEnumConstant }.map { "${it.name}=true" }
            }
        writeConfig("filters", filters)
        writeConfig(
            "settings",
            listOf(
                "HIDE_UNNECESSARY_VARPS=false",
                "HIDE_SAME_VALUE_VARPS=false",
                "PLAYER_INFO_LOCAL_PLAYER_ONLY=false",
            ),
        )
    }

    private fun writeConfig(kind: String, options: List<String>) {
        val header = listOf("version=0", "creationtime=1", "name=osrs-mcp", "active=true")
        val dir = Files.createDirectories(config.resolve(kind))
        Files.write(dir.resolve("osrs-mcp.txt"), header + options)
    }

    /** Only called with the lock held, so what is here belongs to a server that was killed. */
    private fun deleteLeftovers() {
        Files.list(work).use { files ->
            files.forEach { file -> runCatching { Files.deleteIfExists(file) } }
        }
    }

    private fun javaExecutable(): String {
        val bin = Path.of(System.getProperty("java.home"), "bin")
        val windows = bin.resolve("java.exe")
        return (if (Files.isRegularFile(windows)) windows else bin.resolve("java")).toString()
    }

    private companion object {
        private const val FILTER_CLASS = "net.rsprox.shared.filters.PropertyFilter"
        private val DECODE_TIMEOUT = 60.seconds

        /** Keeps a transcriber that always hangs from holding up every call. */
        private val HANG_PAUSE = 10.minutes
        private val LOCK_TIMEOUT = 30.seconds
        private val LOCK_RETRY = 250.milliseconds
    }
}
