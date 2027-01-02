package org.rsmod.content.skills.construction.rooms

import dev.openrune.types.ObjectServerType
import dev.openrune.types.aconverted.SynthType
import jakarta.inject.Inject
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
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
                onOpLoc1(closed) { openUnlessLocked(door, it.loc) }
                onOpLoc2(closed) { pickLock(door, it.loc) }
                onOpLoc3(closed) { force(door, it.loc) }
            }
            onOpLoc1(door.openL) { swing(door, it.loc) }
            onOpLoc1(door.openR) { swing(door, it.loc) }
        }
    }

    private fun ProtectedAccess.openUnlessLocked(
        door: ConstructionDungeonDoorRow,
        loc: BoundLocInfo,
    ) {
        if (inChallenge() && !pohInstance.isOwner(player)) {
            mes("The door is locked.")
            soundSynth("synth.locked")
        } else {
            swing(door, loc)
        }
    }

    private fun ProtectedAccess.opensUnlocked(
        door: ConstructionDungeonDoorRow,
        loc: BoundLocInfo,
    ): Boolean {
        if (inChallenge()) return false
        mes("The door is not locked.")
        swing(door, loc)
        return true
    }

    private fun ProtectedAccess.inChallenge(): Boolean =
        pohInstance.sessionOf(player)?.challenge != null

    private fun ProtectedAccess.swing(door: ConstructionDungeonDoorRow, loc: BoundLocInfo) {
        val session = pohInstance.sessionOf(player) ?: return
        soundSynth(SynthType(door.sound))
        doors.toggleForNow(LocInfo(loc.layer, loc.coords, loc.entity), session)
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
    ) {
        if (refusedInBuildingMode() || opensUnlocked(door, loc)) return
        player.spam("You attempt to pick the lock...")
        anim(PICK_ANIM)
        delay(ATTEMPT_TICKS)
        val hasLockpick = LOCKPICK in inv
        val low = if (hasLockpick) door.lockpickLow else door.pickLow
        val high = if (hasLockpick) door.lockpickHigh else door.pickHigh
        if (!statRandom(THIEVING, low, high, invisibleBoost = 0)) {
            // UNVERIFIED: wording
            player.spam("You fail to pick the lock.")
            soundSynth("synth.pick_lock", delay = 5)
            soundSynth("synth.locked")
            return
        }
        player.spam("You pick the lock and the door opens.")
        soundSynth("synth.pick_lock", delay = 5)
        soundSynth("synth.unlock")
        TrainingXpSource.note(player, "thieving:poh_door")
        statAdvance(THIEVING, door.experience.toDouble())
        swing(door, loc)
    }

    // UNVERIFIED: wording, taken from the cage door
    private suspend fun ProtectedAccess.force(
        door: ConstructionDungeonDoorRow,
        loc: BoundLocInfo,
    ) {
        if (refusedInBuildingMode() || opensUnlocked(door, loc)) return
        player.spam("You attempt to force the lock...")
        anim(FORCE_ANIM)
        delay(ATTEMPT_TICKS)
        if (!statRandom(STRENGTH, door.forceLow, door.forceHigh, invisibleBoost = 0)) {
            player.spam("You fail to force the lock.")
            return
        }
        player.spam("You force the lock and the door opens.")
        soundSynth("synth.poh_forcedoor")
        TrainingXpSource.note(player, "construction:poh_door")
        statAdvance(STRENGTH, door.experience.toDouble())
        swing(door, loc)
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
        const val FORCE_ANIM = "seq.human_forcelock_cagedoor"
        const val ATTEMPT_TICKS = 1
        const val WORLD_DOOR_TICKS = 500
    }
}
