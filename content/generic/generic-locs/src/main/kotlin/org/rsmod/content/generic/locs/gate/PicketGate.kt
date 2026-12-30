package org.rsmod.content.generic.locs.gate

import dev.openrune.ParamReferences.param
import dev.openrune.ServerCacheManager
import dev.openrune.types.ObjectServerType
import jakarta.inject.Inject
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.hook.DoorGateHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpContentLoc1
import org.rsmod.content.generic.locs.doors.swingDoorThrough
import org.rsmod.content.generic.locs.gate.GateTranslations.leftGateClose
import org.rsmod.content.generic.locs.gate.GateTranslations.leftGateOpen
import org.rsmod.content.generic.locs.gate.GateTranslations.leftGateRightPair
import org.rsmod.content.generic.locs.gate.GateTranslations.rightGateClose
import org.rsmod.content.generic.locs.gate.GateTranslations.rightGateOpen
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.map.util.Translation
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PicketGate
@Inject
constructor(
    private val locRepo: LocRepository,
    private val hooks: Set<@JvmSuppressWildcards DoorGateHook> = emptySet(),
) : PluginScript() {
    private val openDuration = param<Int>("door_open_duration")
    private val openOffsetX = param<Int>("gate_open_offset_x")
    private val openOffsetZ = param<Int>("gate_open_offset_z")
    private val openAngle = param<Int>("gate_open_angle")

    override fun ScriptContext.startup() {
        onOpContentLoc1("content.closed_left_picketgate") { openLeftGate(it.loc, it.type) }
        onOpContentLoc1("content.closed_right_picketgate") { openRightGate(it.loc, it.type) }
        onOpContentLoc1("content.opened_left_picketgate") { closeLeftGate(it.loc, it.type) }
        onOpContentLoc1("content.opened_right_picketgate") { closeRightGate(it.loc, it.type) }
    }

    private suspend fun ProtectedAccess.openLeftGate(left: BoundLocInfo, type: ObjectServerType) {
        for (hook in hooks) {
            if (!hook.beforeOpen(this, left, type)) {
                return
            }
        }
        val duration = type.paramOrNull(openDuration) ?: GateConstants.DURATION
        val sound = type.param(params.opensound)

        val right =
            locRepo.findExact(
                coords = left.coords + leftGateRightPair(left.shape, left.angle),
                content = "content.closed_right_picketgate",
                shape = left.shape,
            )

        swingDoorThrough(left) {
            soundSynth(sound)
            openGatePair(left.toInfo(), right, duration)
        }
        for (hook in hooks) {
            hook.afterOpen(this, left, type)
        }
    }

    private suspend fun ProtectedAccess.openRightGate(right: BoundLocInfo, type: ObjectServerType) {
        for (hook in hooks) {
            if (!hook.beforeOpen(this, right, type)) {
                return
            }
        }
        val duration = type.paramOrNull(openDuration) ?: GateConstants.DURATION
        val sound = type.param(params.opensound)

        val left =
            locRepo.findExact(
                coords = right.coords - leftGateRightPair(right.shape, right.angle),
                content = "content.closed_left_picketgate",
                shape = right.shape,
            )

        swingDoorThrough(right) {
            soundSynth(sound)
            openGatePair(left, right.toInfo(), duration)
        }
        for (hook in hooks) {
            hook.afterOpen(this, right, type)
        }
    }

    private fun ProtectedAccess.openGatePair(
        left: LocInfo?,
        right: LocInfo?,
        duration: Int,
    ) {
        left?.let { openGateHalf(it, isLeft = true, duration) }
        right?.let { openGateHalf(it, isLeft = false, duration) }
    }

    private fun ProtectedAccess.openGateHalf(closed: LocInfo, isLeft: Boolean, duration: Int) {
        val leaf = openLeaf(closed, isLeft) ?: return
        locRepo.add(closed.coords, "loc.inviswall", duration, closed.angle, closed.shape)
        locRepo.add(leaf.coords, leaf.loc, duration, leaf.angle, closed.shape)
    }

    private fun ProtectedAccess.closeLeftGate(left: BoundLocInfo, type: ObjectServerType) {
        val sound = type.param(params.closesound)
        soundSynth(sound)

        val right =
            locRepo.findExact(
                coords = left.coords + leftGateRightPair(left.shape, left.angle),
                content = "content.opened_right_picketgate",
                shape = left.shape,
            )

        closeGatePair(left.toInfo(), right)
    }

    private fun ProtectedAccess.closeRightGate(right: BoundLocInfo, type: ObjectServerType) {
        val sound = type.param(params.closesound)
        soundSynth(sound)

        val left =
            locRepo.findExact(
                coords = right.coords - leftGateRightPair(right.shape, right.angle),
                content = "content.opened_left_picketgate",
                shape = right.shape,
            )

        closeGatePair(left, right.toInfo())
    }

    private fun ProtectedAccess.closeGatePair(left: LocInfo?, right: LocInfo?) {
        left?.let { locRepo.del(it, GateConstants.DURATION) }
        right?.let { locRepo.del(it, GateConstants.DURATION) }
        left?.let {
            restoreGateHalf(
                open = it,
                fallbackTranslation = leftGateClose(it.shape, it.angle),
            )
        }
        right?.let {
            restoreGateHalf(
                open = it,
                fallbackTranslation = rightGateClose(it.shape, it.angle),
            )
        }
    }

    private fun ProtectedAccess.restoreGateHalf(
        open: LocInfo,
        fallbackTranslation: Translation,
    ) {
        val original =
            locRepo.findPendingRespawn(open.layer) { closed -> openedLeafMatches(closed, open) }
                ?: locRepo.findPendingRespawn(open.coords + fallbackTranslation, open.layer)
        if (original != null) {
            locRepo.add(original, GateConstants.DURATION)
            return
        }
        val closedLoc = locParamOrNull(open, params.next_loc_stage) ?: return
        locRepo.add(
            open.coords + fallbackTranslation,
            closedLoc.internalName,
            GateConstants.DURATION,
            open.turnAngle(rotations = -3),
            open.shape,
        )
    }

    private fun openLeaf(closed: LocInfo, isLeft: Boolean): OpenLeaf? {
        val type = ServerCacheManager.getObject(closed.id) ?: return null
        val openedLoc = type.paramOrNull(params.next_loc_stage) ?: return null
        val offsetX = type.paramOrNull(openOffsetX)
        val offsetZ = type.paramOrNull(openOffsetZ)
        val angleId = type.paramOrNull(openAngle)
        val coords =
            if (offsetX != null && offsetZ != null) {
                closed.coords.translate(offsetX, offsetZ)
            } else {
                val translation =
                    if (isLeft) {
                        leftGateOpen(closed.shape, closed.angle)
                    } else {
                        rightGateOpen(closed.shape, closed.angle)
                    }
                closed.coords + translation
            }
        val angle = angleId?.let { LocAngle[it] } ?: closed.turnAngle(rotations = 3)
        return OpenLeaf(openedLoc.internalName, coords, angle)
    }

    private fun openedLeafMatches(closed: LocInfo, open: LocInfo): Boolean {
        val type = ServerCacheManager.getObject(closed.id) ?: return false
        val openedLoc = type.paramOrNull(params.next_loc_stage) ?: return false
        if (openedLoc.id != open.id) {
            return false
        }
        val offsetX = type.paramOrNull(openOffsetX) ?: return false
        val offsetZ = type.paramOrNull(openOffsetZ) ?: return false
        val angleId = type.paramOrNull(openAngle) ?: return false
        if (closed.coords.translate(offsetX, offsetZ) != open.coords) {
            return false
        }
        return LocAngle[angleId] == open.angle
    }

    private fun BoundLocInfo.toInfo(): LocInfo = LocInfo(layer, coords, entity)

    private data class OpenLeaf(val loc: String, val coords: CoordGrid, val angle: LocAngle)
}
