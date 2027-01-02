package org.rsmod.content.skills.construction.rooms

import dev.openrune.types.aconverted.SynthType
import jakarta.inject.Inject
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.table.construction.ConstructionCageDoorRow
import org.rsmod.content.generic.locs.doors.DoorTranslations
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class CageDoorActions
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val throneFloors: ThroneFloors,
    private val locRepo: LocRepository,
    private val regions: RegionRegistry,
    private val worldQueues: WorldQueueList,
) : PluginScript() {

    override fun ScriptContext.startup() {
        for (door in ConstructionCageDoorRow.all()) {
            onOpLoc1(door.closed) {
                if (!isInside(it.loc)) return@onOpLoc1
                if (isLocked() && !pohInstance.isOwner(player)) {
                    if (coords != it.loc.coords) forcedWalk(it.loc.coords, crossTiles = 1)
                    mes("The door is locked.")
                } else {
                    leave(door, it.loc)
                }
            }
            onOpLoc2(door.closed) {
                if (isInside(it.loc) && !leavesUnlocked(door, it.loc)) {
                    stepToDoor(it.loc)
                    pickLock(door, it.loc)
                }
            }
            onOpLoc3(door.closed) {
                if (!isInside(it.loc) || leavesUnlocked(door, it.loc)) return@onOpLoc3
                if (pohInstance.isOwner(player)) {
                    leave(door, it.loc, "It's your door so you don't need to force the lock.")
                } else {
                    stepToDoor(it.loc)
                    force(door, it.loc)
                }
            }
        }
    }

    private fun ProtectedAccess.isInside(door: BoundLocInfo): Boolean {
        if (isBehind(door.coords, exitOf(door), coords)) return true
        mes("Why do you want to go in there?")
        return false
    }

    private fun ProtectedAccess.isLocked(): Boolean =
        pohInstance.sessionOf(player)?.challenge != null

    private suspend fun ProtectedAccess.leavesUnlocked(
        door: ConstructionCageDoorRow,
        loc: BoundLocInfo,
    ): Boolean {
        if (isLocked()) return false
        // UNVERIFIED: recorded for the dungeon doors only
        leave(door, loc, "The door is not locked.")
        return true
    }

    private suspend fun ProtectedAccess.leave(
        door: ConstructionCageDoorRow,
        loc: BoundLocInfo,
        message: String? = null,
    ) {
        if (coords != loc.coords) forcedWalk(loc.coords, crossTiles = 1)
        delay(1)
        if (message != null) mes(message)
        stepOut(door, loc)
    }

    private suspend fun ProtectedAccess.stepToDoor(door: BoundLocInfo) {
        if (coords == door.coords) return
        playerWalk(door.coords)
        delay(1)
    }

    private suspend fun ProtectedAccess.pickLock(door: ConstructionCageDoorRow, loc: BoundLocInfo) {
        player.spam("You attempt to pick the lock...")
        anim(
            if (throneFloors.isInPool(player)) "seq.human_picklock_cagedoor_inwater"
            else "seq.human_picklock_cagedoor"
        )
        delay(ATTEMPT_TICKS)
        val lock = door.strength
        val hasLockpick = "obj.lockpick" in inv
        val low = if (hasLockpick) lock.lockpickLow else lock.pickLow
        val high = if (hasLockpick) lock.lockpickHigh else lock.pickHigh
        if (!statRandom("stat.thieving", low, high, invisibleBoost = 0)) {
            player.spam("You fail to pick the lock.")
            soundSynth("synth.unlock")
            soundSynth("synth.locked")
            return
        }
        player.spam("You pick the lock and the door opens.")
        repeat(2) { soundSynth("synth.unlock") }
        TrainingXpSource.note(player, "thieving:poh_cage_door")
        statAdvance("stat.thieving", lock.experience.toDouble())
        openLock(door, loc)
    }

    private suspend fun ProtectedAccess.force(door: ConstructionCageDoorRow, loc: BoundLocInfo) {
        player.spam("You attempt to force the lock...")
        anim(
            if (throneFloors.isInPool(player)) "seq.human_forcelock_cagedoor_inwater"
            else "seq.human_forcelock_cagedoor"
        )
        delay(ATTEMPT_TICKS)
        val lock = door.strength
        if (!statRandom("stat.strength", lock.forceLow, lock.forceHigh, invisibleBoost = 0)) {
            player.spam("You fail to force the lock.")
            soundSynth("synth.poh_forcedoor")
            soundSynth("synth.locked")
            return
        }
        player.spam("You force the lock and the door opens.")
        soundSynth("synth.poh_forcedoor")
        soundSynth("synth.unlock")
        TrainingXpSource.note(player, "construction:poh_cage_door")
        statAdvance("stat.strength", lock.experience.toDouble())
        openLock(door, loc)
    }

    private suspend fun ProtectedAccess.openLock(door: ConstructionCageDoorRow, loc: BoundLocInfo) {
        // Live reports the open lock but never lets anyone out of the pool this way.
        if (!throneFloors.isInPool(player)) stepOut(door, loc)
    }

    private suspend fun ProtectedAccess.stepOut(door: ConstructionCageDoorRow, loc: BoundLocInfo) {
        val region = pohInstance.sessionOf(player)?.region ?: return
        val closed = LocInfo(loc.layer, loc.coords, loc.entity)
        if (locRepo.findAll(loc.coords).none { it == closed }) return
        val exit = exitOf(loc)
        soundSynth(SynthType(door.openSound))
        val leaf = LocEntity(door.open.id, loc.shapeId, loc.turnAngle(1).id)
        val open = LocInfo(loc.layer, exit, leaf)
        locRepo.add(loc.coords, "loc.inviswall", Int.MAX_VALUE, loc.angle, loc.shape)
        locRepo.add(open, Int.MAX_VALUE)
        worldQueues.add(OPEN_TICKS) {
            if (regions.isValid(region.slot, region.uid)) {
                locRepo.add(closed, Int.MAX_VALUE)
                locRepo.del(open, Int.MAX_VALUE)
            }
        }
        forcedWalk(exit, crossTiles = 1)
    }

    private fun exitOf(door: BoundLocInfo): CoordGrid =
        DoorTranslations.translateOpen(door.coords, door.shape, door.angle)

    internal companion object {
        private const val ATTEMPT_TICKS = 4
        private const val OPEN_TICKS = 2

        fun isBehind(door: CoordGrid, exit: CoordGrid, coords: CoordGrid): Boolean {
            val outwardX = (coords.x - door.x) * (exit.x - door.x)
            val outwardZ = (coords.z - door.z) * (exit.z - door.z)
            return outwardX + outwardZ <= 0
        }
    }
}
