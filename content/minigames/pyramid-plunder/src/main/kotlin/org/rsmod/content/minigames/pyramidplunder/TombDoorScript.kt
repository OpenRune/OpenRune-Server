package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.repo.world.WorldRepository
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
    private val worldRepo: WorldRepository,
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
        val next = PlunderRooms.after(room)
        if (next == null) {
            arriveDelay()
            with(runs) { leave() }
            return
        }
        faceLoc(loc)
        if (statBase(THIEVING) < next.level) {
            mesbox("You require a Thieving skill of ${next.level} to open this door.")
            return
        }
        val openedBefore = player.isDoorOpened(door)
        if (!openedBefore) {
            if (!pickLock(door, loc, room)) return
            delay(OPEN_TICKS)
        }
        if (leadsOnwards(player, door, room)) {
            with(runs) { enterRoom(next) }
        } else if (openedBefore) {
            mes("You've already opened this door and it leads to a dead end.")
        } else {
            mes("This door leads to a dead end.")
        }
    }

    private fun ProtectedAccess.pickLock(
        door: Int,
        loc: BoundLocInfo,
        room: PyramidPlunderRoomRow,
    ): Boolean {
        val hasLockpick = LOCKPICKS.any { it in inv }
        spam(
            if (hasLockpick) {
                "You use your lockpick and attempt to open the door."
            } else {
                "You attempt to open the door. Lockpicks would make it easier..."
            }
        )
        anim("seq.human_pickuptable")
        soundSynth("synth.stone_door_locked")
        val low = if (hasLockpick) LOCKPICK_LOW else PICK_LOW
        val high = if (hasLockpick) LOCKPICK_HIGH else PICK_HIGH
        val harder = room.number - 1
        if (!statRandom(THIEVING, low - harder, high - harder, invisibleLevels)) {
            spam("Your attempt fails.")
            return false
        }
        player.setDoorOpened(door, true)
        TrainingXpSource.note(player, "thieving:pyramid_door")
        statAdvance(THIEVING, if (hasLockpick) room.doorXp / 2.0 else room.doorXp.toDouble())
        locAnim(worldRepo, loc, "seq.ntk_tomb_door")
        soundArea(worldRepo, loc.coords, "synth.coffin_open")
        return true
    }

    /** Whoever has already opened three dead ends gets through the fourth door regardless. */
    private fun leadsOnwards(player: Player, door: Int, room: PyramidPlunderRoomRow): Boolean =
        door == doors.tombDoor(room.number) ||
            (0 until PlunderDoors.DOORS).all(player::isDoorOpened)

    private companion object {
        val LOCKPICKS = listOf("obj.lockpick", "obj.kr_hairclip")
        const val OPEN_TICKS = 3
        const val PICK_LOW = 130
        const val PICK_HIGH = 220
        const val LOCKPICK_LOW = 160
        const val LOCKPICK_HIGH = 250
    }
}
