package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import dev.openrune.types.ObjectServerType
import jakarta.inject.Inject
import kotlin.math.abs
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.map.Direction
import org.rsmod.game.map.translate
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.stepStart by intVarp("varp.roguesden_step_start")
private var Player.stillSince by intVarp("varp.roguesden_still_since")
private var Player.trapsOffUntil by intVarp("varp.roguesden_traps_off_until")

/**
 * The traps a player can search and disarm. Each one goes off under a player who is still on it two
 * ticks after stepping there, so running over them is safe.
 *
 * UNVERIFIED: no recording sets off an explosion or a spring tile; their animations are picked by
 * name from the cache, and no sound is known for the explosion.
 */
internal enum class MazeTrap(
    val loc: String,
    val onWall: Boolean,
    val playerSeq: String,
    val locSeq: String,
    val synths: List<String>,
) {
    FloorSpikes(
        "loc.roguesden_trap_floor_spikes",
        onWall = false,
        "seq.agilityarena_player_spiked",
        "seq.agilityarena_floorspikes_activate",
        listOf("synth.floor_spikes"),
    ),
    Explosion(
        "loc.roguesden_trap_floor_explosion",
        onWall = false,
        "seq.roguesden_player_explosion",
        "seq.rogue_explosion",
        emptyList(),
    ),
    SpringTile(
        "loc.roguesden_trap_floor_springtile",
        onWall = false,
        "seq.rogue_springy_death",
        "seq.roguesden_spring_trap",
        listOf("synth.spring_floor"),
    ),
    Crusher(
        "loc.roguesden_trap_wall_crusher",
        onWall = true,
        "seq.human_mm_flyback",
        "seq.rogue_wall_crush",
        listOf("synth.wall_crusher", "synth.wall_crushed"),
    ),
    PoisonGas(
        "loc.roguesden_trap_wall_poison_gas",
        onWall = true,
        "seq.roguesden_player_poison_choke",
        "seq.rogue_poison_gas",
        listOf("synth.steam_mid"),
    ),
    WallSpikes(
        "loc.roguesden_trap_wall_spikes",
        onWall = true,
        "seq.agilityarena_player_spiked",
        "seq.rogue_wall_spikes",
        listOf("synth.floor_spikes"),
    ),
}

