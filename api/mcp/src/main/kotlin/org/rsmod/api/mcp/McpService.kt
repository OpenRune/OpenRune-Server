package org.rsmod.api.mcp

import com.github.michaelbull.logging.InlineLogger
import jakarta.inject.Inject
import java.io.IOException
import java.nio.file.Path
import org.rsmod.api.mcp.tools.EvidenceMcpTool
import org.rsmod.api.player.output.GameMessageListener
import org.rsmod.api.player.output.GameMessages
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.server.services.Service
import org.rsmod.tools.mcp.EvidenceRuntime
import org.rsmod.tools.mcp.compareTools
import org.rsmod.tools.mcp.contentTools
import org.rsmod.tools.mcp.evidenceTools
import org.rsmod.tools.mcp.localDataTools
import org.rsmod.tools.mcp.wiki.WikiSession
import org.rsmod.tools.mcp.wiki.WikiTool

internal class McpService
@Inject
constructor(
    private val config: ServerConfig,
    private val tools: Set<McpTool>,
    private val chat: McpChatLog,
) : Service {
    private val logger = InlineLogger()
    private var server: McpHttpServer? = null
    private var evidence: EvidenceRuntime? = null
    private var wiki: WikiSession? = null

    override suspend fun startup() {
        if (!config.mcp.enabled) {
            return
        }
        val runtime = EvidenceRuntime()
        evidence = runtime
        runtime.startInBackground(downloadAll = config.mcp.downloadRecordings)
        val session = WikiTool.connect()
        wiki = session
        val catalog =
            evidenceTools(runtime) +
                compareTools(runtime, session.tool) +
                localDataTools(session.tool) +
                contentTools(runtime, session.tool).filter { it.name != "handler_lookup" }
        val allTools = catalog.map(::EvidenceMcpTool) + tools
        val client = ClientLink(config.mcp.clientPort)
        val dashboard = DashboardFiles(Path.of(DASHBOARD_SOURCES))
        GameMessages.listener = GameMessageListener { player, text, _ ->
            chat.recordGame(player, text)
        }
        val server = McpHttpServer(config.mcp.port, McpProtocol(allTools, client), dashboard, client)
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
        GameMessages.listener = null
        server?.stop()
        wiki?.close()
    }

    private companion object {
        /** Exists when running from the sources, where a browser refresh then shows edits. */
        private const val DASHBOARD_SOURCES =
            "api/mcp/src/main/resources/org/rsmod/api/mcp/dashboard"
    }
}
