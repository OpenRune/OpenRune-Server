package org.rsmod.content.skills.construction.rooms

import dev.openrune.types.ObjectServerType
import jakarta.inject.Inject
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.table.construction.ConstructionDungeonDoorRow
import org.rsmod.content.skills.construction.PohDoors
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class DoorActions
@Inject
constructor(private val doors: PohDoors, private val pohInstance: PohInstance) : PluginScript() {
    override fun ScriptContext.startup() {
        for (leaf in PohDoors.STYLE_LEAVES.values.flatMap { it.toList() }) {
            onOpLoc1(leaf.closed) { open(it.loc, it.type) }
            onOpLoc1(leaf.open) { close(it.loc, it.type) }
        }
        for (door in ConstructionDungeonDoorRow.all()) {
            for (closed in listOf(door.closedL, door.closedR)) {
                onOpLoc1(closed) { openUnlessLocked(it.loc, it.type) }
                onOpLoc2(closed) { pickLock(door, it.loc, it.type) }
                onOpLoc3(closed) { force(door, it.loc, it.type) }
            }
            onOpLoc1(door.openL) { close(it.loc, it.type) }
            onOpLoc1(door.openR) { close(it.loc, it.type) }
        }
    }

    private fun ProtectedAccess.openUnlessLocked(loc: BoundLocInfo, type: ObjectServerType) {
        if (pohInstance.isOwner(player)) open(loc, type) else mes("The door is locked.")
    }

    private fun ProtectedAccess.open(loc: BoundLocInfo, type: ObjectServerType) {
        soundSynth(type.param(params.opensound))
        toggle(loc)
    }

    private fun ProtectedAccess.close(loc: BoundLocInfo, type: ObjectServerType) {
        if (pohInstance.isInHouse(player) && !pohInstance.isOwner(player)) {
            // UNVERIFIED: wording
            mes("Only the host can close the doors.")
            return
        }
        soundSynth(type.param(params.closesound))
        toggle(loc)
    }

    private fun ProtectedAccess.toggle(loc: BoundLocInfo) {
        val duration = if (pohInstance.isInHouse(player)) Int.MAX_VALUE else WORLD_DOOR_TICKS
        doors.toggle(LocInfo(loc.layer, loc.coords, loc.entity), duration)
    }

    private suspend fun ProtectedAccess.pickLock(
        door: ConstructionDungeonDoorRow,
        loc: BoundLocInfo,
        type: ObjectServerType,
    ) {
        if (refusedInBuildingMode()) return
        player.spam("You attempt to pick the lock...")
        anim(PICK_ANIM)
        delay(PICK_TICKS)
        val hasLockpick = LOCKPICK in inv
        val low = if (hasLockpick) door.lockpickLow else door.pickLow
        val high = if (hasLockpick) door.lockpickHigh else door.pickHigh
        if (!statRandom(THIEVING, low, high, invisibleBoost = 0)) {
            // UNVERIFIED: wording
            player.spam("You fail to pick the lock.")
            return
        }
        player.spam("You pick the lock and the door opens.")
        soundSynth("synth.unlock")
        statAdvance(THIEVING, door.experience.toDouble())
        open(loc, type)
    }

    // UNVERIFIED: animation and wording
    private suspend fun ProtectedAccess.force(
        door: ConstructionDungeonDoorRow,
        loc: BoundLocInfo,
        type: ObjectServerType,
    ) {
        if (refusedInBuildingMode()) return
        mes("You attempt to force the door.")
        anim(FORCE_ANIM)
        delay(ATTEMPT_TICKS)
        if (!statRandom(STRENGTH, door.forceLow, door.forceHigh, invisibleBoost = 0)) {
            mes("You fail to force the door.")
            return
        }
        mes("You force the door open.")
        statAdvance(STRENGTH, door.experience.toDouble())
        open(loc, type)
    }

    private fun ProtectedAccess.refusedInBuildingMode(): Boolean {
        if (!player.pohBuildingMode) return false
        mes("You can't do this in building mode.")
        return true
    }

    private companion object {
        const val THIEVING = "stat.thieving"
        const val STRENGTH = "stat.strength"
        const val LOCKPICK = "obj.lockpick"
        const val PICK_ANIM = "seq.human_picklock_cagedoor"
        const val FORCE_ANIM = "seq.human_unarmedkick"
        const val PICK_TICKS = 1
        const val ATTEMPT_TICKS = 3
        const val WORLD_DOOR_TICKS = 500
    }
}
