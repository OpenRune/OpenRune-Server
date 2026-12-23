package org.rsmod.content.areas.city.varrock.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.shops.Shops
import org.rsmod.content.minigames.gotr.quest.AmuletTrace
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Trading with him is up to the shopkeepers' script.
 *
 * UNVERIFIED: his answers are the wiki's, so their expressions are guesses.
 */
class TeaSeller
@Inject
constructor(private val shops: Shops, private val amulet: AmuletTrace) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.tea_seller") { startDialogue(it.npc) { talk(it.npc) } }
    }

    private suspend fun Dialogue.talk(npc: Npc) {
        chatNpc(happy, "Greetings! Are you in need of refreshment?")
        val topic = amulet.teaTopic(player)
        val options =
            listOfNotNull(
                "Yes please." to 0,
                "What are you selling?" to 1,
                topic?.let { it.question to 2 },
                "No thanks." to 3,
            )
        when (menu(options)) {
            0 -> {
                chatPlayer(happy, "Yes please.")
                shops.open(player, npc)
            }
            1 -> {
                chatPlayer(quiz, "What are you selling?")
                chatNpc(
                    happy,
                    "Only the most delicious infusion of the leaves of the tea plant. Grown in " +
                        "the exotic regions of this world. Buy yourself a cup !",
                )
            }
            2 -> topic?.talk?.invoke(this)
            else -> {
                chatPlayer(neutral, "No thanks.")
                chatNpc(happy, "Well, if you're sure. You know where to come if you do!")
            }
        }
    }
}
