package org.rsmod.content.skills.sailing.scripts

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.IfOverlayButton
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.skills.sailing.porttasks.PortTaskCargo
import org.rsmod.content.skills.sailing.porttasks.PortTasks
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The Captain's log (interface `sailing_log`): View-charts and View-tasks open it on its tab as a
 * floater; the cache's scripts draw the held task slots from their varbits. Picking a task shows
 * its details, and Cancel drops it (asking first unless the warning is turned off). The
 */
class SailingLogScript : PluginScript() {
    /** The task slot each player picked in the log. */
    private val selected = HashMap<Player, Int>()

    override fun ScriptContext.startup() {
        for (log in listOf(LOG_OBJ, LOG_INITIAL_OBJ)) {
            onOpHeld4(log) { open(TAB_TASKS) }
        }
        onOpHeld3(LOG_OBJ) { open(TAB_CHARTS) }
        onIfOverlayButton(component(CLOSE)) { close() }
        onIfOverlayButton(component(BACK)) { clearSelection() }
        onIfOverlayButton(component(MENU)) { menu(it) }
        onIfOverlayButton(component(TASKS)) { pickTask(it) }
        onIfOverlayButton(component(CANCEL)) { cancelSelected() }
        onPlayerLogin {
            selected.remove(player)
            player.setVarbit(OPENED_SLOT, 0)
        }
    }

    private fun component(child: Int): String =
        RSCM.getReverseMapping(RSCMType.COMPONENT, (LOG.asRSCM(RSCMType.INTERFACE) shl 16) or child)

    private fun ProtectedAccess.open(tab: Int) {
        ifClose()
        clearSelection()
        PortTasks.sendSlotsUnlocked(player)
        player.setVarbit(FIRST_OPENED, 1)
        player.setVarbit(TAB, tab)
        ifOpenOverlay(LOG)
        ifSetEvents(component(MENU), 10..12, IfEvent.Op1)
        ifSetEvents(component(TASKS), 0..12, IfEvent.Op1)
        runClientScript(SCRIPT_HIDE_POPUP)
    }

    private fun ProtectedAccess.close() {
        clearSelection()
        ifCloseSub(LOG)
    }

    private fun ProtectedAccess.clearSelection() {
        selected.remove(player)
        player.setVarbit(OPENED_SLOT, 0)
    }

    /** The charts (10) and tasks (12) tabs. */
    private fun ProtectedAccess.menu(event: IfOverlayButton) {
        if (event.op != IfButtonOp.Op1 || (event.comsub != 10 && event.comsub != 12)) {
            return
        }
        clearSelection()
        player.setVarbit(TAB, if (event.comsub == 12) TAB_TASKS else TAB_CHARTS)
    }

    private fun ProtectedAccess.pickTask(event: IfOverlayButton) {
        clearSelection()
        val index = event.comsub
        if (index !in 0 until PortTasks.slotLimit(player) || PortTasks.slot(player, index)?.task == null) {
            return
        }
        selected[player] = index
        player.setVarbit(OPENED_SLOT, index + 1)
    }

    private suspend fun ProtectedAccess.cancelSelected() {
        val index = selected[player] ?: return
        val slot = PortTasks.slot(player, index) ?: return
        val task = slot.task ?: return
        if (!task.cancellable || slot.unpaid) {
            return
        }
        if (player.vars[WARNING_DISABLED] != 1) {
            var yes = false
            startDialogue {
                yes = choice2("Yes, cancel the task.", true, "No, keep the task.", false, title = "Cancel this port task?")
            }
            if (!yes) {
                return
            }
        }
        if (selected[player] != index || !player.ui.containsOverlay(LOG)) {
            return
        }
        val cancelled = PortTaskCargo.cancel(player, index, slot.taskId) ?: return
        clearSelection()
        runClientScript(SCRIPT_REDRAW)
        runClientScript(SCRIPT_HIDE_POPUP)
        mes("You have cancelled the <col=0090bc>${cancelled.name}</col> port task.")
    }

    private companion object {
        const val LOG = "interface.sailing_log"
        const val LOG_OBJ = "obj.sailing_log"
        const val LOG_INITIAL_OBJ = "obj.sailing_log_initial"

        const val MENU = 7
        const val CLOSE = 8
        const val TASKS = 16
        const val BACK = 23
        const val CANCEL = 25

        const val TAB_CHARTS = 0
        const val TAB_TASKS = 1

        const val TAB = "varbit.sailing_log_tab_opened"
        const val FIRST_OPENED = "varbit.sailing_log_first_opened"
        const val OPENED_SLOT = "varbit.sailing_port_task_opened_slot"
        const val WARNING_DISABLED = "varbit.sailing_port_task_cancel_warning_disabled"

        const val SCRIPT_REDRAW = 8663
        const val SCRIPT_HIDE_POPUP = 8709
    }
}
