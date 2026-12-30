import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Duration
import java.util.zip.ZipFile
import org.gradle.api.logging.Logger

plugins {
    alias(libs.plugins.manes.versions)
    alias(libs.plugins.gradle.download)
    id("kotlin-conventions")
}

allprojects {
    group = "org.rsmod"
    version = "0.0.1"
}

dependencies {
    implementation(projects.server.install)
}

tasks.register("run") {
    group = "application"
    description = "Runs the RS Mod game server"

    dependsOn(":server:app:run")
}

tasks.register("configureOsrsMcp") {
    group = "MCP"
    description =
        "Alias for :tools:osrs-mcp:configureOsrsMcp (interactive menu if -Pclient omitted; same -PdebugMcp / -PdryRun)"
    dependsOn(":tools:osrs-mcp:configureOsrsMcp")
}

tasks.register("updateOsrsMcp") {
    group = "MCP"
    description =
        "Alias for :tools:osrs-mcp:updateOsrsMcp (rebuild install layout + refresh MCP client configs)."
    dependsOn(":tools:osrs-mcp:updateOsrsMcp")
}

tasks.register("removeOsrsMcp") {
    group = "MCP"
    description =
        "Alias for :tools:osrs-mcp:removeOsrsMcp (strip MCP entries, optional Claude global + install cleanup)."
    dependsOn(":tools:osrs-mcp:removeOsrsMcp")
}

tasks.register("runMcp") {
    group = "MCP"
    description = "Runs the osrs-mcp stdio MCP server (alias for :tools:osrs-mcp:runMcp)."
    dependsOn(":tools:osrs-mcp:runMcp")
}

tasks.register("enableMcp") {
    group = "MCP"
    description =
        "Enables the game server MCP in game.yml, then offers the RSProx recordings zip. " +
            "Skip the zip to keep using the API, which is slower. " +
            "-PdownloadRecordings=true|false skips the prompt."

    val downloadRecordings = providers.gradleProperty("downloadRecordings")
    val rootDir = rootProject.layout.projectDirectory.asFile
    notCompatibleWithConfigurationCache("Prompts on stdin and edits game.yml.")

    doLast {
        val gameYml = rootDir.resolve("game.yml")
        if (!gameYml.isFile) {
            val example = rootDir.resolve("game.example.yml")
            require(example.isFile) { "No game.yml or game.example.yml in $rootDir" }
            example.copyTo(gameYml)
            logger.lifecycle("Created game.yml from game.example.yml.")
        }
        enableMcpInGameYml(gameYml)
        logger.lifecycle("MCP enabled in ${gameYml.absolutePath} (mcp.enabled: true).")
        logger.lifecycle("Restart the game server, then open http://127.0.0.1:7770/")

        val snapshot = scrapeRsproxSnapshot()
        logger.lifecycle("")
        logger.lifecycle("RSProx recordings: https://rsprox.com/")
        logger.lifecycle("  ${snapshot.summary}")
        logger.lifecycle("  Zip: https://rsprox.com/download-all")
        logger.lifecycle(
            "MCP can skip the zip and fetch recordings from the API on demand. " +
                "That uses less disk and is slower.",
        )
        if (snapshot.missing > 0) {
            logger.lifecycle(
                "  ${snapshot.missing} published recordings are newer than this weekly zip; " +
                    "the API still covers those.",
            )
        }

        val download = promptDownloadRecordings(downloadRecordings.orNull, snapshot)
        if (!download) {
            logger.lifecycle("Skipped the recordings zip. MCP will use the RSProx API.")
            return@doLast
        }
        downloadAndExtractRsproxZip(logger, snapshot)
    }
}

tasks.register<JavaExec>("install") {
    group = "installation"
    description = "Runs the complete RS Mod server installation task."

    mainClass.set("org.rsmod.server.install.GameServerInstallKt")
    classpath = sourceSets["main"].runtimeClasspath

    dependsOn(":or-cache:freshCache")

    doLast {
        copy {
            into(rootProject.projectDir)
            from("game.example.yml") {
                rename { "game.yml" }
            }
        }
        logger.lifecycle("Installation process completed.")
    }
}

tasks.register<JavaExec>("cleanInstall") {
    group = "installation"
    description = "Cleans up any partial or corrupted artifacts from previous RS Mod installations."

    args = getArgsFromProperty("rsmodInstallClean")
    mainClass.set("org.rsmod.server.install.GameServerCleanInstallKt")
    classpath = sourceSets["main"].runtimeClasspath

    doFirst { logger.lifecycle("Starting clean up of any previous installation attempts...") }
    doLast { logger.lifecycle("Clean-up process completed. You can now run the `install` task.") }

    finalizedBy("install")
}

tasks.register<JavaExec>("generateRsa") {
    group = "security"
    description =
        "Generates RSA network keys when .data/game.key or .data/client.key is missing."

    val gameKey = layout.projectDirectory.file(".data/game.key")
    val clientKey = layout.projectDirectory.file(".data/client.key")
    onlyIf { !gameKey.asFile.isFile || !clientKey.asFile.isFile }

    args = getArgsFromProperty("rsa")
    mainClass.set("org.rsmod.server.install.GameNetworkRsaGeneratorKt")
    classpath = sourceSets["main"].runtimeClasspath

    doFirst { logger.lifecycle("Starting the rsa-key generation process...") }
    doLast { logger.lifecycle("RSA generation process completed.") }
}

