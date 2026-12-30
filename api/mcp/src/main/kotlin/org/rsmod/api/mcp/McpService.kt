package org.rsmod.api.mcp

import com.github.michaelbull.logging.InlineLogger
import jakarta.inject.Inject
import java.io.IOException
import java.nio.file.Path
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.server.services.Service

internal class McpService
@Inject
constructor(private val config: ServerConfig, private val tools: Set<McpTool>) :
    Service {
    private val logger = InlineLogger()
    private var server: McpHttpServer? = null

    override suspend fun startup() {
        if (!config.mcp.enabled) {
            return
        }
        val client = ClientLink(config.mcp.clientPort)
        val dashboard = DashboardFiles(Path.of(DASHBOARD_SOURCES))
        val server = McpHttpServer(config.mcp.port, McpProtocol(tools), dashboard, client)
        try {
            server.start()
        } catch (e: IOException) {
            // A port that is taken is no reason to keep players out of the world.
            logger.error(e) { "Could not start the MCP server on port ${config.mcp.port}." }
            return
        }
        this.server = server
        logger.info { "MCP dashboard on http://127.0.0.1:${server.port}/" }
    }

    override suspend fun shutdown() {
        server?.stop()
    }

    private companion object {
        /** Exists when running from the sources, where a browser refresh then shows edits. */
        private const val DASHBOARD_SOURCES =
            "api/mcp/src/main/resources/org/rsmod/api/mcp/dashboard"
    }
}
