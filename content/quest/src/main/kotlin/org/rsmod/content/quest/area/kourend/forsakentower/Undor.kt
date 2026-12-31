package org.rsmod.content.quest.area.kourend.forsakentower

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.quest.area.kourend.forsakentower.ForsakenTowerQuest.Companion.STAGE_FIND_TOWER
import org.rsmod.content.quest.area.kourend.forsakentower.ForsakenTowerQuest.Companion.STAGE_FIND_UNDOR
import org.rsmod.content.quest.area.kourend.forsakentower.ForsakenTowerQuest.Companion.STAGE_HAMMER_GIVEN
import org.rsmod.content.quest.area.kourend.forsakentower.ForsakenTowerQuest.Companion.STAGE_HAMMER_TAKEN
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Undor @Inject constructor(private val quest: ForsakenTowerQuest) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.wint_master_smith_normal") { startDialogue(it.npc) { undor() } }
        onOpNpc1("npc.wint_master_smith_dinh") { startDialogue(it.npc) { undor() } }
        onOpNpcU("npc.wint_master_smith_normal") { useItem(it.npc, it.objType.internalName) }
        onOpNpcU("npc.wint_master_smith_dinh") { useItem(it.npc, it.objType.internalName) }
    }

    private suspend fun ProtectedAccess.useItem(undor: Npc, item: String) {
        if (item == HAMMER && quest.stage(player) == STAGE_HAMMER_TAKEN) {
            startDialogue(undor) { giveHammer() }
        } else {
            mes("Nothing interesting happens.")
        }
    }

    private suspend fun Dialogue.undor() {
        val stage = quest.stage(player)
        if (stage == STAGE_FIND_UNDOR && !player.metIgnisia) {
            sendToIgnisia()
            return
        }
        chatNpc(neutral, "Hello there, ${laddie()}.")
        val questTopic =
            when (stage) {
                STAGE_FIND_UNDOR -> SENT_TO_HELP
                in STAGE_FIND_TOWER..STAGE_HAMMER_GIVEN -> MY_QUEST
                else -> null
            }
        val topics =
            listOfNotNull(WINTERTODT, DOORS, YOURSELF, questTopic, GOODBYE).map { it to it }
        while (true) {
            when (menu(topics)) {
                WINTERTODT -> describeWintertodt()
                DOORS -> describeDoors()
                YOURSELF -> describeHimself()
                SENT_TO_HELP -> {
                    askForHammer()
                    return
                }
                MY_QUEST -> {
                    discussHammer()
                    return
                }
                else -> {
                    chatPlayer(neutral, GOODBYE)
                    chatNpc(neutral, "Until next time, ${laddie()}.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.sendToIgnisia() {
        chatPlayer(happy, "Hello.")
        chatNpc(happy, "Well hello there, ${laddie()}.")
        chatPlayer(happy, SENT_TO_HELP)
        chatNpc(
            neutral,
            "I just need to finish this little job. I'll be with you in a minute. While you're " +
                "waiting, why not talk to that fiery lass? She'll fill you in on the situation " +
                "here.",
        )
    }

    private suspend fun Dialogue.askForHammer() {
        chatPlayer(happy, SENT_TO_HELP)
        chatNpc(
            quiz,
            "Have you now, ${laddie()}? I was wondering when they'd send someone.",
        )
        chatPlayer(happy, "Well here I am. What do you need?")
        chatNpc(
            happy,
            "They all kept saying that the Doors were failing and I kept telling them that was " +
                "rubbish. Did they listen? Of course they didn't.",
        )
        chatPlayer(quiz, "So the Doors aren't failing?")
        chatNpc(
            angry,
            "Of course not! They were made by Dinh himself, the finest smith this world has ever " +
                "seen. His work doesn't just fail!",
        )
        chatPlayer(quiz, "But if the Doors aren't failing, what's the issue?")
        chatNpc(neutral, "Sabotage!")
        chatPlayer(shocked, "Sabotage? That doesn't sound good.")
        chatNpc(
            neutral,
            "You're right with that one, ${laddie()}. Someone or something has made a small hole " +
                "in the Doors.",
        )
        chatNpc(
            neutral,
            "It's not much, but it's enough for that Wintertodt to be able to draw some power " +
                "into the prison. Probably why them fiery lot have had so much trouble recently.",
        )
        chatPlayer(quiz, "So what do we do?")
        chatNpc(
            happy,
            "Repair the damage of course, ${laddie()}. Now I should be able to fix the issue no " +
                "problem. The only thing I'm missing is the right tools. That's where you come in.",
        )
        chatPlayer(quiz, "What tools do you need?")
        chatNpc(happy, "I require a hammer!")
        chatPlayer(
            laugh,
            "A hammer? Are you seriously telling me that you don't own a hammer?",
        )
        chatNpc(
            angry,
            "What does it look like I'm holding you spoon?! I don't just need any hammer. I need " +
                "the legendary hammer used by Dinh himself! It's the only tool capable of " +
                "working this metal.",
        )
        chatPlayer(quiz, "Ahh, I see. So where do I find this hammer?")
        chatNpc(
            neutral,
            "Back in his prime, Dinh built a great tower. It was known as Dinh's Redoubt and " +
                "it's where he created all of his finest inventions.",
        )
        chatNpc(
            angry,
            "After Dinh died, some poncey mage thought they'd go and defile his tower. The place " +
                "has been off limits ever since.",
        )
        chatNpc(
            neutral,
            "Now I don't know for sure, but I reckon that Dinh's Hammer might still be there.",
        )
        chatPlayer(
            quiz,
            "Well there's only one way to find out. Where do I find this tower?",
        )
        quest.advance(player, STAGE_FIND_TOWER)
        chatNpc(
            neutral,
            "The Forsaken Tower, as it's now known, can be found west of Lovakengj.",
        )
        chatPlayer(neutral, "Great, I'll be back once I've found that hammer.")
    }

    private suspend fun Dialogue.discussHammer() {
        chatPlayer(neutral, MY_QUEST)
        if (quest.stage(player) == STAGE_HAMMER_GIVEN) {
            chatNpc(
                neutral,
                "Now that I have Dinh's Hammer, it shouldn't take me long to fix the Doors. You " +
                    "should head back to Lady Lovakengj and let her know.",
            )
            return
        }
        chatNpc(quiz, "Have you got Dinh's Hammer yet, ${laddie()}?")
        if (HAMMER !in access.inv) {
            chatPlayer(neutral, "Not yet. Where should I be looking?")
            chatNpc(
                neutral,
                "I reckon it's somewhere in Dinh's Redoubt, or The Forsaken Tower, as it's now " +
                    "known. You'll find it west of Lovakengj.",
            )
            return
        }
        chatPlayer(happy, "I have!")
        chatNpc(neutral, "Well hand it over then.")
        if (choice2("Yes.", true, "No.", false, title = "Give Dinh's Hammer to Undor?")) {
            giveHammer()
        } else {
            chatPlayer(neutral, "No.")
            chatNpc(angry, "Why are you wasting my time?!")
        }
    }

    private suspend fun Dialogue.giveHammer() {
        if (access.invDel(access.inv, HAMMER, count = 1).failure) return
        quest.advance(player, STAGE_HAMMER_GIVEN)
        objbox(HAMMER, zoom = 400, "You give Dinh's Hammer to Undor.")
        chatNpc(
            happy,
            "Look at it! Such a work of art. Dinh never fails to impress. Now that I have this, " +
                "it shouldn't take me long to fix the Doors.",
        )
        chatPlayer(quiz, "Does this mean the Wintertodt won't be a threat anymore?")
        chatNpc(
            neutral,
            "That should be the case in the long run. I suspect it will take a long time though. " +
                "The Doors were damaged for a while and the Wintertodt will have gained a lot of " +
                "power.",
        )
        chatNpc(
            neutral,
            "I reckon that magic lot will have to do their fiery tricks for a bit longer before " +
                "everything is back to normal.",
        )
        chatNpc(
            neutral,
            "Anyway, I'll get to work fixing the Doors. You should head back to Lady Lovakengj " +
                "and let her know that the problem has been solved.",
        )
    }

    private suspend fun Dialogue.describeWintertodt() {
        chatPlayer(quiz, WINTERTODT)
        chatNpc(neutral, "They say it's some kind of powerful fire spirit.")
        chatPlayer(quiz, "Don't you mean ice?")
        chatNpc(neutral, "Aye that as well.")
        chatNpc(
            neutral,
            "What it is doesn't bother me, just as long as we keep it behind the Doors.",
        )
    }

    private suspend fun Dialogue.describeDoors() {
        chatPlayer(quiz, DOORS)
        chatNpc(
            neutral,
            "The Doors were built by Dinh to contain the Wintertodt. This was over a thousand " +
                "years ago and they still stand today.",
        )
        chatPlayer(quiz, "Who was Dinh?")
        chatNpc(
            neutral,
            "Dinh was the greatest smith that the world has ever seen. I am the finest smith " +
                "around today and even I cannot match his abilities.",
        )
    }

    private suspend fun Dialogue.describeHimself() {
        chatPlayer(quiz, YOURSELF)
        chatNpc(
            neutral,
            "The name's Undor. You'll struggle to find a dwarf in this land who knows more about " +
                "metalwork than me.",
        )
        chatNpc(neutral, "One day I hope to be as good as the legendary Dinh himself.")
        chatPlayer(quiz, "What are you doing here?")
        if (quest.hasReached(player, ForsakenTowerQuest.STAGE_COMPLETE)) {
            chatNpc(
                neutral,
                "I'm just here to keep an eye on things. Even though the Doors are fixed now, it " +
                    "will take many years for things to get back to normal.",
            )
            return
        }
        chatNpc(
            neutral,
            "They say the doors are failing and the Wintertodt is trying to escape. I'm here to " +
                "prove to them that the Doors are fine.",
        )
        chatPlayer(quiz, "And are they?")
        chatNpc(neutral, "Of course they are! They were made by Dinh himself.")
    }

    private fun Dialogue.laddie(): String = if (player.isMale) "laddie" else "lassie"

    private companion object {
        const val HAMMER = ForsakenTowerQuest.HAMMER
        const val WINTERTODT = "Tell me about the Wintertodt."
        const val DOORS = "Tell me about the Doors of Dinh."
        const val YOURSELF = "Tell me about yourself."
        const val SENT_TO_HELP = "I've been sent to help you."
        const val MY_QUEST = "Let's talk about my quest."
        const val GOODBYE = "Goodbye."
    }
}
