package org.rsmod.content.skills.farming

import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.player.hook.PlayerPostTickHook
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.stat.farmingLvl
import org.rsmod.api.registry.player.PlayerRegistry
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.farming.FarmingGuildRow
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.module.PluginModule
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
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

object FarmingGuild {
    val CENTRAL_ARRIVAL = CoordGrid(1248, 3726)
    internal const val REFUSAL_QUEUE = "queue.farming_guild_refusal"
    internal const val ADVANCED_AREA = "area.farming_guild_advanced"

    private lateinit var gates: List<GuildBarrier>

    fun inside(coords: CoordGrid): Boolean {
        val (southWest, northEast) = FarmingGuildRow.all().single().bounds
        return coords.x in southWest.x..northEast.x && coords.z in southWest.z..northEast.z
    }

    internal fun deniedGate(from: CoordGrid, to: CoordGrid, level: Int): GuildBarrier? =
        gates.firstOrNull { it.enters(from, to) && level < it.level }

    internal fun loadGates() {
        gates = FarmingGuildRow.all().single().gates.map { GuildBarrier(it.t0, it.t1, it.t2, it.t3, it.t4) }
    }

    // registry.del removes by player.coords and the post-tick zone change diffs against lastProcessedZone, so both must follow the relocation.
    internal fun logout(player: Player, areas: AreaChecker, collision: CollisionFlagMap, players: PlayerRegistry) {
        val departure = player.coords
        if (!areas.inArea(ADVANCED_AREA, departure)) return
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
    private val areas: AreaChecker,
    private val collision: CollisionFlagMap,
    private val players: PlayerRegistry,
) : PluginScript() {
    override fun ScriptContext.startup() {
        FarmingGuild.loadGates()
        for (leaf in FarmingGuildRow.all().single().entrance) {
            onOpLoc1(leaf.t0) { passEntrance(it.loc) }
        }
        onPlayerLogout { FarmingGuild.logout(player, areas, collision, players) }
        onPlayerQueueWithArgs<GuildBarrier>(FarmingGuild.REFUSAL_QUEUE) { refuse(it.args) }
    }

    // Both leaves swing outwards whichever side the player opens them from.
    private suspend fun ProtectedAccess.passEntrance(door: BoundLocInfo) {
        val denied = FarmingGuild.deniedGate(player.coords, door.coords, player.farmingLvl)
        if (denied != null) {
            janeRefusal(denied)
            return
        }
        for (leaf in FarmingGuildRow.all().single().entrance) {
            val closed = locs.findExact(leaf.t2, leaf.t0) ?: continue
            locs.add(closed.coords, INVISIBLE_WALL, OPEN_TICKS, closed.angle, closed.shape)
            locs.add(leaf.t3, leaf.t1.internalName, OPEN_TICKS, LocAngle[leaf.t4], closed.shape)
        }
        soundSynth(DOOR_SOUND)
        val inside = player.coords.z >= door.coords.z
        forcedWalk(player.coords.translateZ(if (inside) -1 else 1), crossTiles = 1)
    }

    private suspend fun ProtectedAccess.refuse(gate: GuildBarrier) {
        teleport(gate.retreat(player.coords), TeleportType.Exempt)
        delay(1)
        janeRefusal(gate)
    }

    // UNVERIFIED: 45-tier refusal presentation (no capture)
    private suspend fun ProtectedAccess.janeRefusal(gate: GuildBarrier) {
        startDialogue {
            chatNpcSpecific(
                "Guildmaster Jane",
                "npc.farming_guild_master_1op",
                angry,
                "Hey! You need a Farming level of at least ${gate.level} to enter that area of the Farming Guild.",
            )
        }
    }

    private companion object {
        const val INVISIBLE_WALL = "loc.inviswall"
        const val DOOR_SOUND = "synth.door_open"

        // Loc durations lapse after the map clock ticks, so 3 keeps the doors open for 2 cycles.
        const val OPEN_TICKS = 3
    }
}

class FarmingGuildModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerPostTickHook>(FarmingGuildRefusalHook::class.java)
    }
}
