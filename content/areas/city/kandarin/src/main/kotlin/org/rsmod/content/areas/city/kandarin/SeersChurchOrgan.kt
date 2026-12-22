package org.rsmod.content.areas.city.kandarin

import org.rsmod.api.script.onOpLoc1
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SeersChurchOrgan : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.kr_churchorgan") {
            arriveDelay()
            anim("seq.human_use_chapel_organ")
        }
    }
}
