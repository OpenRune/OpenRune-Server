package org.rsmod.content.travel.maptransports

import jakarta.inject.Inject
import org.rsmod.api.player.hook.ItemTeleportCaster
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.table.TeleportLeverRow
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

/** Plays the pull and teleport cast of a `teleport_lever` row before moving the player. */
class LeverTeleport
@Inject
constructor(
    private val caster: ItemTeleportCaster,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
) {
    suspend fun ProtectedAccess.pull(
        loc: BoundLocInfo,
        lever: TeleportLeverRow,
        destination: CoordGrid,
    ) {
        if (pullAndCast(loc, lever)) {
            spam(lever.arrivalMessage)
            telejump(destination, TELEPORT_TYPE)
        }
    }

    /** Returns `true` once the player should be moved, or `false` if the teleport was blocked. */
    suspend fun ProtectedAccess.pullAndCast(
        loc: BoundLocInfo,
        lever: TeleportLeverRow,
        pullMessage: String? = PULL_MESSAGE,
    ): Boolean {
        // `faceLoc` has no effect on a wall lever, as the player stands on the lever's own tile.
        if (player.coords == loc.coords) {
            faceDirection(loc.wallDirection())
        }
        arriveDelay()
        if (!canTeleport()) {
            return false
        }
        if (pullMessage != null) {
            spam(pullMessage)
        }
        val downLoc = lever.downLocGameval
        if (downLoc == null) {
            anim("seq.human_pull_magearena_lever")
            locAnim(worldRepo, loc, "seq.pull_magearena_lever")
            delay(1)
        } else {
            anim("seq.macro_lever_switch_down")
            delay(1)
            locRepo.change(loc, downLoc, LEVER_DOWN_TICKS)
            soundSynth("synth.lever")
            delay(1)
        }
        anim("seq.human_castteleport")
        spotanim("spotanim.teleport_casting", height = CAST_HEIGHT)
        soundSynth("synth.teleport_all")
        delay(CAST_TICKS)
        resetAnim()
        if (!canTeleport()) {
            resetSpotanim()
            return false
        }
        return true
    }

    private fun ProtectedAccess.canTeleport(): Boolean =
        with(caster) { canTeleport(TELEPORT_TYPE) }

    private fun BoundLocInfo.wallDirection(): Direction =
        when (angle) {
            LocAngle.West -> Direction.West
            LocAngle.North -> Direction.North
            LocAngle.East -> Direction.East
            LocAngle.South -> Direction.South
        }

    private companion object {
        const val PULL_MESSAGE = "You pull the lever..."
        val TELEPORT_TYPE = TeleportType.WildernessLevelExempt
        const val CAST_HEIGHT = 92
        const val CAST_TICKS = 3
        const val LEVER_DOWN_TICKS = 4
    }
}
