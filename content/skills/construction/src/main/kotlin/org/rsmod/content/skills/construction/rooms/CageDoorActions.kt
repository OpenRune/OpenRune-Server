package org.rsmod.content.skills.construction.rooms

import jakarta.inject.Inject
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.table.construction.ConstructionCageDoorRow
import org.rsmod.content.generic.locs.doors.DoorTranslations
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The door of the cage in an oubliette, which only opens for those who want to get out. */
internal class CageDoorActions
@Inject
constructor(private val pohInstance: PohInstance, private val locRepo: LocRepository) :
    PluginScript() {

    override fun ScriptContext.startup() {
        for (door in ConstructionCageDoorRow.all()) {
            onOpLoc1(door.closed) { if (isInside(it.loc)) mes("The door is locked.") }
            onOpLoc2(door.closed) { if (isInside(it.loc)) pickLock(door, it.loc) }
            onOpLoc3(door.closed) { if (isInside(it.loc)) force(door, it.loc) }
        }
    }

    private fun ProtectedAccess.isInside(door: BoundLocInfo): Boolean {
        if (isBehind(door.coords, exitOf(door), coords)) return true
        mes("Why do you want to go in there?")
        return false
    }

    private suspend fun ProtectedAccess.pickLock(door: ConstructionCageDoorRow, loc: BoundLocInfo) {
        player.spam("You attempt to pick the lock...")
        anim("seq.human_picklock_cagedoor")
        delay(ATTEMPT_TICKS)
        val lock = door.strength
        val hasLockpick = "obj.lockpick" in inv
        val low = if (hasLockpick) lock.lockpickLow else lock.pickLow
        val high = if (hasLockpick) lock.lockpickHigh else lock.pickHigh
        if (!statRandom("stat.thieving", low, high, invisibleBoost = 0)) {
            // UNVERIFIED: wording
            player.spam("You fail to pick the lock.")
            return
        }
        player.spam("You pick the lock and the door opens.")
        soundSynth("synth.unlock")
        statAdvance("stat.thieving", lock.experience.toDouble())
        stepOut(door, loc)
    }

    private suspend fun ProtectedAccess.force(door: ConstructionCageDoorRow, loc: BoundLocInfo) {
        if (pohInstance.isOwner(player)) {
            mes("It's your door so you don't need to force the lock.")
            stepOut(door, loc)
            return
        }
        // UNVERIFIED: wording and animation
        player.spam("You attempt to force the lock...")
        anim("seq.human_unarmedkick")
        delay(ATTEMPT_TICKS)
        val lock = door.strength
        if (!statRandom("stat.strength", lock.forceLow, lock.forceHigh, invisibleBoost = 0)) {
            player.spam("You fail to force the lock.")
            return
        }
        player.spam("You force the lock and the door opens.")
        statAdvance("stat.strength", lock.experience.toDouble())
        stepOut(door, loc)
    }

    private fun ProtectedAccess.stepOut(door: ConstructionCageDoorRow, loc: BoundLocInfo) {
        val closed = LocInfo(loc.layer, loc.coords, loc.entity)
        if (locRepo.findAll(loc.coords).none { it == closed }) return
        val exit = exitOf(loc)
        soundSynth(door.closed.param(params.opensound))
        locRepo.add(loc.coords, "loc.inviswall", OPEN_TICKS, loc.angle, loc.shape) {
            locRepo.add(closed, Int.MAX_VALUE)
        }
        @Suppress("DEPRECATION")
        locRepo.add(exit, door.open, OPEN_TICKS, loc.turnAngle(1), loc.shape)
        teleport(exit)
    }

    private fun exitOf(door: BoundLocInfo): CoordGrid =
        DoorTranslations.translateOpen(door.coords, door.shape, door.angle)

    internal companion object {
        private const val ATTEMPT_TICKS = 4
        private const val OPEN_TICKS = 2

        /** Whether [coords] are on the side of the door the cage is on, next to it or not. */
        fun isBehind(door: CoordGrid, exit: CoordGrid, coords: CoordGrid): Boolean {
            val outwardX = (coords.x - door.x) * (exit.x - door.x)
            val outwardZ = (coords.z - door.z) * (exit.z - door.z)
            return outwardX + outwardZ <= 0
        }
    }
}
