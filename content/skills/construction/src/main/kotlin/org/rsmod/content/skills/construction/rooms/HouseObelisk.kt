package org.rsmod.content.skills.construction.rooms

import dev.openrune.definition.type.widget.IfEvent
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.TeleportDestinationRow
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HouseObelisk : PluginScript() {
    private val obelisks: List<TeleportDestinationRow> =
        TeleportDestinationRow.all().filter { it.network == NETWORK }.sortedBy { it.ordinal }

    private val Player.hasHardDiary by boolVarBit("varbit.wilderness_hard_reward")
    private var Player.savedDestination by intVarBit("varbit.wilderness_portal_choice")
    private var Player.warningId by intVarBit("varbit.cws_warning_id")

    override fun ScriptContext.startup() {
        val activate = PohLocResolver.requireLocId(OBELISK, op = 1, action = "Activate")
        onProtectedEvent<LocEvents.Op1>(activate) { travel(obelisks.random()) }
        val teleport =
            PohLocResolver.requireLocId(OBELISK, op = 2, action = "Teleport to destination")
        onProtectedEvent<LocEvents.Op2>(teleport) { teleportToSaved() }
        val set = PohLocResolver.requireLocId(OBELISK, op = 3, action = "Set destination")
        onProtectedEvent<LocEvents.Op3>(set) { setDestination() }
    }

    private suspend fun ProtectedAccess.teleportToSaved() {
        if (!checkHardDiary()) return
        val destination = obelisks.getOrNull(player.savedDestination - 1)
        if (destination == null) {
            // UNVERIFIED: wording when no destination has been set
            mes("You need to set a destination for the obelisks first.")
            return
        }
        travel(destination)
    }

    private suspend fun ProtectedAccess.setDestination() {
        if (!checkHardDiary()) return
        val labels = obelisks.map { it.name } + "Cancel"
        val picked = menu("Select Obelisk destination", hotkeys = true, choices = labels)
        val destination = obelisks.getOrNull(picked) ?: return
        player.savedDestination = picked + 1
        // UNVERIFIED: confirmation wording
        mes("The obelisks will now send you to ${destination.name}.")
    }

    private suspend fun ProtectedAccess.travel(destination: TeleportDestinationRow) {
        if (!confirmWilderness()) return
        anim("seq.human_teleport_other_impact")
        spotanim("spotanim.wilderness_portal")
        delay(TRAVEL_TICKS)
        telejump(destination.coords)
        resetAnim()
        player.spam("Ancient magic teleports you to a place within the wilderness!")
    }

    private suspend fun ProtectedAccess.confirmWilderness(): Boolean {
        player.warningId = OBELISK_WARNING
        ifOpenMainModal(WARNING)
        ifSetHide("component.wilderness_warningscreen:toggle", true)
        ifSetText("component.wilderness_warningscreen:message", WARNING_TEXT)
        ifSetEvents("component.wilderness_warningscreen:universe", 0..1, IfEvent.PauseButton)
        val input = pauseButton()
        ifClose()
        return input.isSubcomponent(ACCEPT)
    }

    private fun ProtectedAccess.checkHardDiary(): Boolean {
        if (player.hasHardDiary) return true
        // UNVERIFIED: wording for players without the Hard Wilderness Diary reward
        mes("You need to complete the Hard Wilderness Diary to choose an obelisk's destination.")
        return false
    }

    private companion object {
        const val OBELISK = "loc.poh_wilderness_obelisk"
        const val NETWORK = "wilderness_obelisk"
        const val WARNING = "interface.wilderness_warningscreen"
        const val OBELISK_WARNING = 7
        const val ACCEPT = 1
        const val TRAVEL_TICKS = 2
        const val WARNING_TEXT =
            "The obelisk will teleport you into the <col=ff0000>Wilderness</col>.<br><br>" +
                "Do you really wish to go there?"
    }
}
