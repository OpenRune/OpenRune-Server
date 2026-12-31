package org.rsmod.content.other.savedappearance

import org.rsmod.api.script.onPlayerLogin
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SavedAppearanceScript : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogin { player.restoreAppearance() }
    }
}
