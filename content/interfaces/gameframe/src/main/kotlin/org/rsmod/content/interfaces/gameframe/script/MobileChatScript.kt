package org.rsmod.content.interfaces.gameframe.script

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onPlayerInit
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private const val CHAT_TOGGLE = "component.toplevel_osm:chat_toggle"
private const val CHATTING_BUTTON = "component.toplevel_osm:chatting_button"

private const val SCRIPT_CHATBOX_FILTERS_TOGGLE = 7611
private const val SCRIPT_CHATBOX_OPEN_INPUT = 2251

class MobileChatScript @Inject constructor() : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerInit { player.enableMobileChatOps() }

        onIfOverlayButton(CHAT_TOGGLE) {
            if (it.op == IfButtonOp.Op2) {
                player.runClientScript(SCRIPT_CHATBOX_FILTERS_TOGGLE)
            }
        }

        onIfOverlayButton(CHATTING_BUTTON) {
            if (it.op == IfButtonOp.Op1) {
                player.runClientScript(SCRIPT_CHATBOX_OPEN_INPUT)
            }
        }
    }

    private fun Player.enableMobileChatOps() {
        if (!ui.clientPlatform.isMobile) {
            return
        }
        ifSetEvents(CHAT_TOGGLE, -1..-1, IfEvent.Op2)
        ifSetEvents(CHATTING_BUTTON, -1..-1, IfEvent.Op1)
    }
}
