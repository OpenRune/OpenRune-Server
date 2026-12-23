package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.thievingLvl
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The safes in the middle of the maze. The odds are the ones Mod Ash gave: a roll above the
 * player's Thieving level costs them the safe half of the time and a Thieving level otherwise.
 */
class MazeSafe
@Inject
constructor(
    private val maze: Maze,
    private val random: GameRandom,
    private val locRepo: LocRepository,
    private val objRepo: ObjRepository,
    private val world: WorldRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.roguesden_walldecor_mazesafe") { crack(it.loc) }
    }

    private suspend fun ProtectedAccess.crack(safe: BoundLocInfo) {
        arriveDelay()
        spam("You start cracking the safe.")
        anim(CRACK_SEQ)
        soundSynth("synth.safe_crack")
        delay(2)
        soundSynth("synth.safe_crack")
        if (random.of(maxExclusive = ROLL) <= player.thievingLvl || holdsOut()) {
            openSafe(safe)
        } else {
            slip()
        }
    }

    private fun ProtectedAccess.holdsOut(): Boolean =
        random.randomBoolean(2) && with(maze) { useThieving() }

    private suspend fun ProtectedAccess.openSafe(safe: BoundLocInfo) {
        val kit = random.of(maxExclusive = REWARD_ROLL) < KIT_ROLLS
        spam(if (kit) "You find a handy Rogue kit." else "You find a crate of equipment.")
        anim(CRACK_SEQ)
        locRepo.change(safe, "loc.roguesden_walldecor_safe_open", OPEN_TICKS)
        invAddOrDrop(objRepo, if (kit) KIT else CRATE)
        with(maze) { leave() }
    }

    private suspend fun ProtectedAccess.slip() {
        spam("You slip and trigger a trap!")
        anim("seq.agilityarena_player_spiked")
        soundSynth("synth.floor_spikes")
        val spikes =
            locRepo.add(
                coords,
                "loc.roguesden_trap_floor_spikes",
                OPEN_TICKS,
                LocAngle.West,
                LocShape.CentrepieceStraight,
            )
        world.locAnim(spikes, "seq.agilityarena_floorspikes_activate")
        with(maze) { caught() }
    }

    private companion object {
        const val CRACK_SEQ = "seq.rogue_player_crack_safe_start"

        const val ROLL = 200
        const val REWARD_ROLL = 8
        const val KIT_ROLLS = 3
        const val OPEN_TICKS = 4
    }
}
