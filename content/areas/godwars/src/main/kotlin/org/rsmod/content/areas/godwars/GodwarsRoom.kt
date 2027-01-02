package org.rsmod.content.areas.godwars

import jakarta.inject.Inject
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

/**
 * A general's room behind its big door. Every entry costs [REQUIRED_KILLCOUNT] kills of the god's
 * followers, or an ecumenical key when the player has too few.
 */
public abstract class GodwarsRoom(
    registry: BossInstanceRegistry,
    private val door: String,
    private val altar: String,
    private val counter: String,
    private val god: String,
) : InstanceScript(registry) {
    @field:Inject private lateinit var locRepo: LocRepository

    @field:Inject private lateinit var worldRepo: WorldRepository

    override fun ScriptContext.configure() {
        onEnterObject { enterPublic(it) }
        onOpLoc2(door) { if (canPayForEntry()) defaultInstanceEntry() }
        onOpLoc3(door) { peek() }
        onOpLoc2(altar) { defaultLeaveFlow() }
    }

    private suspend fun ProtectedAccess.enterPublic(door: BoundLocInfo) {
        if (manager.sessionForPlayer(player) != null) {
            defaultLeaveFlow()
            return
        }
        if (!canPayForEntry()) return
        showOpenDoor(door, door.coords, DOOR_OPEN_TICKS)
        worldRepo.soundArea(door.coords, "synth.iron_door_open", radius = DOOR_SOUND_RADIUS)
        delay(1)
        enterPublicRoom(area())
        val room = manager.sessionForPlayer(player) ?: return
        val roomDoor = manager.resolveCoord(room, door.coords) ?: return
        showOpenDoor(door, roomDoor, ROOM_DOOR_OPEN_TICKS)
    }

    private fun showOpenDoor(door: BoundLocInfo, coords: CoordGrid, ticks: Int) {
        locRepo.add(coords, OPEN_DOOR, ticks, door.angle, door.shape)
        val wallAngle = LocAngle[(door.angle.id + 1) and 0x3]
        locRepo.add(coords, OPEN_DOOR_WALL, ticks, wallAngle, LocShape.WallStraight)
    }

    private fun ProtectedAccess.peek() {
        val room = manager.sessionsForKey(key).firstOrNull { it.isServerOwned }
        // UNVERIFIED: the wording when someone is inside.
        val adventurers =
            when (val count = room?.occupants?.size ?: 0) {
                0 -> "no adventurers"
                1 -> "1 adventurer"
                else -> "$count adventurers"
            }
        mes("You peek inside the door and see $adventurers in the room.")
    }

    private fun ProtectedAccess.canPayForEntry(): Boolean {
        if (player.vars[counter] >= REQUIRED_KILLCOUNT || ECUMENICAL_KEY in inv) return true
        refuseEntry()
        return false
    }

    private fun ProtectedAccess.refuseEntry() {
        mes(
            "This door is locked by the power of $god! You will need to collect the essence of " +
                "at least $REQUIRED_KILLCOUNT of his followers before the door will open."
        )
    }

    override fun ProtectedAccess.payForEntry(): Boolean {
        val killcount = player.vars[counter]
        if (killcount >= REQUIRED_KILLCOUNT) {
            VarPlayerIntMapSetter.set(player, counter, killcount - REQUIRED_KILLCOUNT)
            return true
        }
        if (!invDel(inv, ECUMENICAL_KEY, 1).success) {
            refuseEntry()
            return false
        }
        spam("Your ecumenical key melts into the door.")
        return true
    }

    private companion object {
        private const val REQUIRED_KILLCOUNT = 40
        private const val ECUMENICAL_KEY = "obj.ecumenical_key"
        private const val OPEN_DOOR = "loc.godwars_dungeon_door_open"
        private const val OPEN_DOOR_WALL = "loc.godwars_dungeon_door_open_visible"
        private const val DOOR_OPEN_TICKS = 3
        private const val ROOM_DOOR_OPEN_TICKS = 2
        private const val DOOR_SOUND_RADIUS = 3
    }
}
