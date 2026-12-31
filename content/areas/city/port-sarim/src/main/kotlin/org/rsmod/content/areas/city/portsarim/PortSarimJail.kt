package org.rsmod.content.areas.city.portsarim

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc5
import org.rsmod.content.generic.locs.doors.DoorTranslations
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.pickFailures by intVarBit("varbit.port_sarim_jail_failures")

class PortSarimJail @Inject constructor(private val locRepo: LocRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(CELL_DOOR) { mes("The door seems to be fairly well locked.") }
        onOpLoc5(CELL_DOOR) { pickLock(it.loc) }
    }

    private suspend fun ProtectedAccess.pickLock(door: BoundLocInfo) {
        val cell = DoorTranslations.translateOpen(door.coords, door.shape, door.angle)
        if (coords != cell) {
            mes("You simply cannot find a way to pick the lock from this side.")
            return
        }
        if (actionDelay < mapClock) {
            player.pickFailures = 0
            spam("You attempt to pick the lock on the door.")
            delay(1)
            anim("seq.human_openingchest_mid")
            soundSynth("synth.locked")
            actionDelay = mapClock + FIRST_ROLL_TICKS
        } else if (actionDelay == mapClock) {
            if (picksLock()) {
                walkOut(door, cell)
                return
            }
            statAdvance("stat.thieving", FAIL_XP)
            player.pickFailures = minOf(player.pickFailures + 1, MAX_FAILURES)
            spam("You attempt to pick the lock on the door.")
            soundSynth("synth.locked")
            actionDelay = mapClock + RETRY_TICKS
        }
        opLoc5(door)
    }

    /** Every failure eases the lock until the fourth attempt, which has the best odds. */
    private fun ProtectedAccess.picksLock(): Boolean {
        val lockpick = "obj.lockpick" in inv
        val low = (if (lockpick) LOCKPICK_LOW else 0) + player.pickFailures * FAILURE_LOW
        val high = (if (lockpick) LOCKPICK_HIGH else BASE_HIGH) + player.pickFailures * FAILURE_HIGH
        return statRandom("stat.thieving", low, high, invisibleBoost = 0)
    }

    private suspend fun ProtectedAccess.walkOut(door: BoundLocInfo, cell: CoordGrid) {
        spam("You pick the lock on the prison door.")
        resetAnim()
        delay(1)
        locRepo.add(door.coords, "loc.inviswall", OPEN_TICKS, door.angle, door.shape)
        locRepo.add(cell, OPEN_DOOR, OPEN_TICKS, door.turnAngle(rotations = 1), door.shape)
        soundSynth("synth.chest_open")
        soundSynth("synth.iron_door_open")
        statAdvance("stat.thieving", PICK_XP)
        forcedWalk(door.coords, crossTiles = 1)
    }

    private companion object {
        const val CELL_DOOR = "loc.port_sarim_jaildoor"
        const val OPEN_DOOR = "loc.port_sarim_jaildoor_inactive"
        const val FIRST_ROLL_TICKS = 10
        const val RETRY_TICKS = 11
        const val OPEN_TICKS = 2
        const val PICK_XP = 3.8
        const val FAIL_XP = 0.5
        const val MAX_FAILURES = 3
        const val BASE_HIGH = 100
        const val LOCKPICK_LOW = 60
        const val LOCKPICK_HIGH = 300
        const val FAILURE_LOW = 70
        const val FAILURE_HIGH = 75
    }
}
