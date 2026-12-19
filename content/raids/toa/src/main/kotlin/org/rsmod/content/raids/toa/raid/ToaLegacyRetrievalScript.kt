package org.rsmod.content.raids.toa.raid

import jakarta.inject.Inject
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.other.gravestones.Gravestones
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ToaLegacyRetrievalScript @Inject constructor(private val graves: Gravestones) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogin { if (ToaRetrieval.migrateLegacy(player)) graves.remove(player) }
    }
}
