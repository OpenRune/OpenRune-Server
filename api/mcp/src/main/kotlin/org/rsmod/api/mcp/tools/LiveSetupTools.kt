package org.rsmod.api.mcp.tools

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.mcp.GameThread
import org.rsmod.api.mcp.McpArgs
import org.rsmod.api.mcp.McpField
import org.rsmod.api.mcp.McpTool
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.map.collision.isZoneValid
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

internal class PlayerTeleportTool
@Inject
constructor(
    private val gameThread: GameThread,
    private val players: PlayerList,
    private val collision: CollisionFlagMap,
) :
    McpTool(
        name = "player_teleport",
        description = "Teleport one online player to a tile. Changes the live world.",
        fields =
            listOf(
                McpField.string("name", "Player display name.", required = true),
                McpField.integer("x", "Absolute x.", required = true),
                McpField.integer("z", "Absolute z.", required = true),
                McpField.integer("level", "Plane, default 0."),
            ),
        readOnly = false,
    ) {
    override fun call(args: McpArgs): Any =
        gameThread.call {
            val player = findPlayer(players, args.string("name"))
            val dest = CoordGrid(args.int("x"), args.int("z"), args.intOrNull("level") ?: 0)
            require(collision.isZoneValid(dest)) { "That tile is not in a valid zone." }
            PathingEntityCommon.telejump(player, collision, dest)
            "${player.displayName} ${dest.x},${dest.z},${dest.level}"
        }
}

internal class PlayerGiveTool
@Inject
constructor(private val gameThread: GameThread, private val players: PlayerList) :
    McpTool(
        name = "player_give",
        description = "Add an item to one online player's inventory. Changes the live world.",
        fields =
            listOf(
                McpField.string("name", "Player display name.", required = true),
                McpField.string("obj", "Item gameval, e.g. obj.shark.", required = true),
                McpField.integer("count", "Amount, default 1."),
            ),
        readOnly = false,
    ) {
    override fun call(args: McpArgs): Any =
        gameThread.call {
            val player = findPlayer(players, args.string("name"))
            val obj = args.string("obj")
            val count = (args.intOrNull("count") ?: 1).coerceAtLeast(1)
            val result = player.invAdd(player.inv, obj, count = count, strict = true)
            require(result.success) { "Could not add $count x $obj: ${result.err}" }
            "${player.displayName} $obj x$count"
        }
}

internal class PlayerSetVarTool
@Inject
constructor(private val gameThread: GameThread, private val players: PlayerList) :
    McpTool(
        name = "player_set_var",
        description = "Set a varp or varbit on one online player. Changes the live world.",
        fields =
            listOf(
                McpField.string("name", "Player display name.", required = true),
                McpField.string("var", "varp.* or varbit.* symbol.", required = true),
                McpField.integer("value", "New value.", required = true),
            ),
        readOnly = false,
    ) {
    override fun call(args: McpArgs): Any =
        gameThread.call {
            val player = findPlayer(players, args.string("name"))
            val key = args.string("var")
            val value = args.int("value")
            VarPlayerIntMapSetter.set(player, key, value)
            "${player.displayName} $key=${player.vars[key]}"
        }
}

internal class NpcSpawnTool
@Inject
constructor(
    private val gameThread: GameThread,
    private val players: PlayerList,
    private val npcs: NpcRepository,
) :
    McpTool(
        name = "npc_spawn",
        description =
            "Spawn an NPC on a tile, or next to a named player. Changes the live world.",
        fields =
            listOf(
                McpField.string("npc", "NPC gameval, e.g. npc.goblin.", required = true),
                McpField.string("name", "Player to spawn beside."),
                McpField.integer("x", "Absolute x."),
                McpField.integer("z", "Absolute z."),
                McpField.integer("level", "Plane, default 0."),
                McpField.integer("duration", "Ticks until despawn, default 100. Int.MAX_VALUE respawns."),
            ),
        readOnly = false,
    ) {
    override fun call(args: McpArgs): Any =
        gameThread.call {
            val symbol = args.string("npc")
            val type =
                ServerCacheManager.getNpc(symbol)
                    ?: error("No npc type for '$symbol'.")
            val dest =
                if (args.stringOrNull("name") != null) {
                    val player = findPlayer(players, args.string("name"))
                    CoordGrid(player.x, player.z, player.level)
                } else {
                    CoordGrid(
                        args.intOrNull("x") ?: error("Pass name or x and z."),
                        args.intOrNull("z") ?: error("Pass name or x and z."),
                        args.intOrNull("level") ?: 0,
                    )
                }
            val npc = Npc(type, dest)
            val duration = args.intOrNull("duration") ?: 100
            npcs.add(npc, duration)
            "$symbol ${dest.x},${dest.z},${dest.level} ${duration}t"
        }
}
