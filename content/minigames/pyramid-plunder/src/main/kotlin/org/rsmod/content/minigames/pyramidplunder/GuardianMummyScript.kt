package org.rsmod.content.minigames.pyramidplunder

import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GuardianMummyScript
@Inject
constructor(
    private val runs: PlunderRuns,
    private val sceptres: SceptreCharges,
    private val recharge: SceptreRecharge,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(GUARDIAN) { talk(it.npc) }
        onOpNpc3(GUARDIAN) { if (player.plunderedBefore) start() else talk(it.npc) }
        onOpNpcU(GUARDIAN) { startDialogue(it.npc) { show(it.objType) } }
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) {
        var ready = false
        startDialogue(npc) {
            if (!player.plunderedBefore) introduction()
            ready = mainMenu()
        }
        if (ready) start()
    }

    private fun ProtectedAccess.start() {
        if (!player.startedIcthlarinsLittleHelper()) {
            mes("You need to have started Icthlarin's Little Helper to plunder the pyramid.")
            return
        }
        val level = PlunderRooms.first.level
        if (statBase(THIEVING) < level) {
            mes("You need a Thieving level of $level to plunder the pyramid.")
            return
        }
        with(runs) { start() }
    }

    private suspend fun Dialogue.introduction() {
        chatNpc(sad, "*sigh* Not another one.")
        chatPlayer(quiz, "Another what?")
        chatNpc(neutral, "Another 'archaeologist'.")
        chatNpc(neutral, "I'm not going to let you plunder my Master's tomb you know.")
        chatPlayer(
            neutral,
            "That's a shame, have you got anything else I could do while I'm here?",
        )
        chatNpc(
            neutral,
            "If it will keep you out of mischief I suppose I could set something up for you...",
        )
        chatNpc(
            neutral,
            "I have a few rooms full of some things you humans might consider valuable, do you " +
                "want to give it a go?",
        )
    }

    /** Whether the player wants to be taken to the first room. */
    private suspend fun Dialogue.mainMenu(): Boolean {
        val explain =
            if (player.plunderedBefore) "What should I do?"
            else "That sounds like fun, what do I do?"
        val choice =
            choice4(
                explain,
                MenuChoice.Explain,
                "Not right now.",
                MenuChoice.Decline,
                "I know what I'm doing - let's get on with it.",
                MenuChoice.Start,
                "I want to charge my sceptre.",
                MenuChoice.Recharge,
                title = "Play Pyramid Plunder?",
            )
        return when (choice) {
            MenuChoice.Explain -> {
                chatPlayer(quiz, explain)
                explainRules()
            }
            MenuChoice.Decline -> {
                chatPlayer(neutral, "Not right now.")
                chatNpc(neutral, "Well, get out of here then.")
                false
            }
            MenuChoice.Start -> {
                chatPlayer(neutral, "I know what I'm doing - let's get on with it.")
                chatNpc(neutral, "Fine, I'll take you to the first room now...")
                true
            }
            MenuChoice.Recharge -> with(recharge) { rechargeSceptre(alternative = PLUNDER) }
        }
    }

    private suspend fun Dialogue.show(obj: ItemServerType) {
        if ((PlunderArtefacts.objs + SceptreCharges.SCEPTRES).none(obj::isType)) {
            access.mes("Nothing interesting happens.")
            return
        }
        if (sceptres.find(player) != null) {
            val changedMind = with(recharge) { rechargeSceptre(alternative = "Nothing.") }
            if (changedMind) {
                chatPlayer(neutral, "Actually, I've changed my mind.")
                chatNpc(angry, "Then clear off!")
            }
            return
        }
        chatPlayer(quiz, "Can you remind me what I am supposed to do with these?")
        chatNpc(
            neutral,
            "That Simon Simpleton, I mean Templeton, will probably give you some money for them.",
        )
        chatNpc(
            neutral,
            "He couldn't spot a real artefact if it came up to him and bit him in the face.",
        )
        chatNpc(neutral, "I expect he'll give you more gold for some than others.")
        chatPlayer(happy, "Thank you!")
    }

    private suspend fun Dialogue.explainRules(): Boolean {
        chatNpc(
            neutral,
            "You have five minutes to explore the treasure rooms and collect as many artefacts " +
                "as you can.",
        )
        chatNpc(neutral, "The artefacts are in the urns, chests and sarcophagi found in each room.")
        chatNpc(
            neutral,
            "There are eight treasure rooms, each subsequent room requires higher thieving " +
                "skills to both enter the room and thieve from the urns and other containers.",
        )
        chatNpc(
            neutral,
            "The rewards also become more lucrative the further into the tomb you go.",
        )
        chatNpc(
            neutral,
            "You will also have to deactivate a trap in order to enter the main part of each " +
                "room.",
        )
        chatNpc(
            neutral,
            "When you want to move onto the next room you need to find the correct door first.",
        )
        chatNpc(
            neutral,
            "There are four possible exits, you must open the door before finding out whether " +
                "it is the exit or not.",
        )
        chatNpc(
            neutral,
            "Opening the doors require picking their locks. Having a lockpick will make this " +
                "easier.",
        )
        return questions()
    }

    private suspend fun Dialogue.questions(): Boolean {
        var topics = Topic.OPENING
        while (true) {
            val topic =
                choice4(
                    topics[0].question,
                    topics[0],
                    topics[1].question,
                    topics[1],
                    topics[2].question,
                    topics[2],
                    Topic.Ready.question,
                    Topic.Ready,
                    title = "Do you have any more questions?",
                )
            if (topic == Topic.Ready) return true
            chatPlayer(quiz, topic.spoken)
            topics = answer(topic)
        }
    }

    private suspend fun Dialogue.answer(topic: Topic): List<Topic> {
        when (topic) {
            Topic.Leaving -> explainLeaving()
            Topic.FindingArtefacts,
            Topic.Containers -> explainContainers()
            Topic.SellingArtefacts,
            Topic.Artefacts -> {
                explainArtefacts()
                return Topic.AFTER_ARTEFACTS
            }
            Topic.Sceptre -> explainSceptre()
            Topic.Ready -> Unit
        }
        return Topic.FOLLOW_UP
    }

    private suspend fun Dialogue.explainLeaving() {
        chatNpc(
            neutral,
            "If at any point you decide you need to leave just use a glowing door.",
        )
        chatNpc(neutral, "The game will end and you will be taken out of the pyramid.")
    }

    private suspend fun Dialogue.explainContainers() {
        chatNpc(neutral, "The artefacts are in the urns, chests and sarcophagi.")
        chatNpc(neutral, "Urns contain snakes that guard them.")
        chatNpc(
            neutral,
            "The sarcophagi take some strength to open. They take a while to open.",
        )
        chatNpc(
            neutral,
            "Of course, Mummies have been known to take a nap in the sarcophagi, so beware.",
        )
        chatNpc(
            neutral,
            "The golden chests generally contain better artefacts, but are also trapped with " +
                "scarabs!",
        )
    }

    private suspend fun Dialogue.explainArtefacts() {
        chatNpc(
            neutral,
            "There are a number of different artefacts, of three main types. The least valuable " +
                "are the pottery statuettes and scarabs, and the ivory combs.",
        )
        chatNpc(
            neutral,
            "Next are the stone scarabs, statuettes and seals, and finally the gold versions of " +
                "those artefacts.",
        )
        chatNpc(neutral, "They are not old, but are well made.")
        chatPlayer(quiz, "What do I do with artefacts once I've collected them?")
        chatNpc(
            neutral,
            "That Simon Simpleton, I mean Templeton, will probably give you some money for them.",
        )
        chatNpc(
            neutral,
            "He couldn't spot a real artefact if it came up to him and bit him in the face.",
        )
        chatNpc(
            neutral,
            "He usually slinks about near the pyramid north-east of Sophanem. I expect he's " +
                "trying to get some poor fools to steal things from that pyramid as well.",
        )
        chatNpc(neutral, "I expect he'll give you more gold for some than others.")
    }

    private suspend fun Dialogue.explainSceptre() {
        chatNpc(quiz, "Where did you hear about that?")
        chatPlayer(shifty, "I couldn't possibly say.")
        chatNpc(neutral, "It's the only genuinely valuable artefact in this place.")
        chatNpc(
            neutral,
            "It links all the great pyramids in the area, and can be used to travel between them.",
        )
        chatNpc(
            neutral,
            "It requires charging with offerings of fine craftsmanship, that's why we have so " +
                "many spare artefacts lying around.",
        )
        chatNpc(
            angry,
            "Anyway, I won't let you get your grubby little hands on the sceptre.",
        )
    }

    private enum class MenuChoice {
        Explain,
        Decline,
        Start,
        Recharge,
    }

    private enum class Topic(val question: String, val spoken: String = question) {
        Leaving("How do I leave the game?"),
        FindingArtefacts("How do I get the artefacts?"),
        SellingArtefacts("What do I do with the artefacts I collect?"),
        Containers("What about the chests and sarcophagi?"),
        Artefacts("Tell me more about these artefacts."),
        Sceptre(
            question = "What's this I hear about a Golden Sceptre?",
            spoken = "What's this I've heard about a Golden Sceptre?",
        ),
        Ready("I'm ready to give it a go now.");

        companion object {
            val OPENING = listOf(Leaving, FindingArtefacts, SellingArtefacts)
            val FOLLOW_UP = listOf(Leaving, Containers, Artefacts)
            val AFTER_ARTEFACTS = listOf(Leaving, Containers, Sceptre)
        }
    }

    private companion object {
        const val GUARDIAN = "npc.ntk_mummy_guardian"
        const val PLUNDER = "Actually, I'm more interested in plundering the tombs."
    }
}

private const val QUEST = "quest_icthlarinslittlehelper"

private fun Player.startedIcthlarinsLittleHelper(): Boolean =
    QuestRequirements.hasCompleted(this, QUEST) || QuestRequirements.isOnQuest(this, QUEST)

/** The guardian speaking to someone he has just thrown out. */
internal suspend fun ProtectedAccess.guardianSays(text: String) {
    startDialogue { chatNpcSpecific("Guardian mummy", "npc.ntk_mummy_guardian", angry, text) }
}
