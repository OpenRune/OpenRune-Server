package org.rsmod.content.minigames.roguesden

import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.map.CoordGrid

/** An obstacle that players dive past on their own as soon as they step up to it. */
enum class MazeSweeper(
    val loc: String,
    val agility: Int,
    val synth: String,
    internal val swing: String? = null,
    internal val inWall: Boolean = false,
) {
    Pendulum("loc.roguesden_trap_floor_pendulum", agility = 3, synth = "synth.player_dive"),
    TimedBlade(
        "loc.roguesden_trap_floor_timedblade",
        agility = 3,
        synth = "synth.rogue_timedblades_avoid",
        swing = "seq.agilityarena_timedblades_spin2",
    ),

    // UNVERIFIED: the wiki only covers what the scythe costs. The rest follows the timed blade.
    WallScythe(
        "loc.roguesden_trap_wall_scytheblade",
        agility = 10,
        synth = "synth.rogue_scythe_avoid",
        swing = "seq.rogue_wall_scythe",
        inWall = true,
    ),
    WallSaw(
        "loc.roguesden_trap_wall_saw",
        agility = 3,
        synth = "synth.rogue_timedblades_avoid",
        swing = "seq.rogue_wall_saw",
        inWall = true,
    );

    /**
     * How a player on [from] gets past [sweeper], or `null` if it is not in their way. It blocks
     * the row of tiles that it swings across, so players only ever stand at either end of that row.
     */
    internal fun dive(sweeper: BoundLocInfo, from: CoordGrid): Dive? {
        if (from !in sweeper) return null
        if (inWall && from.step(sweeper.angle) in sweeper) return null
        val onward = sweeper.angle.turn(rotations = 1)
        val towards =
            when {
                from.step(onward.opposite) !in sweeper -> onward
                from.step(onward) !in sweeper -> onward.opposite
                else -> return null
            }
        val landing = from.step(towards, DIVE_TILES)
        return Dive(towards, landing, walksOn = landing in sweeper)
    }

    /** Players who land on the far end of the row take another step to get clear of it. */
    internal data class Dive(
        val direction: LocAngle,
        val landing: CoordGrid,
        val walksOn: Boolean,
    )

    private companion object {
        const val DIVE_TILES = 2
    }
}
