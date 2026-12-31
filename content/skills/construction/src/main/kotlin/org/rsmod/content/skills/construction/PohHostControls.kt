package org.rsmod.content.skills.construction

import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.output.MiscOutput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.advanced.onOpPlayer5
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onPlayerEquip
import org.rsmod.api.script.onPlayerUnequip
import org.rsmod.content.skills.construction.PohVars.pohHouseLocked
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** What hosts can do about their visitors: lock the house, and kick a single guest. */
class PohHostControls
@Inject
constructor(private val pohInstance: PohInstance, private val adverts: PohAdverts) :
    PluginScript() {

    override fun ScriptContext.startup() {
        onOpLoc2("loc.poh_exit_portal") { toggleLock() }
        onOpLoc3("loc.poh_exit_portal") { removeAdvert() }

        onOpPlayer5 { kick(it.target) }
        pohInstance.addEnterListener { it.showKick() }
        pohInstance.addLeaveListener { if (pohInstance.isOwner(it)) it.setKick(null) }
        // Every change of the worn weapon clears the option.
        onPlayerEquip { player.showKick() }
        onPlayerUnequip { player.showKick() }
    }

    private fun Player.showKick() {
        if (pohInstance.isOwner(this)) setKick(KICK)
    }

    private fun Player.setKick(op: String?) = MiscOutput.setPlayerOp(this, KICK_SLOT, op)

    private suspend fun ProtectedAccess.toggleLock() {
        if (!pohInstance.isOwner(player)) {
            mesbox("You can only lock your own house.")
            return
        }
        player.pohHouseLocked = !player.pohHouseLocked
        // UNVERIFIED: wording
        mesbox(
            if (player.pohHouseLocked) {
                "Your house is now locked to visitors."
            } else {
                "Your house is now open to visitors."
            }
        )
    }

    private fun ProtectedAccess.removeAdvert() {
        when {
            !pohInstance.isOwner(player) -> mes("This is not your portal to configure.")
            // UNVERIFIED: wording
            !adverts.isAdvertising(player) -> mes("Your house isn't being advertised.")
            else -> adverts.remove(player)
        }
    }

    private fun ProtectedAccess.kick(guest: Player) {
        val session = pohInstance.sessionOf(player)
        if (session?.owner != player.uid || pohInstance.sessionOf(guest) !== session) {
            mes(constants.dm_default)
            return
        }
        pohInstance.expel(guest, session)
    }

    private companion object {
        private const val KICK = "Kick"
        private const val KICK_SLOT = 5
    }
}
