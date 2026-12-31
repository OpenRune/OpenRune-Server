package org.rsmod.content.quest.area.kourend.ascentofarceuus

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_FIGHT_SOUL
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_FIND_GRAVE
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_FIND_TASAKAAL
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_SOUL_FREED
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Tasakaal
@Inject
constructor(private val quest: AscentOfArceuusQuest, private val altar: DarkAltar) :
    PluginScript() {
    override fun ScriptContext.startup() {
        for (npc in listOf(KET, MEJ, XIL)) {
            onOpNpc1(npc) { startDialogue { tasakaal() } }
        }
    }

    private suspend fun Dialogue.tasakaal() {
        val stage = quest.stage(player)
        when {
            quest.hasReached(player, STAGE_COMPLETE) -> discussFurther()
            stage < STAGE_FIND_TASAKAAL -> {
                turnAway()
                chatPlayer(neutral, "How friendly.")
            }
            stage == STAGE_FIND_TASAKAAL -> {
                turnAway()
                seekHelp()
                bargain()
                hearTask()
            }
            stage in STAGE_FIND_GRAVE..STAGE_FIGHT_SOUL -> {
                mej("The human returns.")
                chatPlayer(quiz, "What did you want me to do again?")
                xil("Free the trapped soul.")
                ket("You'll find it in a grave.")
                xil("By the battlefront to the south.")
            }
            stage == STAGE_SOUL_FREED -> hearAnswer()
            // UNVERIFIED: that they still say this once the device is destroyed.
            else -> {
                mej("The human returns.")
                chatPlayer(quiz, "What am I meant to be doing again?")
                ket("Go to the Dark Altar.")
                mej("Find and destroy the construct.")
                xil("And Arceuus will be saved.")
            }
        }
    }

    private suspend fun Dialogue.turnAway() {
        xil("Human.")
        ket("Leave us.")
        mej("Your presence is not desired.")
    }

    private suspend fun Dialogue.seekHelp() {
        chatPlayer(
            neutral,
            "But I need your help! I was sent by Asteros Arceuus, son of Lord Trobin Arceuus.",
        )
        ket("Arceuus.")
        xil("We know that name.")
        mej("The name of a liar.")
        chatPlayer(quiz, "Liar?")
        xil("They came to us. Two of them.")
        mej("The brother and the husband.")
        xil("Her time was running out. They wanted to give her more.")
        mej("We granted them knowledge. To give her more time.")
        ket("But they misused it. And the world suffered.")
        chatPlayer(quiz, "This knowledge? You mean immortality?")
        ket("In a way. But it was not meant for that.")
        mej("Time was what it was meant for. But time still runs out.")
        xil("They put an end to time. They endangered the balance.")
        chatPlayer(quiz, "What balance?")
        ket("For every death, there must be life.")
        xil("For every life, there must be death.")
        mej("This balance is what we serve.")
        ket("For without balance, the world burns.")
        chatPlayer(confused, "You're very confusing, you know that right?")
        ket("Perhaps.")
        xil("Perhaps our knowledge is beyond your understanding.")
    }

    private suspend fun Dialogue.bargain() {
        chatPlayer(
            quiz,
            "Well thankfully I didn't come here for knowledge. I came here for help. The Dark " +
                "Altar is failing and the people of Arceuus are in danger. I need you to help me " +
                "find the cause.",
        )
        mej("The people of Arceuus have had their time.")
        xil("This will restore balance.")
        ket("Why should we help them?")
        chatPlayer(neutral, "*sigh*<br>It can never be easy can it.")
        chatPlayer(
            neutral,
            "Fine. If you help me save the people of Arceuus, then I will help you.",
        )
        xil("You assume we need help.")
        chatPlayer(
            neutral,
            "I've done this enough times to know that everyone wants something, even the masters " +
                "of life and death.",
        )
        mej("Interesting. Maybe the human is not as stupid as it looks.")
        chatPlayer(neutral, "Well I've been known to have my moments.")
        ket("Very well human.")
        mej("We admit, the Arceuus people do have their uses.")
        xil("Their work with souls has been useful in helping to maintain the balance.")
        mej("We will help them. But first, you will serve us.")
        chatPlayer(quiz, "Excellent. What do you need from me?")
    }

    private suspend fun Dialogue.hearTask() {
        xil("To the south lies a battlefront.")
        ket("There is a grave there. Within it lies a soul, trapped inside a corpse.")
        quest.advance(player, STAGE_FIND_GRAVE)
        mej("Free this soul. In return, we will provide our help.")
        chatPlayer(quiz, "So you just want me to kill a zombie?")
        ket("A zombie is soulless. An empty shell, reanimated by magic.")
        mej("This is a soul. Trapped in this world, when it should have long departed.")
        xil("Its existence is an affront to the balance.")
        chatPlayer(neutral, "Seems pretty simple.")
        mej("Which is why it falls to you.")
        ket("Consider it a test.")
        xil("If you pass.")
        ket("We may have further use for you.")
        chatPlayer(confused, "Hmmm. Very well. I'll go and free this soul.")
    }

    private suspend fun Dialogue.hearAnswer() {
        xil("The human returns.")
        chatPlayer(neutral, "I've dealt with the trapped soul.")
        ket("You have done well.")
        mej("The balance has been restored.")
        xil("And now we shall help you.")
        mej("While you were busy, so were we.")
        ket("We have found the cause of your problem.")
        chatPlayer(quiz, "What is it?")
        xil("You said the Altar was failing.")
        mej("This is not correct.")
        ket("The Altar is fine, but its power has been redirected.")
        chatPlayer(quiz, "Redirected where?")
        mej("To a construct, built by a mortal.")
        ket("Right next to the Altar.")
        xil("Find it. Destroy it.")
        mej("And Arceuus will be saved.")
        altar.hideDevice(player)
        chatPlayer(
            neutral,
            "So I just have to go to the Dark Altar, find this device and then destroy it. " +
                "Sounds easy enough.",
        )
        ket("Then you have what you need.")
        xil("You can leave us.")
        mej("Go and save your people.")
    }

    private suspend fun Dialogue.discussFurther() {
        mej("The human returns.")
        while (true) {
            when (
                menu(YOURSELVES to 1, SOUL to 2, FURTHER_USE to 3, HATRED to 4, "Goodbye." to 5)
            ) {
                1 -> describeThemselves()
                2 -> explainSoul()
                3 -> explainTest()
                4 -> explainHatred()
                5 -> {
                    chatPlayer(neutral, "Goodbye.")
                    mej("Farewell human.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.describeThemselves() {
        chatPlayer(quiz, YOURSELVES)
        ket("We are the Tasakaal.")
        mej("We serve the balance.")
        xil("Between life.")
        mej("And death.")
        chatPlayer(quiz, "Balance? So you serve Guthix?")
        xil("A pretender.")
        mej("We serve another power.")
        ket("A higher power.")
        chatPlayer(quiz, "What power?")
        mej("One beyond your understanding.")
        chatPlayer(quiz, "Why do you serve this power?")
        xil("The anima of this world, it is fed by life.")
        mej("Without life, there is no anima.")
        ket("But life can also destroy. It can endanger the anima.")
        xil("So life must be kept in check.")
        mej("This is our purpose.")
        chatPlayer(quiz, "And you were given this purpose?")
        ket("Yes.")
        mej("And no.")
        ket("Our purpose was to wait. But we saw the world burn.")
        xil("We could not stand by and watch.")
        mej("So we left our people. Left our home.")
        xil("And took on a new purpose.")
        chatPlayer(confused, "I'm still not sure I understand.")
        ket("Maybe you never will.")
    }

    private suspend fun Dialogue.explainSoul() {
        chatPlayer(quiz, SOUL)
        xil("Upon death, a soul should leave this world.")
        mej("And move to the one beyond.")
        ket("This soul remained.")
        xil("It endangered the balance.")
        chatPlayer(quiz, "Was it always there?")
        mej("No.")
        ket("The body was of one who died a long time ago.")
        xil("But the soul was of one who died more recently.")
        ket("It possessed this body.")
        mej("We know not why.")
        chatPlayer(quiz, "Is this something that often happens?")
        xil("No.")
        mej("It is a concerning occurrence.")
        ket("We believe a mortal to be involved.")
        xil("Meddling.")
        mej("Where one should not meddle.")
        chatPlayer(neutral, "Interesting...")
    }

    private suspend fun Dialogue.explainTest() {
        chatPlayer(quiz, FURTHER_USE)
        xil("We did.")
        chatPlayer(quiz, "What did you mean by that?")
        ket("The task you performed.")
        xil("It was a menial one.")
        mej("Another could have filled your role.")
        ket("But you showed promise.")
        mej("So we tested you.")
        xil("You passed.")
        chatPlayer(
            quiz,
            "You said it was an important task. Now you say it's a menial one. Which is it?",
        )
        mej("An important task can still be menial.")
        xil("There is no contradiction here.")
        chatPlayer(neutral, "Hmmm... If you say so.")
        chatPlayer(
            quiz,
            "So why was it only a small task? Surely saving the Arceuus people was worth more " +
                "than that.",
        )
        ket("You assume it was a trade.")
        mej("You assume wrong.")
        chatPlayer(quiz, "But you said I had to do it to save them?")
        xil("Incorrect.")
        mej("We had already committed to saving Arceuus.")
        ket("But we needed time to determine the problem.")
        mej("While we worked, you needed purpose.")
        xil("So we gave you one.")
        chatPlayer(sad, "I feel a little bit used.")
        ket("Then you should have paid more attention.")
        chatPlayer(quiz, "So what is the further use you have for me?")
        xil("None.")
        ket("For now.")
        mej("But we will call on you again.")
        xil("That, we can guarantee.")
    }

    private suspend fun Dialogue.explainHatred() {
        chatPlayer(quiz, HATRED)
        ket("We granted them knowledge.")
        xil("For a specific purpose.")
        mej("But they misused it.")
        chatPlayer(quiz, "Them? Who else was there?")
        xil("Another.")
        chatPlayer(quiz, "Another?")
        mej("Another.")
        chatPlayer(neutral, "I can see we're not going to get anywhere here.")
    }

    private suspend fun Dialogue.ket(text: String) = speak("Kaal-Ket-Jor", KET, text)

    private suspend fun Dialogue.mej(text: String) = speak("Kaal-Mej-San", MEJ, text)

    private suspend fun Dialogue.xil(text: String) = speak("Kaal-Xil-Dar", XIL, text)

    private suspend fun Dialogue.speak(name: String, type: String, text: String) =
        chatNpcSpecific(name, type, mesanim("mesanim.arcquest_tasakaal"), text)

    private companion object {
        const val KET = "npc.tasakaal_ket"
        const val MEJ = "npc.tasakaal_mej"
        const val XIL = "npc.tasakaal_xil"

        const val YOURSELVES = "Tell me about yourselves."
        const val SOUL = "Why did that soul need freeing?"
        const val FURTHER_USE = "You said you might have further use for me?"
        const val HATRED = "Why do you hate Lord Arceuus?"
    }
}
