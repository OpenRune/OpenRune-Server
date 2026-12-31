package org.rsmod.api.mcp.tools

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.mcp.GameThread
import org.rsmod.api.mcp.McpArgs
import org.rsmod.api.mcp.McpChatLog
import org.rsmod.api.mcp.McpField
import org.rsmod.api.mcp.McpTool
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.inv.Inventory
import org.rsmod.map.zone.ZoneKey

internal class PlayerStateTool
@Inject
constructor(private val gameThread: GameThread, private val players: PlayerList) :
    McpTool(
        name = "player_state",
        description = "Live position, combat level and current public chat for one player.",
        fields = listOf(McpField.string("name", "Player display name.", required = true)),
    ) {
    override fun call(args: McpArgs): Any =
        gameThread.call {
            val player = findPlayer(players, args.string("name"))
            buildString {
                append("${player.displayName} combat=${player.combatLevel} ")
                append("${player.x},${player.z},${player.level}")
                player.publicMessage?.text?.let { append(" chat=$it") }
            }
        }
}

internal class PlayerInventoryTool
@Inject
constructor(private val gameThread: GameThread, private val players: PlayerList) :
    McpTool(
        name = "player_inventory",
        description = "Live inventory and worn equipment for one player.",
        fields = listOf(McpField.string("name", "Player display name.", required = true)),
    ) {
    override fun call(args: McpArgs): Any =
        gameThread.call {
            val player = findPlayer(players, args.string("name"))
            buildString {
                appendLine(player.displayName)
                append("inv ")
                appendLine(slots(runCatching { player.inv }.getOrNull()))
                append("worn ")
                append(slots(runCatching { player.worn }.getOrNull()))
            }
        }

    private fun slots(inv: Inventory?): String {
        if (inv == null) {
            return "-"
        }
        return inv.indices.mapNotNull { slot ->
            val obj = inv[slot] ?: return@mapNotNull null
            val type = ServerCacheManager.getItem(obj.id)
            "$slot:${type?.gameval ?: obj.gameval}x${obj.count}"
        }.joinToString(" ").ifBlank { "-" }
    }
}

internal class PlayerVarsTool
@Inject
constructor(private val gameThread: GameThread, private val players: PlayerList) :
    McpTool(
        name = "player_vars",
        description = "Read live varp or varbit values for one player. Pass gameval symbols.",
        fields =
            listOf(
                McpField.string("name", "Player display name.", required = true),
                McpField.string(
                    "vars",
                    "Comma-separated varp.* or varbit.* symbols.",
                    required = true,
                ),
            ),
    ) {
    override fun call(args: McpArgs): Any =
        gameThread.call {
            val player = findPlayer(players, args.string("name"))
            val keys =
                args.string("vars")
                    .split(',')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            require(keys.isNotEmpty()) { "vars must list at least one varp or varbit symbol." }
            keys.joinToString(" ") { key ->
                val value = runCatching { player.vars[key] }.getOrElse { it.message }
                "$key=$value"
            }
        }
}

internal class NearbyTool
@Inject
constructor(
    private val gameThread: GameThread,
    private val players: PlayerList,
    private val npcs: NpcList,
    private val locs: LocRepository,
) :
    McpTool(
        name = "nearby",
        description = "Live NPCs and locs around a player, within a tile radius.",
        fields =
            listOf(
                McpField.string("name", "Player display name.", required = true),
                McpField.integer("radius", "Chebyshev radius in tiles, default 8."),
            ),
    ) {
    override fun call(args: McpArgs): Any =
        gameThread.call {
            val player = findPlayer(players, args.string("name"))
            val radius = (args.intOrNull("radius") ?: 8).coerceIn(1, 32)
            buildString {
                appendLine("${player.displayName} ${player.x},${player.z},${player.level} r=$radius")
                npcs
                    .filter { npc ->
                        npc.level == player.level &&
                            player.coords.chebyshevDistance(npc.coords) <= radius
                    }
                    .forEach { npc ->
                        appendLine("npc ${npc.visType.gameval} ${npc.x},${npc.z}")
                    }
                val origin = ZoneKey.from(player.coords)
                val zoneRadius = (radius / 8) + 1
                for (dx in -zoneRadius..zoneRadius) {
                    for (dz in -zoneRadius..zoneRadius) {
                        val zone = origin.translate(dx, dz)
                        for (loc in locs.findAll(zone)) {
                            if (player.coords.chebyshevDistance(loc.coords) > radius) {
                                continue
                            }
                            appendLine(
                                "loc ${loc.gameval} ${loc.coords.x},${loc.coords.z} " +
                                    "s=${loc.shapeId} a=${loc.angleId}",
                            )
                        }
                    }
                }
            }.trimEnd()
        }
}

internal class PlayerChatTool
@Inject
constructor(
    private val gameThread: GameThread,
    private val players: PlayerList,
    private val chat: McpChatLog,
) :
    McpTool(
        name = "player_chat",
        description = "Recent public chat and game messages captured for one player.",
        fields =
            listOf(
                McpField.string("name", "Player display name.", required = true),
                McpField.integer("limit", "Max lines, default 20."),
            ),
    ) {
    override fun call(args: McpArgs): Any =
        gameThread.call {
            val player = findPlayer(players, args.string("name"))
            val limit = args.intOrNull("limit") ?: 20
            chat.recent(player, limit).joinToString("\n") { "${it.kind} ${it.text}" }
                .ifBlank { "no chat" }
        }
}

internal fun findPlayer(players: PlayerList, name: String): Player {
    val exact = players.firstOrNull { it.displayName.equals(name, ignoreCase = true) }
    if (exact != null) {
        return exact
    }
    val matches = players.filter { it.displayName.contains(name, ignoreCase = true) }
    return when (matches.size) {
        0 -> error("No player named '$name' is online.")
        1 -> matches.first()
        else ->
            error(
                "Several players match '$name': " +
                    matches.joinToString { it.displayName },
            )
    }
}
