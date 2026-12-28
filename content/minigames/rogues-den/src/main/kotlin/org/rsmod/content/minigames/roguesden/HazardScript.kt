package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HazardScript
@Inject
constructor(
    private val hazards: MazeHazards,
    private val exit: MazeExit,
    private val worldRepo: WorldRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (trap in MazeTrap.entries) {
            if (!trap.alwaysMoving) onOpLoc5(trap.loc) { disarm(trap, it.loc) }
        }
        onPlayerQueue(SWEEPER_QUEUE) { dive() }
        onPlayerQueue(TRAP_QUEUE) { trigger() }
    }

    private suspend fun ProtectedAccess.dive() {
        val (type, sweeper) = hazards.sweeperAt(coords) ?: return
        val dive = type.dive(sweeper, coords) ?: return
        if (type.swing != null) delay(1)
        if (!spendLevels(AGILITY, type.agility)) {
            exit.returnToLobby(this)
            return
        }
        exactMove(coords, dive.landing, 0, 49, dive.direction.heading, TeleportType.Exempt)
        anim("seq.agilityarena_dive_player", delay = 10)
        soundSynth(type.synth, delay = 10)
        delay(1)
        type.swing?.let { locAnim(worldRepo, sweeper, it) }
        delay(1)
        if (dive.walksOn) forcedWalk(coords.step(dive.direction), crossTiles = 1)
    }

    private suspend fun ProtectedAccess.trigger() {
        val (type, trap) = hazards.trapAt(coords) ?: return
        spam(type.message)
        anim(type.playerSeq)
        locAnim(worldRepo, trap, type.locSeq)
        if (type == MazeTrap.Crusher) {
            // The walls close in from both sides.
            val opposite = hazards.trapAt(coords.step(trap.angle))
            if (opposite?.type == type) locAnim(worldRepo, opposite.loc, type.locSeq)
        }
        type.synths.forEach { soundSynth(it) }
        delay(TRIGGER_TICKS)
        exit.returnToLobby(this)
    }

    private suspend fun ProtectedAccess.disarm(type: MazeTrap, trap: BoundLocInfo) {
        arriveDelay()
        faceLoc(trap)
        if (!spendLevels(THIEVING, 1)) {
            exit.returnToLobby(this)
            return
        }
        anim(type.disarmSeq)
        soundSynth("synth.disarm_trap")
        delay(DISARM_TICKS)
        val tile = type.triggerTile(trap)
        hazards.disarm(tile)
        spam("You temporarily disarm the trap!")
        if (coords != tile) forcedWalk(tile, crossTiles = 1)
    }

    private companion object {
        const val TRIGGER_TICKS = 2
        const val DISARM_TICKS = 2
    }
}
