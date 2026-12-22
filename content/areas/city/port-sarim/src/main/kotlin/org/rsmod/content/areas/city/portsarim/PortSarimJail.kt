package org.rsmod.content.areas.city.portsarim

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc5
import org.rsmod.content.generic.locs.lockpick.WallCrossing
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PortSarimJail @Inject constructor(private val locRepo: LocRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(CELL_DOOR) { mes("The door seems to be fairly well locked.") }
        onOpLoc5(CELL_DOOR) { pickLock(it.loc) }
    }

    private suspend fun ProtectedAccess.pickLock(door: BoundLocInfo) {
        val cell = WallCrossing.across(door.coords, door.coords, door.angleId)
        if (coords != cell) {
            mes("You simply cannot find a way to pick the lock from this side.")
            return
        }
        if (actionDelay < mapClock) {
            arriveDelay()
            spam("You attempt to pick the lock on the door.")
            delay(1)
            anim("seq.human_openingchest_mid")
            soundSynth("synth.locked")
            actionDelay = mapClock + FIRST_ROLL_TICKS
        } else if (actionDelay == mapClock) {
            // UNVERIFIED: every recorded attempt opened the door; the odds match the other cells.
            if (statRandom("stat.thieving", SUCCESS_LOW, SUCCESS_HIGH, invisibleBoost = 0)) {
                walkOut(door, cell)
                return
            }
            spam("You attempt to pick the lock on the door.")
            soundSynth("synth.locked")
            actionDelay = mapClock + RETRY_TICKS
        }
        opLoc5(door)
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
        const val SUCCESS_LOW = 80
        const val SUCCESS_HIGH = 256
    }
}
