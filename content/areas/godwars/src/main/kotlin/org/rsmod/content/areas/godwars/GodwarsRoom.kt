package org.rsmod.content.areas.godwars

import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.plugin.scripts.ScriptContext

/**
 * A general's room behind its big door. Every entry costs [REQUIRED_KILLCOUNT] kills of the god's
 * followers, or an ecumenical key when the player has too few.
 */
public abstract class GodwarsRoom(
    registry: BossInstanceRegistry,
    private val door: String,
    private val counter: String,
    private val followers: String,
    private val roomName: String,
) : InstanceScript(registry) {
    override fun ScriptContext.configure() {
        onEnterObject { enterPublic() }
        onOpLoc2(door) { if (canPayForEntry()) defaultInstanceEntry() }
        onOpLoc3(door) { peek() }
        onExitObject { defaultLeaveFlow() }
    }

    private suspend fun ProtectedAccess.enterPublic() {
        if (manager.sessionForPlayer(player) != null) {
            defaultLeaveFlow()
            return
        }
        if (canPayForEntry()) enterPublicRoom(area())
    }

    private fun ProtectedAccess.peek() {
        val room = manager.sessionsForKey(key).firstOrNull { it.isServerOwned }
        val count = room?.occupants?.size ?: 0
        when (count) {
            0 -> mes("The $roomName is currently empty.")
            1 -> mes("There is 1 player in the $roomName.")
            else -> mes("There are $count players in the $roomName.")
        }
    }

    private fun ProtectedAccess.canPayForEntry(): Boolean {
        if (player.vars[counter] >= REQUIRED_KILLCOUNT || ECUMENICAL_KEY in inv) return true
        mes(
            "You need a killcount of at least $REQUIRED_KILLCOUNT of $followers followers " +
                "to enter."
        )
        return false
    }

    override fun ProtectedAccess.payForEntry(): Boolean {
        val killcount = player.vars[counter]
        if (killcount >= REQUIRED_KILLCOUNT) {
            VarPlayerIntMapSetter.set(player, counter, killcount - REQUIRED_KILLCOUNT)
            return true
        }
        if (!invDel(inv, ECUMENICAL_KEY, 1).success) return false
        mes("Your ecumenical key melts into the door.")
        return true
    }

    private companion object {
        private const val REQUIRED_KILLCOUNT = 40
        private const val ECUMENICAL_KEY = "obj.ecumenical_key"
    }
}
