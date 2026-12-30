package org.rsmod.api.mcp

import java.util.concurrent.ConcurrentHashMap
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.PlayerUid

internal class McpChatLog {
    private val lines = ConcurrentHashMap<PlayerUid, ArrayDeque<ChatLine>>()

    fun capture(players: PlayerList) {
        for (player in players) {
            val text = player.publicMessage?.text ?: player.pendingSay ?: continue
            append(player, text, "public")
        }
    }

    fun recordGame(player: Player, text: String) {
        append(player, text, "game")
    }

    fun recent(player: Player, limit: Int): List<ChatLine> {
        captureOne(player)
        val ring = lines[player.uid] ?: return emptyList()
        synchronized(ring) {
            return ring.toList().takeLast(limit.coerceIn(1, MAX_LINES))
        }
    }

    fun clear(uid: PlayerUid) {
        lines.remove(uid)
    }

    private fun captureOne(player: Player) {
        val text = player.publicMessage?.text ?: player.pendingSay ?: return
        append(player, text, "public")
    }

    private fun append(player: Player, text: String, kind: String) {
        if (player.uid == PlayerUid.NULL || text.isBlank()) {
            return
        }
        val ring = lines.getOrPut(player.uid) { ArrayDeque() }
        synchronized(ring) {
            val last = ring.lastOrNull()
            if (last != null && last.text == text && last.kind == kind) {
                return
            }
            ring.addLast(ChatLine(text = text, atMs = System.currentTimeMillis(), kind = kind))
            while (ring.size > MAX_LINES) {
                ring.removeFirst()
            }
        }
    }

    data class ChatLine(val text: String, val atMs: Long, val kind: String = "public")

    private companion object {
        private const val MAX_LINES = 50
    }
}
