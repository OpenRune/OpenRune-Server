package org.rsmod.content.skills.hunter

import jakarta.inject.Inject
import org.rsmod.api.script.onOpHeld3
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HunterRumourScript @Inject constructor(private val rumours: HunterRumours) : PluginScript() {
    override fun ScriptContext.startup() {
        for (whistle in WHISTLES) {
            onOpHeld3(whistle) { mes(rumours.whistleMessage(player)) }
        }
    }

    private companion object {
        val WHISTLES =
            listOf(
                "obj.hg_quetzalwhistle_basic",
                "obj.hg_quetzalwhistle_enhanced",
                "obj.hg_quetzalwhistle_perfected",
                "obj.hg_quetzalwhistle_perfected_infinite",
            )
    }
}
