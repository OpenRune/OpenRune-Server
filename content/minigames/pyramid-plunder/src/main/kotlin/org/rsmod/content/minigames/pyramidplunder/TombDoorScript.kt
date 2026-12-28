package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.table.PyramidPlunderRoomRow
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TombDoorScript
@Inject
constructor(
    private val runs: PlunderRuns,
    private val doors: PlunderDoors,
    private val invisibleLevels: InvisibleLevels,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.ntk_tomb_door1") { openDoor(0, it.loc) }
        onOpLoc1("loc.ntk_tomb_door2") { openDoor(1, it.loc) }
        onOpLoc1("loc.ntk_tomb_door3") { openDoor(2, it.loc) }
        onOpLoc1("loc.ntk_tomb_door4") { openDoor(3, it.loc) }
    }

    private suspend fun ProtectedAccess.openDoor(door: Int, loc: BoundLocInfo) {
        val room = player.plunderRoom ?: return
        arriveDelay()
        val next = PlunderRooms.after(room)
        if (next == null) {
            with(runs) { leave() }
            return
        }
        faceLoc(loc)
        if (!player.isDoorOpened(door) && !pickLock(door, room)) return
        if (!leadsOnwards(player, door, room)) {
            // UNVERIFIED: the wiki gives no message for this, nor for a level that is too low.
            mes("This door leads to a dead end.")
            return
        }
        if (statBase(THIEVING) < next.level) {
            mes("You need a Thieving level of ${next.level} to enter the next room.")
            return
        }
        with(runs) { enterRoom(next) }
    }

    private suspend fun ProtectedAccess.pickLock(door: Int, room: PyramidPlunderRoomRow): Boolean {
        val hasLockpick = LOCKPICKS.any { it in inv }
        spam("You attempt to pick the lock.")
        // UNVERIFIED: the wiki covers the odds and experience, not the animation and timing.
        anim(PICK_ANIM)
        soundSynth("synth.rt_picklock")
        delay(PICK_TICKS)
        val low = if (hasLockpick) LOCKPICK_LOW else PICK_LOW
        val high = if (hasLockpick) LOCKPICK_HIGH else PICK_HIGH
        val harder = room.number - 1
        if (!statRandom(THIEVING, low - harder, high - harder, invisibleLevels)) {
            spam("You fail to pick the lock.")
            return false
        }
        spam("You manage to pick the lock.")
        statAdvance(THIEVING, if (hasLockpick) room.doorXp / 2.0 else room.doorXp.toDouble())
        player.setDoorOpened(door, true)
        return true
    }

    /** Whoever has already opened three dead ends gets through the fourth door regardless. */
    private fun leadsOnwards(player: Player, door: Int, room: PyramidPlunderRoomRow): Boolean =
        door == doors.tombDoor(room.number) ||
            (0 until PlunderDoors.DOORS).all(player::isDoorOpened)

    private companion object {
        val LOCKPICKS = listOf("obj.lockpick", "obj.kr_hairclip")
        const val PICK_ANIM = "seq.human_picklock_chest"
        const val PICK_TICKS = 3
        const val PICK_LOW = 130
        const val PICK_HIGH = 220
        const val LOCKPICK_LOW = 160
        const val LOCKPICK_HIGH = 250
    }
}
