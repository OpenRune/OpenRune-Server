package org.rsmod.api.mcp.tools

import jakarta.inject.Inject
import org.rsmod.api.mcp.GameThread
import org.rsmod.api.mcp.McpArgs
import org.rsmod.api.mcp.McpField
import org.rsmod.api.mcp.McpTool
import org.rsmod.game.entity.PlayerList

internal class ListPlayersTool
@Inject
constructor(private val gameThread: GameThread, private val players: PlayerList) :
    McpTool(
        name = "list_players",
        description = "Players in the world with their combat level and position.",
        fields = listOf(McpField.string("name", "Only players whose name contains this.")),
    ) {
    override fun call(args: McpArgs): Any {
        val name = args.stringOrNull("name").orEmpty()
        return gameThread.call {
            val found = players.filter { it.displayName.contains(name, ignoreCase = true) }
            found.joinToString("\n") {
                "${it.displayName} combat=${it.combatLevel} ${it.x},${it.z},${it.level}"
            }.ifBlank { "no players" }
        }
    }
}
