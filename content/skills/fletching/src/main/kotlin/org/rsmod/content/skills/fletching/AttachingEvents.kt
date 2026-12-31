package org.rsmod.content.skills.fletching

import jakarta.inject.Inject
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class AttachingEvents @Inject constructor(private val xpMods: XpModifiers) : PluginScript() {

    override fun ScriptContext.startup() {
        for ((pair, recipes) in pairsFor(FletchingDefinitions.attaching)) {
            val usedFeather =
                listOf(pair.first, pair.second).firstOrNull { it in FletchingDefinitions.feathers }
            onOpHeldU(pair.first, pair.second) { openFletchMenu(recipes, xpMods, usedFeather) }
        }
    }
}
