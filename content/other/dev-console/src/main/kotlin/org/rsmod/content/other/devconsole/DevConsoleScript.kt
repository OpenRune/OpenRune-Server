package org.rsmod.content.other.devconsole

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.ui.IfScriptArgs
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.script.onIfScriptTrigger
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private const val INTERFACE = "interface.dev_console"
private const val INPUT_HOST = "component.dev_console:inputhost"
private const val PRINT_SCRIPT = "clientscript.dev_console_print"

internal data class ConsoleLine(val line: String) : IfScriptArgs

/**
 * Backs the in-client developer console. The overlay is opened once at login for staff and then
 * lives hidden: CS2 cannot open an interface, so backtick only toggles visibility on something
 * already present.
 */
class DevConsoleScript @Inject constructor(private val commands: CheatCommandMap) : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogin {
            if (player.modLevel.isAtLeast(Rights.ADMINISTRATOR)) {
                player.ifOpenOverlay(INTERFACE, eventBus)
            }
        }

        onIfScriptTrigger<ConsoleLine>(INPUT_HOST) { args -> player.runConsoleLine(args.line) }
    }

    private fun Player.runConsoleLine(line: String) {
        if (!modLevel.isAtLeast(Rights.ADMINISTRATOR)) {
            return
        }
        val trimmed = line.trim().removePrefix("::")
        if (trimmed.isEmpty()) {
            return
        }
        val split = trimmed.split(" ").filter(String::isNotEmpty)
        val command = split[0].lowercase()
        val args = split.drop(1)
        if (!commands.execute(this, command, args)) {
            consolePrint("This command does not exist.")
        }
    }

    private fun Player.consolePrint(message: String) {
        runClientScript(PRINT_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT), message)
    }
}
