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
    private val altar: String,
    private val counter: String,
    private val god: String,
) : InstanceScript(registry) {
    override fun ScriptContext.configure() {
        onEnterObject { enterPublic() }
        onOpLoc2(door) { if (canPayForEntry()) defaultInstanceEntry() }
        onOpLoc3(door) { peek() }
        onOpLoc2(altar) { defaultLeaveFlow() }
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
    }
}
