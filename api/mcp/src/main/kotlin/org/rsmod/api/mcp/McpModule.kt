package org.rsmod.api.mcp

import org.rsmod.api.mcp.tools.ListPlayersTool
import org.rsmod.api.mcp.tools.ServerStatusTool
import org.rsmod.plugin.module.PluginModule
import org.rsmod.server.services.Service

public class McpModule : PluginModule() {
    override fun bind() {
        bindInstance<GameThread>()
        addSetBinding<Service>(McpService::class.java)
        addSetBinding<McpTool>(ServerStatusTool::class.java)
        addSetBinding<McpTool>(ListPlayersTool::class.java)
    }
}