tasks.register<JavaExec>("setupLogbackNovice") {
    description = "Copies the novice logback configuration."

    mainClass.set("org.rsmod.server.install.GameServerLogbackCopyKt")
    classpath = sourceSets["main"].runtimeClasspath

    doFirst { logger.lifecycle("Starting logback copy for novice configuration...") }
    doLast { logger.lifecycle("Logback novice configuration copied successfully.") }
}

tasks.register<JavaExec>("setupLogbackAdvanced") {
    description = "Copies the novice logback configuration."

    mainClass.set("org.rsmod.server.install.GameServerLogbackCopyKt")
    classpath = sourceSets["main"].runtimeClasspath
    args = listOf("--advanced-logback")

    doFirst { logger.lifecycle("Starting logback copy for advanced configuration...") }
    doLast { logger.lifecycle("Logback advanced configuration copied successfully.") }
}

fun getArgsFromProperty(propertyName: String): List<String> {
    val argsProp = project.findProperty(propertyName)
    return argsProp?.toString()?.split(" ") ?: emptyList()
}

private data class RsproxSnapshot(
    val summary: String,
    val recordings: Int,
    val sizeLabel: String,
    val dateLabel: String,
    val missing: Int,
)

private val RSPROX_USER_AGENT = "OpenRune-osrs-mcp/0.2.0"
private val RECORDING_BIN = Regex("^[0-9a-fA-F]{16,64}\\.bin$")

private fun enableMcpInGameYml(gameYml: File) {
    val original = gameYml.readText()
    val newline = if (original.contains("\r\n")) "\r\n" else "\n"
    val lines = original.replace("\r\n", "\n").split('\n').toMutableList()
    val mcpIndex = lines.indexOfFirst { it.trim() == "mcp:" || it.trim() == "#mcp:" }
    if (mcpIndex < 0) {
        val block =
            listOf(
                "",
                "mcp:",
                "  enabled: true",
                "  port: 7770",
                "  client-port: 7780",
                "  download-recordings: false",
            )
        if (lines.isNotEmpty() && lines.last().isNotEmpty()) {
            lines.addAll(block)
        } else {
            lines.addAll(block.drop(1))
        }
        gameYml.writeText(lines.joinToString(newline) + newline)
        return
    }

    if (lines[mcpIndex].trim() == "#mcp:") {
        lines[mcpIndex] = "mcp:"
    }
    var enabledSet = false
    var i = mcpIndex + 1
    while (i < lines.size) {
        val raw = lines[i]
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            i++
            continue
        }
        val uncommented = trimmed.removePrefix("#").trim()
        val indented = raw.startsWith(" ") || raw.startsWith("\t") || raw.trimStart().startsWith("#")
        if (!indented && !trimmed.startsWith("#")) {
            break
        }
        if (uncommented.startsWith("enabled:")) {
            lines[i] = "  enabled: true"
            enabledSet = true
        } else if (raw.trimStart().startsWith("#") && uncommented.contains(":")) {
            lines[i] = "  $uncommented"
        }
        i++
    }
    if (!enabledSet) {
        lines.add(mcpIndex + 1, "  enabled: true")
    }
    gameYml.writeText(lines.joinToString(newline))
}

private fun scrapeRsproxSnapshot(): RsproxSnapshot {
    val html = httpGetText("https://rsprox.com/")
    val zipLine =
        Regex(
                """Download all recordings \(\.zip\)</a>[\s\u00A0]*([0-9,]+)[\s\u00A0]*recordings[\s\u00A0]*·[\s\u00A0]*([0-9.]+)[\s\u00A0]*GB[\s\u00A0]*·[\s\u00A0]*(?:<time[^>]*>)?([^<]+)""",
                RegexOption.IGNORE_CASE,
            )
            .find(html)
    val missing =
        Regex("""([0-9,]+)\s+published recordings are not in this snapshot""")
            .find(html)
            ?.groupValues
            ?.get(1)
            ?.replace(",", "")
            ?.toIntOrNull() ?: 0
    if (zipLine == null) {
        return RsproxSnapshot(
            summary = "Could not read the zip size from https://rsprox.com/. The download is several GB.",
            recordings = 0,
            sizeLabel = "unknown size",
            dateLabel = "",
            missing = missing,
        )
    }
    val recordings = zipLine.groupValues[1].replace(",", "").toInt()
    val sizeLabel = zipLine.groupValues[2] + " GB"
    val dateLabel = zipLine.groupValues[3].trim()
    return RsproxSnapshot(
        summary = "$recordings recordings · $sizeLabel · $dateLabel",
        recordings = recordings,
        sizeLabel = sizeLabel,
        dateLabel = dateLabel,
        missing = missing,
    )
}

