package org.rsmod.content.interfaces.bank.scripts

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.rsmod.api.player.input.ResumePCountDialogInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.content.interfaces.bank.slotLockOpVisible
import org.rsmod.content.interfaces.bank.slotLocksDisabled
import org.rsmod.content.interfaces.bank.toggleSlotLock
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BankSlotLockScript : PluginScript() {
    override fun ScriptContext.startup() {
        onIfModalButton("component.bankmain:locks") { lockSettingsOp(it.op) }
        onIfOverlayButton("component.bank_side_locks:slots") { toggleSlotLock(it.comsub) }
        onIfOverlayButton("component.bank_side_locks:ignorelocks") {
            slotLocksDisabled = !slotLocksDisabled
        }
        onIfOverlayButton("component.bank_side_locks:extraoptions") { toggleLockOpVisible() }
    }

    private suspend fun ProtectedAccess.lockSettingsOp(op: IfButtonOp) {
        when (op) {
            IfButtonOp.Op1 -> openLockSettings()
            IfButtonOp.Op2 -> slotLocksDisabled = !slotLocksDisabled
            else -> return
        }
    }

    private suspend fun ProtectedAccess.openLockSettings() {
        ifCloseSub(LOCKS_INTERFACE)
        ifOpenOverlay(LOCKS_INTERFACE, POPUP_TARGET)
        player.ifSetEvents("component.bank_side_locks:slots", inv.indices, IfEvent.Op1)
        runClientScript(
            LOCKS_INIT_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT),
            POPUP_TARGET.asRSCM(RSCMType.COMPONENT),
        )
        // The popup's "Done" button answers with a count dialog response.
        coroutine.pause(ResumePCountDialogInput::class)
        ifCloseSub(LOCKS_INTERFACE)
    }

    private fun ProtectedAccess.toggleLockOpVisible() {
        if (!slotLocksDisabled) {
            slotLockOpVisible = !slotLockOpVisible
        }
    }

    private companion object {
        private const val LOCKS_INTERFACE = "interface.bank_side_locks"
        private const val POPUP_TARGET = "component.bankmain:popup"
        private const val LOCKS_INIT_SCRIPT =
            "clientscript.[clientscript,bank_side_locks_init]"
    }
}
