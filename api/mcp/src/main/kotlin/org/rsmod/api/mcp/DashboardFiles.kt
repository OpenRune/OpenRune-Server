package org.rsmod.api.mcp

import java.nio.file.Files
import java.nio.file.Path

/** The dashboard's files, read from [folder] if that exists and from the jar otherwise. */
internal class DashboardFiles(folder: Path? = null) {
    private val folder = folder?.takeIf { Files.isRegularFile(it.resolve("index.html")) }

    fun find(requestPath: String): File? {
        val path = requestPath.removePrefix("/").ifEmpty { "index.html" }
        val extension = FILE_PATH.matchEntire(path)?.groupValues?.get(1)
        val contentType = CONTENT_TYPES[extension] ?: return null
        val content = read(path) ?: return null
        return File(contentType, content)
    }

    private fun read(path: String): ByteArray? {
        if (folder != null) {
            return folder.resolve(path).takeIf { Files.isRegularFile(it) }?.let(Files::readAllBytes)
        }
        val resource = DashboardFiles::class.java.getResourceAsStream("dashboard/$path")
        return resource?.use { it.readBytes() }
    }

    class File(val contentType: String, val content: ByteArray)

    private companion object {
        /** Folder names carry no dots, so a request can never climb out of the dashboard. */
        private val FILE_PATH = Regex("(?:[\\w-]+/)*[\\w-]+(?:\\.[\\w-]+)*\\.([a-z0-9]+)")

        private val CONTENT_TYPES =
            mapOf(
                "html" to "text/html; charset=utf-8",
                "js" to "text/javascript; charset=utf-8",
                "json" to "application/json",
                "css" to "text/css; charset=utf-8",
                "svg" to "image/svg+xml",
                "woff2" to "font/woff2",
            )
    }
}
