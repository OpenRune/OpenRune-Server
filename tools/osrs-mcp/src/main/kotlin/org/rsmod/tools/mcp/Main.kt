package org.rsmod.tools.mcp

import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.server.ServerOptions
import io.modelcontextprotocol.kotlin.sdk.server.StdioServerTransport
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.ServerCapabilities
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.io.asSink
import kotlinx.io.asSource
import kotlinx.io.buffered
import org.rsmod.tools.mcp.wiki.WikiTool
import org.rsmod.tools.mcp.wiki.registerOsrsMcpTools

private const val MCP_NAME = "osrs-mcp"
private const val MCP_VERSION = "0.2.0"

fun main() {
    runBlocking {
        val evidence = EvidenceRuntime()
        evidence.startInBackground()
        val wiki = WikiTool.connect()
        val toolService = wiki.tool

        val server =
            Server(
                serverInfo = Implementation(name = MCP_NAME, version = MCP_VERSION),
                options =
                    ServerOptions(
                        capabilities =
                            ServerCapabilities(
                                tools = ServerCapabilities.Tools(listChanged = false),
                            ),
                    ),
                instructions = EVIDENCE_INSTRUCTIONS,
            )

        server.registerOsrsMcpTools(toolService, evidence)

        server.createSession(
            transport =
                StdioServerTransport(
                    inputStream = System.`in`.asSource().buffered(),
                    outputStream = System.out.asSink().buffered(),
                ),
        )

        try {
            System.err.println("[$MCP_NAME] Server starting...")
            awaitCancellation()
        } finally {
            wiki.close()
        }
    }
}
