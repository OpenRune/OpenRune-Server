package org.rsmod.content.skills.cooking

import org.rsmod.api.invtx.invExchange
import org.rsmod.api.script.onOpHeldU
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SpiderOnStickEvents : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeldU("obj.tbw_skewer_stick", "obj.village_spider_carcass") {
            val parts = mapOf("obj.tbw_skewer_stick" to 1, "obj.village_spider_carcass" to 1)
            if (player.invExchange(parts, "obj.tbw_spider_on_stick_raw")) {
                mes("You pierce the spider carcass with the skewer stick.")
            }
        }
    }
}
