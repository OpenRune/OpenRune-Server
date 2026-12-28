package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape

/** Floor spikes that come up under players who get a puzzle or a safe wrong. */
@Singleton
class HiddenTraps
@Inject
constructor(
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val hazards: MazeHazards,
    private val exit: MazeExit,
) {
    /** Catches the player and takes them back to the lobby. */
    suspend fun spring(access: ProtectedAccess, message: String) {
        show(access, message)
        access.delay(MazeTrap.TRIGGER_TICKS)
        exit.returnToLobby(access)
    }

    fun show(access: ProtectedAccess, message: String): Unit =
        with(access) {
            val trap = MazeTrap.FloorSpikes
            val spikes =
                locRepo.add(
                    coords,
                    trap.loc,
                    SPIKES_TICKS,
                    LocAngle.West,
                    LocShape.CentrepieceStraight,
                )
            // They stay visible for a while, but are no danger to whoever comes next.
            hazards.disarm(coords, SPIKES_TICKS)
            spam(message)
            anim(trap.playerSeq)
            worldRepo.locAnim(spikes, trap.locSeq)
            trap.synths.forEach { soundSynth(it) }
        }

    internal companion object {
        const val SAFE_MESSAGE = "You slip and trigger a trap!"
        private const val SPIKES_TICKS = 73
    }
}
