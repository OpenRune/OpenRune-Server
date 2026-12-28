package org.rsmod.content.minigames.roguesden

import org.rsmod.api.table.RoguesdenTrapRow
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

/** Something that throws players out of the maze. */
enum class MazeTrap(rowName: String, private val place: Place) {
    FloorSpikes("dbrow.roguesden_trap_floor_spikes", Place.Floor),
    SpringTile("dbrow.roguesden_trap_spring_tile", Place.Floor),
    Explosion("dbrow.roguesden_trap_explosion", Place.Floor),
    WallSpikes("dbrow.roguesden_trap_wall_spikes", Place.InWall),
    PoisonGas("dbrow.roguesden_trap_poison_gas", Place.AlongWall),
    Crusher("dbrow.roguesden_trap_crusher", Place.AlongWall),
    SpinningBlades("dbrow.roguesden_trap_spinning_blades", Place.Pedestal);

    private val row = RoguesdenTrapRow.getRow(rowName)

    val loc: String = row.locGameval
    internal val playerSeq: String = row.playerSeqGameval
    internal val locSeq: String = row.locSeqGameval
    internal val synths: List<String> = row.synths

    /** Blades catch players right away and can't be disarmed. */
    internal val alwaysMoving: Boolean
        get() = place == Place.Pedestal

    internal val message: String
        get() =
            if (place == Place.InWall || place == Place.AlongWall) {
                "You triggered a wall trap!"
            } else {
                "You triggered a floor trap!"
            }

    internal val disarmSeq: String
        get() =
            if (place == Place.Floor) {
                "seq.roguesden_player_disarm_floor"
            } else {
                "seq.roguesden_player_disarm_wall_infront"
            }

    internal fun catches(trap: BoundLocInfo, tile: CoordGrid): Boolean =
        if (place == Place.Pedestal) tile in trap else tile == triggerTile(trap)

    /** The one tile that sets off [trap]. */
    internal fun triggerTile(trap: BoundLocInfo): CoordGrid {
        val inFront = trap.coords.step(trap.angle)
        val fromWall = place == Place.InWall || (place == Place.AlongWall && inFront in trap)
        return if (fromWall) inFront else trap.coords
    }

    internal companion object {
        /** How long players lie on the ground before they are taken back to the lobby. */
        const val TRIGGER_TICKS = 2
    }

    private enum class Place {
        Floor,
        InWall,

        /** One half is part of the wall, the other one is the tile in front of it. */
        AlongWall,
        Pedestal,
    }
}
