package org.rsmod.content.skills.construction.rooms

import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BedroomActions : PluginScript() {

    override fun ScriptContext.startup() {
        for (name in CLOCKS) {
            PohLocResolver.requireLocId(name, op = 1, action = "Read clock").let { id ->
                onProtectedEvent<LocEvents.Op1>(id) { tellTime() }
            }
        }
    }

    private fun ProtectedAccess.tellTime() {
        val now = java.time.LocalTime.now()
        mes("The time is %02d:%02d:%02d.".format(now.hour, now.minute, now.second))
    }

    private companion object {
        val CLOCKS = listOf("loc.poh_clock_1", "loc.poh_clock_2", "loc.poh_clock_3")
    }
}
