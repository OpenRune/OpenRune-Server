package org.rsmod.content.bosses.zalcano

import jakarta.inject.Inject
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Zalcano @Inject constructor(private val arena: ZalcanoArena) : PluginScript() {
    override fun ScriptContext.startup() {
        arena.initialize()
    }
}
