package org.rsmod.content.interfaces.gameframe.script

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.ui.ifOpenMainModal
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onPlayerInit
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private const val MASTER_TOGGLE = "component.osm_hotkeys:master_toggle"
private const val HOTKEY_SETTINGS = "interface.hotkey_settings_new"
private val CUSTOMISE_OP = IfButtonOp.Op2

private const val SCRIPT_HOTKEY_SETTINGS_INIT = 2095

class MobileHotkeyScript @Inject constructor(private val eventBus: EventBus) : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerInit { player.enableHotkeyOps() }

        onIfOverlayButton(MASTER_TOGGLE) {
            if (it.op == CUSTOMISE_OP) {
                player.ifOpenMainModal(HOTKEY_SETTINGS, eventBus)
                player.runClientScript(SCRIPT_HOTKEY_SETTINGS_INIT)
            }
        }
    }

    private fun Player.enableHotkeyOps() {
        if (!ui.clientPlatform.isMobile) {
            return
        }
        ifSetEvents(MASTER_TOGGLE, -1..-1, IfEvent.Op2)
    }
}
