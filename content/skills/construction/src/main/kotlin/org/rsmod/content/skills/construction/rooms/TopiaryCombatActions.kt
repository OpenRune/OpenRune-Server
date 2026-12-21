package org.rsmod.content.skills.construction.rooms

import org.rsmod.api.player.output.mes
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TopiaryCombatActions : PluginScript() {

    override fun ScriptContext.startup() {
        for (id in PohLocResolver.resolveLocIds("poh_topiarybush")) {
            onProtectedEvent<LocEvents.Op1>(id) { mes("You need secateurs and a kill count to shape this bush.") }
        }
    }
}
