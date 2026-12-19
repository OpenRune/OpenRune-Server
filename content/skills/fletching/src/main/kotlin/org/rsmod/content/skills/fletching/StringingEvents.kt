package org.rsmod.content.skills.fletching

import jakarta.inject.Inject
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class StringingEvents @Inject constructor(private val xpMods: XpModifiers) : PluginScript() {

    override fun ScriptContext.startup() {
        for ((pair, recipes) in pairsFor(FletchingDefinitions.stringing)) {
            onOpHeldU(pair.first, pair.second) { openFletchMenu(recipes, xpMods) }
        }
        for ((target, recipes) in spoolPairs(FletchingDefinitions.stringing)) {
            onOpHeldU("obj.bowstring_spool", target) { openFletchMenu(recipes, xpMods) }
        }
    }
}
