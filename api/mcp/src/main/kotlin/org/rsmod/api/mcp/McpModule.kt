package org.rsmod.api.mcp

import org.rsmod.api.mcp.tools.HandlerLookupTool
import org.rsmod.api.mcp.tools.ListPlayersTool
import org.rsmod.api.mcp.tools.NearbyTool
import org.rsmod.api.mcp.tools.NpcSpawnTool
import org.rsmod.api.mcp.tools.PlayerChatTool
import org.rsmod.api.mcp.tools.PlayerGiveTool
import org.rsmod.api.mcp.tools.PlayerInventoryTool
import org.rsmod.api.mcp.tools.PlayerSetVarTool
import org.rsmod.api.mcp.tools.PlayerStateTool
import org.rsmod.api.mcp.tools.PlayerTeleportTool
import org.rsmod.api.mcp.tools.PlayerVarsTool
import org.rsmod.api.mcp.tools.ServerStatusTool
import org.rsmod.plugin.module.PluginModule
import org.rsmod.server.services.Service

public class McpModule : PluginModule() {
    override fun bind() {
        bindInstance<GameThread>()
        bindInstance<McpChatLog>()
        addSetBinding<Service>(McpService::class.java)
        addSetBinding<McpTool>(ServerStatusTool::class.java)
        addSetBinding<McpTool>(ListPlayersTool::class.java)
        addSetBinding<McpTool>(PlayerStateTool::class.java)
        addSetBinding<McpTool>(PlayerInventoryTool::class.java)
        addSetBinding<McpTool>(PlayerVarsTool::class.java)
        addSetBinding<McpTool>(NearbyTool::class.java)
        addSetBinding<McpTool>(PlayerChatTool::class.java)
        addSetBinding<McpTool>(PlayerTeleportTool::class.java)
        addSetBinding<McpTool>(PlayerGiveTool::class.java)
        addSetBinding<McpTool>(PlayerSetVarTool::class.java)
        addSetBinding<McpTool>(NpcSpawnTool::class.java)
        addSetBinding<McpTool>(HandlerLookupTool::class.java)
    }
}
