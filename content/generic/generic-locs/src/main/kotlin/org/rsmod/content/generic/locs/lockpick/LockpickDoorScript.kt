package org.rsmod.content.generic.locs.lockpick

import dev.openrune.types.aconverted.SynthType
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseHitpointsLvl
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.table.LockpickDoorsRow
import org.rsmod.content.generic.locs.doors.doorCrossing
import org.rsmod.content.generic.locs.doors.swingThrough
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Doors that stay locked from outside until a player picks them, and open freely from inside. */
class LockpickDoorScript
@Inject
constructor(private val locRepo: LocRepository, private val passes: Set<LockedDoorPass>) :
    PluginScript() {
    override fun ScriptContext.startup() {
        for (door in LockpickDoorsRow.all()) {
            for (op in 1..5) {
                when (door.loc.actions.getOpOrNull(op - 1)?.lowercase()) {
                    "open" -> bind(op, door) { open(door, it) }
                    "pick-lock",
                    "picklock" -> bind(op, door) { pickLock(door, it) }
                }
            }
        }
    }

    private fun ScriptContext.bind(
        op: Int,
        door: LockpickDoorsRow,
        action: suspend ProtectedAccess.(BoundLocInfo) -> Unit,
    ) {
        when (op) {
            1 -> onOpLoc1(door.loc) { action(it.loc) }
            2 -> onOpLoc2(door.loc) { action(it.loc) }
            3 -> onOpLoc3(door.loc) { action(it.loc) }
            4 -> onOpLoc4(door.loc) { action(it.loc) }
            else -> onOpLoc5(door.loc) { action(it.loc) }
        }
    }

    private suspend fun ProtectedAccess.open(door: LockpickDoorsRow, loc: BoundLocInfo) {
        if (!isInside(door, loc) && passes.none { it.opens(player, door.loc) }) {
            mes("The door is locked.")
            soundSynth("synth.locked")
            return
        }
        spam("You go through the door.")
        walkThrough(door, loc)
    }

    private suspend fun ProtectedAccess.pickLock(door: LockpickDoorsRow, loc: BoundLocInfo) {
        if (isInside(door, loc)) {
            mes("The door is already unlocked.")
            walkThrough(door, loc)
            return
        }
        if (statBase(THIEVING) < door.level) {
            mes("You need a Thieving level of ${door.level} to pick this lock.")
            return
        }
        if (door.needsLockpick && LOCKPICK !in inv) {
            mes("You need a lockpick for this lock.")
            return
        }
        spam("You attempt to pick the lock.")
        springTrap(door)
        if (!statRandom(THIEVING, door.lockLow, door.lockHigh, invisibleBoost = 0)) {
            mes("You fail to pick the lock.")
            return
        }
        mes("You manage to pick the lock.")
        soundSynth("synth.locked")
        statAdvance(THIEVING, door.xpTenths / 10.0)
        walkThrough(door, loc)
    }

    private suspend fun ProtectedAccess.walkThrough(door: LockpickDoorsRow, loc: BoundLocInfo) {
        if (door.exit != WALK_THROUGH) {
            telejump(door.exit)
            return
        }
        swingThrough(locRepo, loc, door.openLeafGameval, SynthType(door.openSound))
    }

    /** A sprung trap hurts but does not end the attempt. */
    private fun ProtectedAccess.springTrap(door: LockpickDoorsRow) {
        val low = door.trapLow ?: return
        val high = door.trapHigh ?: return
        if (statRandom(THIEVING, low, high, invisibleBoost = 0)) return
        // UNVERIFIED: no recording springs a trap, so it has no message.
        val hitpoints = if (door.trapOfMaxHitpoints) player.baseHitpointsLvl else player.hitpoints
        val damage = hitpoints * door.trapDamagePercent / 100
        if (damage > 0) takeInstantHit(HitType.Typeless, damage)
    }

    private fun ProtectedAccess.isInside(door: LockpickDoorsRow, loc: BoundLocInfo): Boolean {
        val (near, _) = doorCrossing(coords, loc.coords, loc.shape, loc.angle)
        return (near == loc.coords) == door.ownTileInside
    }

    private companion object {
        const val THIEVING = "stat.thieving"
        const val LOCKPICK = "obj.lockpick"
        val WALK_THROUGH = CoordGrid(0, 0, 0)
    }
}