private fun promptDownloadRecordings(forcedRaw: String?, snapshot: RsproxSnapshot): Boolean {
    val forced = forcedRaw?.trim()?.lowercase()
    if (forced != null) {
        return forced in setOf("true", "yes", "y", "1")
    }
    println()
    print("Download the latest RSProx recordings zip (${snapshot.sizeLabel}) now? [y/N] ")
    System.out.flush()
    val line =
        try {
            System.console()?.readLine() ?: readLine()
        } catch (_: Exception) {
            null
        }?.trim().orEmpty()
    if (line.isEmpty() && System.console() == null) {
        throw GradleException(
            "enableMcp needs a yes/no answer for the recordings zip. " +
                "Re-run with -PdownloadRecordings=true or -PdownloadRecordings=false.",
        )
    }
    return line.equals("y", ignoreCase = true) || line.equals("yes", ignoreCase = true)
}

private fun downloadAndExtractRsproxZip(logger: Logger, snapshot: RsproxSnapshot) {
    val dataDir = mcpAppDataDir()
    Files.createDirectories(dataDir)
    val zipPath = dataDir.resolve("rsprox-recordings.zip")
    logger.lifecycle("Downloading ${snapshot.sizeLabel} zip to $zipPath ...")
    httpDownload(logger, "https://rsprox.com/download-all", zipPath)
    val recordingsDir = dataDir.resolve("recordings")
    Files.createDirectories(recordingsDir)
    var extracted = 0
    ZipFile(zipPath.toFile()).use { zip ->
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
            val entry = entries.nextElement()
            if (entry.isDirectory) {
                continue
            }
            val name = Path.of(entry.name).fileName.toString()
            if (!RECORDING_BIN.matches(name)) {
                continue
            }
            val id = name.removeSuffix(".bin")
            val destDir = recordingsDir.resolve(id)
            Files.createDirectories(destDir)
            val dest = destDir.resolve("recording.bin")
            zip.getInputStream(entry).use { input ->
                Files.copy(input, dest, StandardCopyOption.REPLACE_EXISTING)
            }
            extracted++
            if (extracted % 500 == 0) {
                logger.lifecycle("  extracted $extracted recording bins")
            }
        }
    }
    Files.deleteIfExists(zipPath)
    logger.lifecycle("Extracted $extracted recording bins into $recordingsDir")
}

private fun mcpAppDataDir(): Path {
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
                System.getenv("XDG_DATA_HOME")?.let { Path.of(it) } ?: home.resolve(".local/share")
        }
    return base.resolve("OpenRune").resolve("osrs-mcp")
}

private fun httpClient(): HttpClient =
    HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(30))
        .build()

private fun httpGetText(url: String): String {
    val request =
        HttpRequest.newBuilder(URI(url))
            .timeout(Duration.ofSeconds(30))
            .header("User-Agent", RSPROX_USER_AGENT)
            .GET()
            .build()
    val response = httpClient().send(request, HttpResponse.BodyHandlers.ofString())
    require(response.statusCode() in 200..299) {
        "GET $url failed with HTTP ${response.statusCode()}"
    }
    return response.body()
}

private fun httpDownload(logger: Logger, url: String, dest: Path) {
    val request =
        HttpRequest.newBuilder(URI(url))
            .timeout(Duration.ofHours(6))
            .header("User-Agent", RSPROX_USER_AGENT)
            .GET()
            .build()
    val tmp = dest.resolveSibling(dest.fileName.toString() + ".part")
    val response = httpClient().send(request, HttpResponse.BodyHandlers.ofInputStream())
    require(response.statusCode() in 200..299) {
        "GET $url failed with HTTP ${response.statusCode()}"
    }
    val total = response.headers().firstValueAsLong("Content-Length").orElse(-1L)
    try {
        response.body().use { input ->
            Files.newOutputStream(tmp).use { output ->
                val buffer = ByteArray(1024 * 256)
                var copied = 0L
                var lastPrintMs = 0L
                printDownloadProgress(copied, total)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) {
                        break
                    }
                    output.write(buffer, 0, read)
                    copied += read
                    val now = System.currentTimeMillis()
                    if (now - lastPrintMs >= 200L) {
                        lastPrintMs = now
                        printDownloadProgress(copied, total)
                    }
                }
                printDownloadProgress(copied, total)
                println()
            }
        }
    } catch (e: Exception) {
        println()
        Files.deleteIfExists(tmp)
        throw e
    }
    Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING)
    logger.lifecycle("Download finished.")
}

private fun printDownloadProgress(copied: Long, total: Long) {
    val width = 32
    val line =
        if (total > 0) {
            val ratio = (copied.toDouble() / total).coerceIn(0.0, 1.0)
            val filled = (ratio * width).toInt().coerceIn(0, width)
            val bar = "#".repeat(filled) + "-".repeat(width - filled)
            val pct = (ratio * 100).toInt()
            "\r  [$bar] $pct%  ${formatGb(copied)} / ${formatGb(total)}"
        } else {
            "\r  downloaded ${formatGb(copied)}"
        }
    print(line)
    System.out.flush()
}

private fun formatGb(bytes: Long): String = "%.2f GB".format(bytes / 1_000_000_000.0)
