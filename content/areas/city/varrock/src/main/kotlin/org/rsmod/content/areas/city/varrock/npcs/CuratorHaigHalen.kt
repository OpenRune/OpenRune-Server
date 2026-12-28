package org.rsmod.content.areas.city.varrock.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.varrock.shieldofarrav.ShieldOfArravQuest
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

// TODO(content): [quest:bone_voyage] qualified news, quest stages and Fossil Island options.
class CuratorHaigHalen @Inject constructor(private val shieldOfArrav: ShieldOfArravQuest) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.curator") { startDialogue(it.npc) { curator() } }
    }

    private suspend fun Dialogue.curator() {
        chatNpc(happy, "Welcome to the museum of Varrock.")
        if (with(shieldOfArrav) { curatorShieldTopic() }) {
            return
        }
        val option =
            menu(
                buildList {
                    if (QuestRequirements.hasNotCompleted(player, "quest_bonevoyage") &&
                        !QuestRequirements.isOnQuest(player, "quest_bonevoyage") &&
                        vars["varbit.fossilquest_progress"] == 0 &&
                        QuestRequirements.hasNotCompleted(player, "quest_digsite")
                    ) {
                        add("Have you any interesting news?" to 1)
                    }
                    add("Do you know where I could find any treasure?" to 2)
                    add("How do I get a medallion?" to 3)
                }
            )
        if (option == 1) {
            voyageNews()
            return
        }
        if (option == 2) {
            chatPlayer(quiz, "Do you know where I could find any treasure?")
            chatNpc(happy, "Look around you! This museum is full of treasures!")
            chatPlayer(neutral, "No, I meant treasures for ME.")
            chatNpc(
                neutral,
                "Any treasures this museum knows about it goes to great lengths to acquire.",
            )
            return
        }
        chatPlayer(quiz, "How do I get a medallion?")
        chatNpc(
            neutral,
            "Well, firstly you'll need to do a bit of work around the museum, then maybe we can " +
                "talk.",
        )
    }

    private suspend fun Dialogue.voyageNews() {
        chatPlayer(neutral, "Have you any interesting news?")
        chatNpc(
            neutral,
            "Yes, we found a rather interesting island to the North of Morytania. " +
                "We believe that it may be of archaeological significance.",
        )
        chatPlayer(quiz, "Oh? That sounds interesting.")
        chatNpc(
            neutral,
            "Indeed. We are making the final preparations for our voyage, in fact, " +
                "you may be just the person we are looking for... Assuming you've got the " +
                "necessary qualifications, that is.",
        )
        chatPlayer(quiz, "Would I qualify then?")
        chatNpc(
            sad,
            "Unfortunately, you haven't passed your Earth Science exams, so you aren't " +
                "qualified to help us on the dig. If you're interested, visit the Dig Site " +
                "to the east and talk to the examiners there.",
        )
        mesbox("You do not meet all of the requirements to start<br>the Bone Voyage quest.")
    }
}
