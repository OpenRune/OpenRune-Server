package org.rsmod.content.areas.city.varrock.npcs

import jakarta.inject.Inject
import org.rsmod.api.script.onOpNpc4
import org.rsmod.content.skills.herblore.decanting.DecantingService
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BobBarter @Inject constructor(private val decanting: DecantingService) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc4("npc.ge_expert_herbs") {
            startDialogue(it.npc) { with(decanting) { decantPotions(it.npc) } }
        }
    }
}
