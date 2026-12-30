package org.rsmod.api.mcp

import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.game.entity.PlayerList
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class McpScript
@Inject
constructor(
    private val gameThread: GameThread,
    private val players: PlayerList,
    private val chat: McpChatLog,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onEvent<GameLifecycle.StartCycle> {
            chat.capture(players)
            gameThread.runWaiting()
        }
        onEvent<GameLifecycle.EndCycle> { chat.capture(players) }
        onPlayerLogout { chat.clear(player.uid) }
    }
}
