package org.rsmod.content.areas.city.ardougne.npcs

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.skills.runecrafting.essence.teleportToRuneEssenceMine
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class WizardCromperty : PluginScript() {
    override fun ScriptContext.startup() {
        for (npc in FORMS) {
            onOpNpc1(npc) { startDialogue(it.npc) { cromperty() } }
            onOpNpc3(npc) { teleportToRuneEssenceMine(it.npc) }
        }
    }

    private suspend fun Dialogue.cromperty() {
        chatNpc(happy, "Hello there. My name is Cromperty. I am a Wizard, and an inventor.")
        chatNpc(
            happy,
            "You must be ${player.displayName}. My good friend Sedridor has told me about you. " +
                "As both wizard and inventor, he has aided me in my great invention!",
        )
        when (
            choice3(
                "Two jobs? That's got to be tough.",
                1,
                "So what have you invented?",
                2,
                "Can you teleport me to the Rune Essence Mine?",
                3,
            )
        ) {
            1 -> {
                chatPlayer(neutral, "Two jobs? That's got to be tough.")
                chatNpc(happy, "Not when you combine them it isn't! I invent MAGIC things!")
            }
            2 -> explainInvention()
            3 -> {
                chatPlayer(quiz, "Can you teleport me to the Rune Essence Mine?")
                teleportToRuneEssenceMine()
            }
        }
    }

    private suspend fun Dialogue.explainInvention() {
        chatPlayer(quiz, "So what have you invented?")
        chatNpc(
            happy,
            "Ah! My latest invention is my patent pending teleportation block! It emits a low " +
                "level magical signal, that will allow me to locate it anywhere in the world, " +
                "and teleport anything directly to it!",
        )
        chatNpc(
            happy,
            "I hope to revolutionise the entire teleportation system! Don't you think I'm " +
                "great? Uh, I mean it's great?",
        )
    }

    private companion object {
        val FORMS = listOf("npc.cromperty_pre_diary", "npc.cromperty_post_diary")
    }
}
