package org.rsmod.content.areas.city.yanille.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.quest.area.lumbridge.RuneMysteriesQuest
import org.rsmod.content.skills.runecrafting.essence.teleportToRuneEssenceMine
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * UNVERIFIED: his lines are the wiki's, so their expressions are guesses. The teleport is the one
 * recorded with the other wizards.
 */
class WizardDistentor @Inject constructor(
    private val runeMysteries: RuneMysteriesQuest,
    private val worldRepo: WorldRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.guild_wizard") { startDialogue(it.npc) { distentor() } }
        onOpNpc3("npc.guild_wizard") { teleportToRuneEssenceMine(it.npc, worldRepo) }
    }

    private suspend fun Dialogue.distentor() {
        chatNpc(happy, "Welcome to the Magicians' Guild!")
        chatPlayer(happy, "Hello there.")
        chatNpc(quiz, "What can I do for you?")
        val wantsTeleport =
            runeMysteries.quest.isQuestCompleted(player) &&
                choice2(
                    "Nothing thanks, I'm just looking around.",
                    false,
                    "Can you teleport me to the Rune Essence?",
                    true,
                )
        if (wantsTeleport) {
            chatPlayer(quiz, "Can you teleport me to the Rune Essence?")
            teleportToRuneEssenceMine(worldRepo)
            return
        }
        chatPlayer(neutral, "Nothing thanks, I'm just looking around.")
        chatNpc(happy, "That's fine with me.")
    }
}
