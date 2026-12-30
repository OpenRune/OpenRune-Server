package org.rsmod.api.mcp.tools

import jakarta.inject.Inject
import java.lang.management.ManagementFactory
import org.rsmod.api.mcp.GameThread
import org.rsmod.api.mcp.McpArgs
import org.rsmod.api.mcp.McpTool
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.game.MapClock
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.PlayerList

internal class ServerStatusTool
@Inject
constructor(
    private val gameThread: GameThread,
    private val config: ServerConfig,
    private val mapClock: MapClock,
    private val players: PlayerList,
    private val npcs: NpcList,
) :
    McpTool(
        name = "server_status",
        description = "World, revision, uptime, game cycle and how many players and npcs there are.",
    ) {
    override fun call(args: McpArgs): Any = gameThread.call {
        mapOf(
            "name" to config.name,
            "world" to config.world,
            "revision" to config.revision,
            "uptimeMs" to ManagementFactory.getRuntimeMXBean().uptime,
            "cycle" to mapClock.cycle,
            "players" to players.count(),
            "npcs" to npcs.count(),
        )
    }
}