/** Everything in the maze that reacts to where a player stands. */
class MazeTraps
@Inject
constructor(
    private val maze: Maze,
    private val locRepo: LocRepository,
    private val world: WorldRepository,
    private val protectedAccess: ProtectedAccessLauncher,
) : PluginScript() {
    private val hazards: Map<Int, ObjectServerType> by lazy {
        (MazeTrap.entries.map(MazeTrap::loc) + PENDULUM + TIMED_BLADE)
            .map { checkNotNull(ServerCacheManager.getObject(it)) }
            .associateBy(ObjectServerType::id)
    }

    override fun ScriptContext.startup() {
        onPlayerSoftTimer(Maze.TRAP_TIMER) { player.watchStep() }
        for (trap in MazeTrap.entries) {
            onOpLoc5(trap.loc) { disarm(trap, it.loc) }
        }
    }

    private fun Player.watchStep() {
        if (!isInMaze) {
            return
        }
        if (previousCoords != coords) {
            stepStart = previousCoords.packed
            stillSince = currentMapClock
            return
        }
        val still = currentMapClock - stillSince
        if (still < 1 || isAccessProtected) {
            return
        }
        val near = hazardsAround(coords)
        val dodge = near.dodgeFrom(coords, CoordGrid(stepStart), still)
        if (dodge != null) {
            protectedAccess.launch(this) { dodge(dodge) }
            return
        }
        if (still < TRIGGER_TICKS || currentMapClock < trapsOffUntil) {
            return
        }
        // The only spikes there belong to whoever slipped at a safe.
        if (maze.rateAt(coords) == Maze.SAFE_ROOM_RATE) {
            return
        }
        val (trap, loc) = near.trapAt(coords) ?: return
        protectedAccess.launch(this) { spring(trap, loc) }
    }

    /**
     * A pendulum is dodged two ticks after reaching its edge, or one tick after when the last step
     * already began beside it. Timed blades always take two.
     */
    private fun List<BoundLocInfo>.dodgeFrom(
        coords: CoordGrid,
        stepStart: CoordGrid,
        still: Int,
    ): Dodge? {
        for (loc in standingOn(PENDULUM, coords)) {
            val alongX = loc.angle.id % 2 == 1
            val fromEdge = if (alongX) coords.x - loc.x else coords.z - loc.z
            val towards = if (fromEdge == 0) 1 else -1
            if (fromEdge == 1) {
                continue
            }
            val beganBeside =
                stepStart.x - loc.x in PENDULUM_SIDE_X && stepStart.z - loc.z in PENDULUM_SIDE_Z
            if (still >= TRIGGER_TICKS || beganBeside) {
                return Dodge(loc, direction(alongX, towards), isPendulum = true)
            }
        }
        if (still < TRIGGER_TICKS) {
            return null
        }
        val blade = standingOn(TIMED_BLADE, coords).firstOrNull() ?: return null
        val alongX = blade.angle.id % 2 == 1
        val fromEdge = if (alongX) coords.x - blade.x else coords.z - blade.z
        return Dodge(blade, direction(alongX, if (fromEdge == 0) 1 else -1), isPendulum = false)
    }

    private fun direction(alongX: Boolean, towards: Int): Direction =
        when {
            alongX -> if (towards > 0) Direction.East else Direction.West
            else -> if (towards > 0) Direction.North else Direction.South
        }

    /** UNVERIFIED: how a player without the Agility for it fails; the wiki only says they leave. */
    private suspend fun ProtectedAccess.dodge(dodge: Dodge) {
        if (!with(maze) { useAgility(DODGE_AGILITY) }) {
            with(maze) { caught() }
            return
        }
        val direction = dodge.direction
        val synth = if (dodge.isPendulum) "synth.player_dive" else "synth.rogue_timedblades_avoid"
        anim("seq.agilityarena_dive_player")
        soundSynth(synth, delay = 10)
        exactMove(
            coords,
            coords.translate(direction, 2),
            0, 49,
            direction.angle,
            TeleportType.Exempt,
        )
        if (dodge.isPendulum) {
            delay(2)
            forcedWalk(coords.translate(direction), crossTiles = 1)
            delay(1)
        } else {
            delay(1)
            world.locAnim(dodge.loc, "seq.agilityarena_timedblades_spin2")
            delay(2)
        }
    }

    private suspend fun ProtectedAccess.spring(trap: MazeTrap, loc: BoundLocInfo) {
        if (trap == MazeTrap.WallSpikes) {
            delay(1)
        }
        world.locAnim(loc, trap.locSeq)
        if (trap == MazeTrap.Crusher) {
            facingCrusher(loc)?.let { world.locAnim(it, trap.locSeq) }
        }
        showCaught(trap)
        if (trap == MazeTrap.WallSpikes) {
            delay(1)
            with(maze) { leave() }
        } else {
            with(maze) { caught() }
        }
    }

    internal suspend fun ProtectedAccess.springOnPlayer(trap: MazeTrap) {
        showCaught(trap)
        with(maze) { caught() }
    }

    private fun ProtectedAccess.showCaught(trap: MazeTrap) {
        spam("You triggered a ${if (trap.onWall) "wall" else "floor"} trap!")
        anim(trap.playerSeq)
        trap.synths.forEach { soundSynth(it) }
    }

    /**
     * UNVERIFIED: how long a disarmed trap stays quiet. A recorded player stood in the next crushers
     * six ticks later. Only crushers were ever disarmed.
     */
    private suspend fun ProtectedAccess.disarm(trap: MazeTrap, loc: BoundLocInfo) {
        if (!with(maze) { useThieving() }) {
            spring(trap, loc)
            return
        }
        val seq =
            if (trap.onWall) {
                "seq.roguesden_player_disarm_wall_infront"
            } else {
                "seq.roguesden_player_disarm_floor"
            }
        anim(seq)
        soundSynth("synth.disarm_trap")
        player.trapsOffUntil = mapClock + DISARM_TICKS
        delay(2)
        spam("You temporarily disarm the trap!")
        player.trapsOffUntil = mapClock + DISARM_TICKS
        val dest = trap.tiles(loc).minBy { abs(it.x - coords.x) + abs(it.z - coords.z) }
        if (dest != coords) {
            forcedWalk(dest, crossTiles = 1)
        }
        delay(1)
    }

    private fun List<BoundLocInfo>.trapAt(coords: CoordGrid): Pair<MazeTrap, BoundLocInfo>? =
        firstNotNullOfOrNull { loc ->
            val trap = MazeTrap.entries.firstOrNull { loc.isType(it.loc) }
            trap?.takeIf { coords in it.tiles(loc) }?.to(loc)
        }

    /** Wall spikes reach the tile in front of them, everything else the tiles it stands on. */
    private fun MazeTrap.tiles(loc: BoundLocInfo): List<CoordGrid> =
        if (this == MazeTrap.WallSpikes) {
            listOf(loc.coords.translate(loc.angle.side))
        } else {
            (0 until loc.adjustedWidth).flatMap { x ->
                (0 until loc.adjustedLength).map { z -> loc.coords.translate(x, z) }
            }
        }

    private fun facingCrusher(crusher: BoundLocInfo): BoundLocInfo? {
        val across = crusher.coords.translate(crusher.angle.side, 2)
        return hazardsAt(across).firstOrNull {
            it.id == crusher.id && it.angle == crusher.angle.turn(2)
        }
    }

    private fun List<BoundLocInfo>.standingOn(loc: String, coords: CoordGrid): List<BoundLocInfo> =
        filter {
            it.isType(loc) &&
                coords.x - it.x in 0 until it.adjustedWidth &&
                coords.z - it.z in 0 until it.adjustedLength
        }

    private fun hazardsAround(coords: CoordGrid): List<BoundLocInfo> =
        AROUND.flatMap { (x, z) -> hazardsAt(coords.translate(x, z)) }

    private fun hazardsAt(coords: CoordGrid): List<BoundLocInfo> =
        locRepo.findAll(coords)
            .mapNotNull { loc -> hazards[loc.id]?.let { BoundLocInfo(loc, it) } }
            .toList()

    private data class Dodge(
        val loc: BoundLocInfo,
        val direction: Direction,
        val isPendulum: Boolean,
    )

    private companion object {
        const val PENDULUM = "loc.roguesden_trap_floor_pendulum"
        const val TIMED_BLADE = "loc.roguesden_trap_floor_timedblade"

        const val TRIGGER_TICKS = 2
        const val DISARM_TICKS = 10
        const val DODGE_AGILITY = 3

        val PENDULUM_SIDE_X = -2..4
        val PENDULUM_SIDE_Z = -1..3

        /** Where the south-west tile of a hazard can be that reaches a player. */
        val AROUND = (-2..1).flatMap { x -> (-2..1).map { z -> x to z } }
    }
}
