package org.rsmod.content.quest.area.kourend.ascentofarceuus

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_COUNCIL_REFUSED
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_FIND_LORD
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Mori @Inject constructor(private val quest: AscentOfArceuusQuest) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.arcquest_mori_visible") {
            startDialogue(it.npc) {
                when (quest.stage(player)) {
                    0 -> offerQuest()
                    STAGE_STARTED -> remindOfCouncil()
                    STAGE_COUNCIL_REFUSED -> reportCouncil()
                    else -> remindOfLord()
                }
            }
        }
        onOpNpc1("npc.arcquest_mori_postquest_visible") { startDialogue(it.npc) { remember() } }
    }

    private suspend fun Dialogue.offerQuest() {
        chatPlayer(quiz, "What happened here?")
        chatNpc(sad, "She's... she's dead... Thana...")
        if (!choice2(HELP, true, NOT_INVOLVED, false)) {
            stayOut()
            return
        }
        chatPlayer(quiz, HELP)
        if (!quest.meetsRequirements(player)) {
            chatNpc(sad, "I... Thank you for the offer. You can't help though. She's gone.")
            return
        }
        chatNpc(sad, "I... I don't know...")
        chatPlayer(
            neutral,
            "Right. Let's start with what actually happened. Take a moment to collect yourself " +
                "and then tell me everything.",
        )
        chatNpc(sad, "Okay... Thank you...")
        chatNpc(
            sad,
            "I'm Mori... I was going to the Library with my friend, Thana. Suddenly, I felt a " +
                "strange power all through me and then... she... she...",
        )
        chatNpc(sad, "...she just died!")
        chatPlayer(quiz, "Just like that? Was she ill?")
        chatNpc(
            sad,
            "The people of Arceuus don't get ill. We're immortal. We have been for a thousand " +
                "years, ever since the Ascent of Arceuus. This shouldn't happen... This can't " +
                "happen...",
        )
        when (choice3(ASCENT, 1, TELL_SOMEONE, 2, NOT_INVOLVED, 3)) {
            1 -> explainAscent()
            3 -> {
                stayOut()
                return
            }
        }
        chatPlayer(neutral, TELL_SOMEONE)
        chatNpc(
            sad,
            "You... You're right. We should let the Kourend Council know. Could you help? I " +
                "don't want to leave her.",
        )
        if (!startQuestPrompt(quest.quest)) {
            chatPlayer(neutral, "Actually I have something else to do.")
            chatNpc(sad, "Oh... Okay...")
            return
        }
        chatPlayer(neutral, "Of course I'll help.")
        quest.start(access)
        chatNpc(
            sad,
            "Thank you... Could you head to Kourend Castle and let Councillor Andrews know " +
                "what's happened? He's in charge of the Council.",
        )
        chatPlayer(neutral, "Will do. I'll be back soon.")
    }

    private suspend fun Dialogue.explainAscent() {
        chatPlayer(quiz, ASCENT)
        chatNpc(
            sad,
            "Yes... A long time ago, our leader, Trobin Arceuus, used the Dark Altar to discover " +
                "the secret of immortality. He came to us and let us share in this secret.",
        )
        chatNpc(sad, "The events of that day became known as the Ascent of Arceuus.")
        chatNpc(sad, "But something's gone wrong... Thana is dead and I don't know why!")
    }

    private suspend fun Dialogue.stayOut() {
        chatPlayer(neutral, NOT_INVOLVED)
        chatNpc(sad, "Oh... Okay...")
    }

    private suspend fun Dialogue.remindOfCouncil() {
        chatPlayer(neutral, "Hello again.")
        chatNpc(sad, "Hello. Have you spoken to Councillor Andrews yet?")
        chatPlayer(neutral, "Not yet.")
        chatNpc(sad, "Please hurry. You'll find him in Kourend Castle.")
    }

    private suspend fun Dialogue.reportCouncil() {
        chatPlayer(neutral, "Hello again.")
        chatNpc(sad, "Hello. Have you spoken to Councillor Andrews yet?")
        chatPlayer(neutral, "I have. The Council won't be helping I'm afraid.")
        chatNpc(
            sad,
            "Oh... I shouldn't be surprised I guess... The Council only care about helping " +
                "themselves.",
        )
        when (choice3(DISLIKE_COUNCIL, 1, WHAT_NOW, 2, "I need to go.", 3)) {
            1 -> criticiseCouncil()
            3 -> {
                chatPlayer(neutral, "I need to go.")
                return
            }
        }
        chatPlayer(quiz, WHAT_NOW)
        chatNpc(
            sad,
            "Well... if the Council won't help us, maybe Lord Arceuus will. He doesn't show his " +
                "face in public much these days but he can't ignore the death of one of his own.",
        )
        chatPlayer(quiz, "Good idea. Where can I find him?")
        quest.advance(player, STAGE_FIND_LORD)
        chatNpc(sad, "He'll be in the Tower of Magic, north west of here.")
    }

    private suspend fun Dialogue.criticiseCouncil() {
        chatPlayer(quiz, DISLIKE_COUNCIL)
        chatNpc(
            sad,
            "The Council are supposed to rule Kourend, but they never do anything for the " +
                "people. They shouldn't even exist anyway. They were only meant to rule until " +
                "the last king's daughter came of age.",
        )
        chatPlayer(quiz, "So what happened?")
        chatNpc(
            sad,
            "The Council declared her unfit for rule not long after the king died. She " +
                "disappeared soon after and no one knows what became of her. Now the Council are " +
                "the permanent rulers of Kourend.",
        )
        chatNpc(
            sad,
            "It was a waste of time even going to them. They were never going to care about " +
                "Thana.",
        )
    }

    private suspend fun Dialogue.remindOfLord() {
        chatPlayer(neutral, "Hello again.")
        chatNpc(sad, "Hello. Have you spoken to Lord Arceuus yet?")
        chatPlayer(neutral, "Not yet.")
        chatNpc(
            sad,
            "Please don't take too long. You'll find Lord Arceuus in the Tower of Magic.",
        )
    }

    private suspend fun Dialogue.remember() {
        chatPlayer(neutral, "Hello Mori.")
        chatNpc(
            sad,
            "Hello there. Thank you for helping us, you are a good friend to the people of " +
                "Arceuus.",
        )
        chatPlayer(quiz, "It's not a problem. What brings you here?")
        chatNpc(
            sad,
            "I come here quite often now. This is a nice quiet place for me to think and " +
                "reflect. It's my way of remembering Thana.",
        )
        chatPlayer(neutral, "I'll leave you in peace then.")
        chatNpc(sad, "Thank you friend.")
    }

    private companion object {
        const val HELP = "What can I do to help?"
        const val NOT_INVOLVED = "I shouldn't get involved."
        const val ASCENT = "The Ascent of Arceuus?"
        const val TELL_SOMEONE = "We should let someone know about this."
        const val DISLIKE_COUNCIL = "Sounds like you don't like the Council much."
        const val WHAT_NOW = "What should we do now?"
    }
}
