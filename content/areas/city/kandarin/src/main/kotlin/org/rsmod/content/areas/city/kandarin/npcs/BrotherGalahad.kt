package org.rsmod.content.areas.city.kandarin.npcs

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BrotherGalahad : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.brother_galahad") { startDialogue(it.npc) { galahad() } }
    }

    private suspend fun Dialogue.galahad() {
        chatNpc(
            happy,
            "Welcome to my home. It's rare for me to have guests! Would you like a cup of tea? " +
                "I'll just put the kettle on.",
        )
        mesbox("Brother Galahad hangs a kettle over the fire.")
        val askedAboutKnight =
            choice2(
                "Are you any relation to Sir Galahad?",
                true,
                "Do you get lonely here on your own?",
                false,
            )
        if (askedAboutKnight) {
            chatPlayer(quiz, "Are you any relation to Sir Galahad?")
            chatNpc(happy, "I AM Sir Galahad.")
            chatNpc(
                happy,
                "Although I've retired as a Knight, and now live as a solitary monk. Also, I " +
                    "prefer to be known as brother rather than sir now. Half a moment, your cup " +
                    "of tea is ready.",
            )
        } else {
            chatPlayer(quiz, "Do you get lonely out here on your own?")
            chatNpc(
                neutral,
                "Sometimes I do, yes. Still not many people to share my solidarity with, as most " +
                    "of the religious men around here are worshippers of Saradomin. Half a " +
                    "moment, your cup of tea is ready.",
            )
        }
        if (access.invAdd(player.inv, CUP_OF_TEA).failure) {
            access.mes("You don't have enough inventory space.")
            return
        }
        objbox(CUP_OF_TEA, "Sir Galahad gives you a cup of tea.")
    }

    private companion object {
        const val CUP_OF_TEA = "obj.cup_of_tea"
    }
}
