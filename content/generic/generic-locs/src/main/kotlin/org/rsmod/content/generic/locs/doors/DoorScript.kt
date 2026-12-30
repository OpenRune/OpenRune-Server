package org.rsmod.content.generic.locs.doors

import dev.openrune.ParamReferences.param
import dev.openrune.types.ObjectServerType
import jakarta.inject.Inject
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.hook.DoorGateHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpContentLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DoorScript
@Inject
constructor(
    private val locRepo: LocRepository,
    private val hooks: Set<@JvmSuppressWildcards DoorGateHook> = emptySet(),
) : PluginScript() {
    private val openDuration = param<Int>("door_open_duration")

    override fun ScriptContext.startup() {
        onOpContentLoc1("content.closed_single_door") { openDoor(it.loc, it.type) }
        onOpContentLoc1("content.opened_single_door") { closeDoor(it.loc, it.type) }
    }

    private suspend fun ProtectedAccess.openDoor(closed: BoundLocInfo, type: ObjectServerType) {
        for (hook in hooks) {
            if (!hook.beforeOpen(this, closed, type)) {
                return
            }
        }
        val duration = type.paramOrNull(openDuration) ?: DoorConstants.DURATION
        val sound = type.param(params.opensound)
        soundSynth(sound)

        val openedLoc = type.param(params.next_loc_stage)
        val openedAngle = closed.openAngle()
        val openedCoords = closed.openCoords()

        val stepAway = closed.openStepAway(openedCoords)
        if (coords == openedCoords && stepAway != CoordGrid.NULL) {
            teleport(stepAway)
            delay(2)
        }

        locRepo.del(closed, duration)
        locRepo.change(closed, "loc.inviswall", duration)
        locRepo.add(openedCoords, openedLoc.internalName, duration, openedAngle, closed.shape)
        hooks.forEach { it.afterOpen(this, closed, type) }
    }

    private fun BoundLocInfo.openAngle(): LocAngle = turnAngle(rotations = 1)

    private fun BoundLocInfo.openCoords(): CoordGrid =
        DoorTranslations.translateOpen(coords, shape, angle)

    private fun BoundLocInfo.openStepAway(openedCoords: CoordGrid): CoordGrid {
        if (shape != LocShape.WallDiagonal) {
            return CoordGrid.NULL
        }
        return when (angle) {
            LocAngle.West -> openedCoords.translateX(-1)
            LocAngle.North -> openedCoords.translateZ(1)
            LocAngle.East -> openedCoords.translateX(1)
            LocAngle.South -> openedCoords.translateZ(-1)
        }
    }

    private suspend fun ProtectedAccess.closeDoor(closed: BoundLocInfo, type: ObjectServerType) {
        val sound = type.param(params.closesound)
        soundSynth(sound)

        val closedLoc = type.param(params.next_loc_stage)
        val closedAngle = closed.closeAngle()
        val closedCoords = closed.closeCoords()

        val stepAway = closed.closeStepAway(closedCoords)
        if (coords == closedCoords && stepAway != CoordGrid.NULL) {
            teleport(stepAway)
            delay(2)
        }

        val original = locRepo.findPendingRespawn(closedCoords, closed.layer)
        locRepo.del(closed, DoorConstants.DURATION)
        if (original != null) {
            locRepo.add(original, DoorConstants.DURATION)
        } else {
            locRepo.add(closedCoords, closedLoc.internalName, DoorConstants.DURATION, closedAngle, closed.shape)
        }
    }

    private fun BoundLocInfo.closeAngle(): LocAngle = turnAngle(rotations = -1)

    private fun BoundLocInfo.closeCoords(): CoordGrid =
        DoorTranslations.translateClose(coords, shape, angle)

    private fun BoundLocInfo.closeStepAway(closedCoords: CoordGrid): CoordGrid {
        if (shape != LocShape.WallDiagonal) {
            return CoordGrid.NULL
        }
        return when (angle) {
            LocAngle.West -> closedCoords.translate(1, 1)
            LocAngle.North -> closedCoords.translate(1, -1)
            LocAngle.East -> closedCoords.translate(-1, -1)
            LocAngle.South -> closedCoords.translate(-1, 1)
        }
    }
}
