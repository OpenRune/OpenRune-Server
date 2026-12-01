package org.rsmod.content.skills.farming

import jakarta.inject.Inject
import org.rsmod.api.player.hook.PlayerPostTickHook
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.farmingLvl
import org.rsmod.api.registry.player.PlayerRegistry
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onGameStartup
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.farming.FarmingGuildRow
import org.rsmod.content.generic.locs.doors.DoorTranslations
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.map.CoordGrid
import org.rsmod.map.square.MapSquareGrid
import org.rsmod.map.square.MapSquareKey
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.module.PluginModule
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.StepValidator
import org.rsmod.routefinder.collision.CollisionFlagMap

internal data class GuildBarrier(
    val tier: Int,
    val first: CoordGrid,
    val last: CoordGrid,
    val direction: String,
    val level: Int,
) {
    fun enters(from: CoordGrid, to: CoordGrid): Boolean {
        if (from.level != first.level || to.level != first.level) return false
        return when (direction) {
            "NORTH" -> from.z < first.z && to.z >= first.z && to.x in first.x..last.x
            "WEST" -> from.x > first.x && to.x <= first.x && to.z in first.z..last.z
            else -> error("Unsupported Farming Guild gate direction: $direction")
        }
    }

    fun retreat(from: CoordGrid): CoordGrid =
        when (direction) {
            "NORTH" -> from.translateZ(-RETREAT_TILES)
            "WEST" -> from.translateX(RETREAT_TILES)
            else -> error("Unsupported Farming Guild gate direction: $direction")
        }

    private companion object {
        const val RETREAT_TILES = 2
    }
}

internal class GuildWing(private val base: CoordGrid, private val tiles: BooleanArray) {
    fun contains(coords: CoordGrid): Boolean =
        MapSquareKey.from(coords) == MapSquareKey.from(base) &&
            tiles[(coords.z - base.z) * WIDTH + coords.x - base.x]

    companion object {
        private const val WIDTH = MapSquareGrid.LENGTH

        fun discover(gate: GuildBarrier, collision: CollisionFlagMap): GuildWing {
            val square = MapSquareKey.from(gate.first)
            val base = square.toCoords(gate.first.level)
            val tiles = BooleanArray(WIDTH * WIDTH)
            val queue = IntArray(tiles.size)
            val steps = StepValidator(collision)
            var read = 0
            var write = 0
            val start = (gate.first.z - base.z) * WIDTH + gate.first.x - base.x
            tiles[start] = true
            queue[write++] = start
            while (read < write) {
                val index = queue[read++]
                val from = base.translate(index % WIDTH, index / WIDTH)
                for (direction in 0..3) {
                    val dx = if (direction == 0) -1 else if (direction == 1) 1 else 0
                    val dz = if (direction == 2) -1 else if (direction == 3) 1 else 0
                    val to = from.translate(dx, dz)
                    if (gate.enters(to, from)) continue
                    if (!steps.canTravel(from.level, from.x, from.z, dx, dz)) continue
                    check(MapSquareKey.from(to) == square) { "Farming Guild wing is not enclosed" }
                    val next = (to.z - base.z) * WIDTH + to.x - base.x
                    if (tiles[next]) continue
                    tiles[next] = true
                    queue[write++] = next
                }
            }

            // Enclosed crop/tree footprints also contain the native upper redwood platforms.
            val outside = BooleanArray(tiles.size)
            read = 0
            write = 1
            queue[0] = 0
            outside[0] = true
            while (read < write) {
                val index = queue[read++]
                val x = index % WIDTH
                val z = index / WIDTH
                for (direction in 0..3) {
                    val nx = x + if (direction == 0) -1 else if (direction == 1) 1 else 0
                    val nz = z + if (direction == 2) -1 else if (direction == 3) 1 else 0
                    if (nx !in 0 until WIDTH || nz !in 0 until WIDTH) continue
                    val next = nz * WIDTH + nx
                    if (tiles[next] || outside[next]) continue
                    outside[next] = true
                    queue[write++] = next
                }
            }
            for (index in tiles.indices) tiles[index] = !outside[index]
            return GuildWing(base, tiles)
        }
    }
}

