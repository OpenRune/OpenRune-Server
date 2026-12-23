package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.BasType
import jakarta.inject.Inject
import kotlin.math.abs
import org.rsmod.api.config.constants
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.map.Direction
import org.rsmod.game.map.translate
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The side of its tile a wall stands on, or the way a wide loc looks. */
internal val LocAngle.side: Direction
    get() =
        when (this) {
            LocAngle.West -> Direction.West
            LocAngle.North -> Direction.North
            LocAngle.East -> Direction.East
            LocAngle.South -> Direction.South
        }

/**
 * The obstacles a player clicks on.
 *
 * UNVERIFIED: what happens to a player whose Agility runs out halfway (the wiki says they fail and
 * leave the maze), and the ledges when crossed the other way.
 */
class MazeObstacles
@Inject
constructor(
    private val maze: Maze,
    private val traps: MazeTraps,
    private val locRepo: LocRepository,
    private val world: WorldRepository,
) : PluginScript() {
    private val balancing: BasType by lazy {
        val walk = "seq.human_walk_logbalance".asRSCM(RSCMType.SEQ)
        BasType(
            readyAnim = "seq.human_walk_logbalance_ready".asRSCM(RSCMType.SEQ),
            turnOnSpot = walk,
            walkForward = walk,
            walkBack = walk,
            walkLeft = walk,
            walkRight = walk,
        )
    }

    override fun ScriptContext.startup() {
        onOpLoc1("loc.roguesden_obstacle_blocking_door_enter") { passGrille(it.loc) }
        onOpLoc1("loc.roguesden_obstacle_contortion_bars") { squeezeThrough(it.loc) }
        onOpLoc1("loc.roguesden_passage_across") { crossPassage(it.loc) }
        onOpLoc1("loc.roguesden_obstacle_wall_hanging_ledge") { swingAlong() }
        onOpLoc1("loc.roguesden_obstacle_floor_balancing_ledge") { balanceAlong() }
        onOpLoc1(MOSAIC_DOOR) { openMosaic(it.loc) }
        for ((component, tile) in MOSAIC_TILES) {
            onIfModalButton(component) { placeTile(tile) }
        }
    }

    /** UNVERIFIED: what a grille answers from the wrong side; the wiki says it is one-way. */
    private suspend fun ProtectedAccess.passGrille(grille: BoundLocInfo) {
        if (coords != grille.coords) {
            mes(constants.dm_default)
            return
        }
        soundSynth("synth.sliding_grate")
        locRepo.change(grille, "loc.roguesden_obstacle_blocking_door_noentry", OPEN_TICKS)
        teleport(grille.coords.translate(grille.angle.side), TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.squeezeThrough(bars: BoundLocInfo) {
        val direction = coords.towards(bars.coords) ?: return
        if (!with(maze) { useAgility(BARS_AGILITY) }) {
            mes("You don't have enough Agility skill left!")
            return
        }
        anim("seq.roguesden_contortion")
        soundSynth("synth.rogue_squeeze")
        exactMove(
            coords,
            coords.translate(direction, 2),
            30, 94,
            direction.angle,
            TeleportType.Exempt,
        )
        delay(5)
    }

    /** A passage entrance stands with its back to its other end, two tiles away. */
    private fun ProtectedAccess.crossPassage(entrance: BoundLocInfo) {
        val outwards = entrance.angle.side
        telejump(entrance.coords.translate(outwards, -PASSAGE_TILES), TeleportType.Exempt)
    }

    /** A player hangs facing the wall, so the lane decides which hand goes first. */
    private suspend fun ProtectedAccess.swingAlong() {
        val ledge = LEDGES.firstOrNull { it.isBeside(coords) } ?: return
        arriveDelay()
        val eastwards = coords.x < ledge.first
        val facingNorth = coords.z == ledge.northLane
        val (first, middle, last) = if (eastwards == facingNorth) HANDHOLDS else HANDHOLDS_REVERSE
        val facing = if (facingNorth) Direction.North else Direction.South
        val step = if (eastwards) 1 else -1
        val tiles = ledge.last - ledge.first + 2
        for (tile in 1..tiles) {
            val (seq, synth) =
                when (tile) {
                    1 -> first to "synth.handholds_grab"
                    tiles -> last to "synth.handholds_off"
                    else -> middle to "synth.handholds_loop"
                }
            if (tile in 2 until tiles && !with(maze) { useAgility(1) }) {
                with(maze) { caught() }
                return
            }
            anim(seq)
            soundSynth(synth)
            val start = if (tile == 1) 0 else 46
            val dest = coords.translateX(step)
            exactMove(coords, dest, start, 60, facing.angle, TeleportType.Exempt)
            delay(2)
        }
    }

    private suspend fun ProtectedAccess.balanceAlong() {
        arriveDelay()
        val step = if (coords.z < LEDGE_SOUTH) 1 else -1
        player.bas = balancing
        rebuildAppearance()
        try {
            for (tile in 1..LEDGE_TILES) {
                if (tile > 1 && !with(maze) { useAgility(1) }) {
                    with(maze) { caught() }
                    return
                }
                soundSynth("synth.log_balance")
                forcedWalk(coords.translateZ(step), crossTiles = 1)
            }
        } finally {
            player.bas = null
            rebuildAppearance()
        }
    }

    private fun ProtectedAccess.openMosaic(door: BoundLocInfo) {
        if (coords != door.coords) {
            mes(constants.dm_default)
            return
        }
        ifOpenMain("interface.roguesden_mosaic")
    }

    internal suspend fun ProtectedAccess.placeTile(tile: String) {
        if (coords != MOSAIC_DOOR_COORDS || invDel(inv, tile, 1).failure) {
            return
        }
        ifClose()
        if (tile != MATCHING_TILE) {
            with(traps) { springOnPlayer(MazeTrap.FloorSpikes) }
            return
        }
        mes("A perfect match!")
        anim("seq.roguesden_player_enchant_door")
        soundSynth("synth.rogue_magic_door")
        val type = checkNotNull(ServerCacheManager.getObject(MOSAIC_DOOR))
        val door = locRepo.findExact(MOSAIC_DOOR_COORDS, type)
        door?.let { world.locAnim(it, "seq.rogue_magic_door") }
        delay(2)
        forcedWalk(MOSAIC_DOOR_COORDS.translateX(1), crossTiles = 1)
    }

    /**
     * The hand holds from [first] to [last], with a lane on either side of the wall. A player
     * climbs from the tile before them to the tile behind them.
     */
    private class Ledge(val first: Int, val last: Int, val southLane: Int, val northLane: Int) {
        fun isBeside(coords: CoordGrid): Boolean =
            (coords.z == southLane || coords.z == northLane) &&
                (coords.x == first - 1 || coords.x == last + 1)
    }

    private fun CoordGrid.towards(other: CoordGrid): Direction? =
        Direction.CARDINAL.firstOrNull { translate(it) == other }
            .takeIf { abs(x - other.x) + abs(z - other.z) == 1 }

    private companion object {
        const val OPEN_TICKS = 2
        const val BARS_AGILITY = 5
        const val PASSAGE_TILES = 3
        const val LEDGE_SOUTH = 5031
        const val LEDGE_TILES = 5

        val LEDGES = listOf(Ledge(2989, 2993, 5004, 5005), Ledge(2983, 2990, 5087, 5090))
        val HANDHOLDS =
            Triple(
                "seq.agilityarena_handholds_first",
                "seq.agilityarena_handholds_middle",
                "seq.agilityarena_handholds_last",
            )
        val HANDHOLDS_REVERSE =
            Triple(
                "seq.agilityarena_handholds_firstreverse",
                "seq.agilityarena_handholds_middlereverse",
                "seq.agilityarena_handholds_lastreverse",
            )

        const val MOSAIC_DOOR = "loc.roguesden_puzzle_door_mosaic"
        const val MATCHING_TILE = "obj.roguesden_puzzle_mosaic_tile1"
        val MOSAIC_DOOR_COORDS = CoordGrid(3023, 5082, 1)
        val MOSAIC_TILES =
            mapOf(
                "component.roguesden_mosaic:tile1" to "obj.roguesden_puzzle_mosaic_tile1",
                "component.roguesden_mosaic:tile2" to "obj.roguesden_puzzle_mosaic_tile2",
                "component.roguesden_mosaic:tile3" to "obj.roguesden_puzzle_mosaic_tile3",
                "component.roguesden_mosaic:tile4" to "obj.roguesden_puzzle_mosaic_tile4",
            )
    }
}
