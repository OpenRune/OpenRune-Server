package org.rsmod.content.areas.misc.abyss

import jakarta.inject.Inject
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.minigames.gotr.quest.AmuletTrace
import org.rsmod.content.skills.runecrafting.essencepouch.DarkMageDialogue.talkToDarkMage
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DarkMage @Inject constructor(private val amulet: AmuletTrace) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(DARK_MAGE) {
            val topic = amulet.darkMageTopic(player)
            talkToDarkMage(it.npc, topic, offersHelp = !amulet.isDarkMageBusy(player))
        }
        onOpNpcU(DARK_MAGE, "obj.tote_amulet") { use ->
            val topic = amulet.darkMageTopic(player)
            if (topic == null) mes("Nothing interesting happens.")
            else startDialogue(use.npc) { topic.talk(this) }
        }
    }

    private companion object {
        const val DARK_MAGE = "npc.rcu_zammy_mage2"
    }
}
