package org.rsmod.tools.mcp

import java.nio.file.Files
import java.nio.file.Path

object RepoPaths {
    fun resolveRoot(): Path {
        val logDir = System.getenv("LOG_DIR")?.takeIf { it.isNotBlank() }
        if (logDir != null) {
            val parent = Path.of(logDir).toAbsolutePath().normalize().parent
            if (parent != null && looksLikeRoot(parent)) {
                return parent
            }
        }

        val envRoot = System.getenv("RSPS_ROOT")?.takeIf { it.isNotBlank() }
        if (envRoot != null) {
            val envPath = Path.of(envRoot).toAbsolutePath().normalize()
            if (looksLikeRoot(envPath)) {
                return envPath
            }
        }

        var cursor: Path? = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize()
        while (cursor != null) {
            if (looksLikeRoot(cursor)) {
                return cursor
            }
            cursor = cursor.parent
        }

        throw IllegalStateException(
            "Unable to locate the repository root. Set RSPS_ROOT to the OpenRune-Server folder.",
        )
    }

    fun revision(root: Path = resolveRoot()): Int {
        val gameFile =
            listOf(root.resolve("game.yml"), root.resolve("game.example.yml"))
                .firstOrNull { Files.isRegularFile(it) }
                ?: error("No game.yml or game.example.yml found under $root")
        val revisionLine =
            Files.readAllLines(gameFile).firstOrNull { it.trimStart().startsWith("revision:") }
                ?: error("No revision line found in ${gameFile.fileName}")
        val raw = revisionLine.substringAfter("revision:").trim().trim('"')
        val major = raw.substringBefore('.').trim()
        return major.toIntOrNull() ?: error("Invalid revision format in ${gameFile.fileName}: '$raw'")
    }

    fun appDataDir(): Path {
        System.getenv("OSRS_MCP_DATA_DIR")?.takeIf { it.isNotBlank() }?.let {
            return Path.of(it).toAbsolutePath().normalize()
        }
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val home = Path.of(System.getProperty("user.home"))
        val base =
            when {
                os.contains("win") ->
                    System.getenv("LOCALAPPDATA")?.let { Path.of(it) } ?: home.resolve("AppData/Local")
                os.contains("mac") -> home.resolve("Library/Application Support")
                else ->
                    System.getenv("XDG_DATA_HOME")?.let { Path.of(it) }
                        ?: home.resolve(".local/share")
            }
        return base.resolve("OpenRune").resolve("osrs-mcp")
    }

    fun downloadRecordingsRequested(root: Path = resolveRoot()): Boolean {
        val env = System.getenv("OSRS_MCP_DOWNLOAD_RECORDINGS")
        if (env.equals("true", ignoreCase = true) || env == "1") {
            return true
        }
        val gameFile = root.resolve("game.yml").takeIf { Files.isRegularFile(it) } ?: return false
        return Files.readAllLines(gameFile).any {
            val trimmed = it.trimStart()
            trimmed.startsWith("download-recordings:") &&
                trimmed.substringAfter(':').trim().equals("true", ignoreCase = true)
        }
    }

    fun offline(): Boolean {
        val v = System.getenv("OSRS_MCP_OFFLINE") ?: return false
        return v.equals("true", ignoreCase = true) || v == "1"
    }

    private fun looksLikeRoot(path: Path): Boolean =
        Files.isRegularFile(path.resolve("game.yml")) ||
            Files.isRegularFile(path.resolve("game.example.yml")) ||
            Files.isDirectory(path.resolve(".data"))
}
