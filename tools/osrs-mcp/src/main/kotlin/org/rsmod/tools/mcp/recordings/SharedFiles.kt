package org.rsmod.tools.mcp.recordings

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/** Several MCP servers share the app data folder, so none may see a file half written. */
internal fun writeAtomically(target: Path, bytes: ByteArray) {
    val temp = Files.createTempFile(target.parent, target.fileName.toString(), ".tmp")
    try {
        Files.write(temp, bytes)
        moveInto(target, temp)
    } finally {
        Files.deleteIfExists(temp)
    }
}

internal fun moveInto(target: Path, temp: Path) {
    try {
        Files.move(
            temp,
            target,
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
    } catch (e: IOException) {
        // Windows refuses while another server has the file open, so it just got written there.
        if (!Files.isRegularFile(target)) throw e
    }
}