object FarmingGuild {
    val CENTRAL_ARRIVAL = CoordGrid(1248, 3726)
    internal const val REFUSAL_QUEUE = "queue.farming_guild_refusal"

    private lateinit var gates: List<GuildBarrier>
    private lateinit var advancedWing: GuildWing

    internal fun deniedGate(from: CoordGrid, to: CoordGrid, level: Int): GuildBarrier? =
        gates.firstOrNull { it.enters(from, to) && level < it.level }

    internal fun loadGates() {
        gates = FarmingGuildRow.all().single().gates.map { GuildBarrier(it.t0, it.t1, it.t2, it.t3, it.t4) }
    }

    internal fun initializeWing(collision: CollisionFlagMap) {
        advancedWing = GuildWing.discover(gates.single { it.tier == 3 }, collision)
    }

    // registry.del removes by player.coords and the post-tick zone change diffs against lastProcessedZone, so both must follow the relocation.
    internal fun logout(player: Player, collision: CollisionFlagMap, players: PlayerRegistry) {
        val departure = player.coords
        if (!advancedWing.contains(departure)) return
        PathingEntityCommon.telejump(player, collision, CENTRAL_ARRIVAL)
        val arrival = ZoneKey.from(CENTRAL_ARRIVAL)
        players.change(player, ZoneKey.from(departure), arrival)
        player.lastProcessedZone = arrival
    }
}

internal class FarmingGuildRefusalHook @Inject constructor() : PlayerPostTickHook {
    override fun onPostTick(player: Player) {
        if (player.previousCoords.chebyshevDistance(player.coords) > MAX_STEP) return
        val gate = FarmingGuild.deniedGate(player.previousCoords, player.coords, player.farmingLvl) ?: return
        if (FarmingGuild.REFUSAL_QUEUE in player.queueList) return
        player.routeRequest = null
        player.routeDestination.clear()
        player.strongQueue(FarmingGuild.REFUSAL_QUEUE, REFUSAL_DELAY, gate)
    }

    private companion object {
        const val REFUSAL_DELAY = 1
        const val MAX_STEP = 2
    }
}

class FarmingGuildGateScript
@Inject
constructor(
    private val locs: LocRepository,
    private val collision: CollisionFlagMap,
    private val players: PlayerRegistry,
) : PluginScript() {
    override fun ScriptContext.startup() {
        FarmingGuild.loadGates()
        onGameStartup {
            for (entry in FarmingGuildRow.all().single().entrance) {
                val closed = locs.findExact(entry.t2, entry.t0) ?: continue
                val opened = DoorTranslations.translateOpen(closed.coords, closed.shape, closed.angle)
                if (locs.del(closed, Int.MAX_VALUE)) {
                    locs.add(opened, entry.t1.internalName, Int.MAX_VALUE, closed.turnAngle(entry.t3), closed.shape)
                }
            }
            FarmingGuild.initializeWing(collision)
        }
        onPlayerLogout { FarmingGuild.logout(player, collision, players) }
        onPlayerQueueWithArgs<GuildBarrier>(FarmingGuild.REFUSAL_QUEUE) { refuse(it.args) }
    }

    // UNVERIFIED: 45-tier refusal presentation (no capture)
    private suspend fun ProtectedAccess.refuse(gate: GuildBarrier) {
        teleport(gate.retreat(player.coords), TeleportType.Exempt)
        delay(1)
        startDialogue {
            chatNpcSpecific(
                "Guildmaster Jane",
                "npc.farming_guild_master_1op",
                angry,
                "Hey! You need a Farming level of at least ${gate.level} to enter that area of the Farming Guild.",
            )
        }
    }
}

class FarmingGuildModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerPostTickHook>(FarmingGuildRefusalHook::class.java)
    }
}
