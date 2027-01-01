package org.rsmod.content.skills.sailing.scripts

import dev.or2.central.account.Rights
import org.rsmod.api.player.output.mes
import org.rsmod.api.script.onCommand
import org.rsmod.content.skills.sailing.BuildCheat
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** `::unlbuild`: the admin toggle that unlocks every schematic and waives boat materials. */
class BuildCheatScript : PluginScript() {
    override fun ScriptContext.startup() {
        onCommand("unlbuild") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Toggle building boat parts and facilities with every schematic and no materials"
            cheat {
                val on = BuildCheat.toggle(player)
                player.mes(
                    if (on) "Unlimited building is on: every schematic is unlocked and boat materials aren't needed."
                    else "Unlimited building is off: your schematics and materials are back to normal."
                )
            }
        }
    }
}
