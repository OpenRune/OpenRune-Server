package org.rsmod.content.minigames.roguesden

import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

/**
 * Something that throws players out of the maze.
 *
 * UNVERIFIED: the recordings only cover floor spikes and the three wall traps. How the others look
 * and sound is taken from the names of the animations and sounds.
 */
enum class MazeTrap(
    val loc: String,
    private val place: Place,
    internal val playerSeq: String,
    internal val locSeq: String,
    internal val synths: List<String>,
) {
    FloorSpikes(
        "loc.roguesden_trap_floor_spikes",
        Place.Floor,
        playerSeq = "seq.agilityarena_player_spiked",
        locSeq = "seq.agilityarena_floorspikes_activate",
        synths = listOf("synth.floor_spikes"),
    ),
    SpringTile(
        "loc.roguesden_trap_floor_springtile",
        Place.Floor,
        playerSeq = "seq.rogue_springy_death",
        locSeq = "seq.roguesden_spring_trap",
        synths = listOf("synth.spring_floor"),
    ),
    Explosion(
        "loc.roguesden_trap_floor_explosion",
        Place.Floor,
        playerSeq = "seq.roguesden_player_explosion",
        locSeq = "seq.rogue_explosion",
        synths = listOf("synth.explosion"),
    ),
    WallSpikes(
        "loc.roguesden_trap_wall_spikes",
        Place.InWall,
        playerSeq = "seq.agilityarena_player_spiked",
        locSeq = "seq.rogue_wall_spikes",
        synths = listOf("synth.floor_spikes"),
    ),
    PoisonGas(
        "loc.roguesden_trap_wall_poison_gas",
        Place.AlongWall,
        playerSeq = "seq.roguesden_player_poison_choke",
        locSeq = "seq.rogue_poison_gas",
        synths = listOf("synth.steam_mid"),
    ),
    Crusher(
        "loc.roguesden_trap_wall_crusher",
        Place.AlongWall,
        playerSeq = "seq.human_mm_flyback",
        locSeq = "seq.rogue_wall_crush",
        synths = listOf("synth.wall_crusher", "synth.wall_crushed"),
    ),
    SpinningBlades(
        "loc.roguesden_trap_floor_scytheblade",
        Place.Pedestal,
        playerSeq = "seq.human_mm_flyback",
        locSeq = "seq.rogue_scytheblades_twist",
        synths = listOf("synth.rogue_spinblades_2"),
    );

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
