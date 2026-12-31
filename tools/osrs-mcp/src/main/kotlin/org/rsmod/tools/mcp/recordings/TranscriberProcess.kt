package org.rsmod.tools.mcp.recordings

import java.nio.file.Path

/**
 * Main class of the process that decodes. It ends with the server that started it, because a server
 * stopped from an IDE on Windows is killed without its shutdown hooks.
 */
internal object TranscriberProcess {
    private const val TRANSCRIBE_MAIN = "net.rsprox.proxy.cli.TranscribeCommandKt"

    fun classpath(): Path =
        Path.of(TranscriberProcess::class.java.protectionDomain.codeSource.location.toURI())

    @JvmStatic
    fun main(args: Array<String>) {
        val (server, name) = args
        ProcessHandle.of(server.toLong()).orElseThrow().onExit().thenRun {
            Runtime.getRuntime().halt(1)
        }
        Class.forName(TRANSCRIBE_MAIN)
            .getMethod("main", Array<String>::class.java)
            .invoke(null, arrayOf("-name=$name"))
    }
}
