package org.rsmod.content.quest.area.kourend.taleoftherighteous

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_APPROVED
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_FIND_LORD
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_FIND_PARCEL
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_HOUSE_RANSACKED
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_REPORT
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LordShayzien @Inject constructor(private val quest: TaleOfTheRighteousQuest) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(LORD) { startDialogue(it.npc) { lordShayzien() } }
    }

    private suspend fun Dialogue.lordShayzien() {
        val stage = quest.stage(player)
        chatPlayer(happy, "Hello.")
        when (stage) {
            STAGE_FIND_LORD -> askPermission()
            // UNVERIFIED: that he asks this until the discoveries are complete.
            in STAGE_APPROVED until STAGE_REPORT -> {
                chatNpc(quiz, "How's your expedition citizen?")
                chatPlayer(neutral, "I haven't started yet.")
                chatNpc(
                    neutral,
                    "Well if you require assistance, I'd recommend talking to Historian Duffy on " +
                        "Quidamortem. He's been researching the mountain for a while.",
                )
            }
            STAGE_REPORT -> reportDiscoveries()
            STAGE_FIND_PARCEL -> {
                chatNpc(quiz, ASK_FOR_PARCEL)
                chatPlayer(neutral, "Not yet.")
                chatNpc(neutral, "Well go and fetch it then. I need to see it for myself.")
            }
            STAGE_HOUSE_RANSACKED -> {
                reportRansackedHouse()
                quest.complete(access) { continueAfterScroll() }
            }
            STAGE_COMPLETE -> {
                if (quest.isOwedReward(player)) {
                    chatNpc(neutral, "Here citizen. Your reward for helping with the expedition.")
                    quest.claimReward(access)
                }
                answerQuestions()
            }
            // UNVERIFIED: that he also says this between the start and Phileas' request.
            else -> chatNpc(neutral, "Can't talk right now citizen. I'm very busy.")
        }
    }

    private suspend fun ProtectedAccess.continueAfterScroll() {
        startDialogue {
            chatNpcSpecific(NAME, LORD, quiz, "Need anything else citizen?")
            answerQuestions()
        }
    }

    private suspend fun Dialogue.askPermission() {
        chatNpc(quiz, "What do you need citizen?")
        chatPlayer(
            neutral,
            "I'd like to perform some research on Mount Quidamortem, but I need your permission " +
                "to do so.",
        )
        chatNpc(
            neutral,
            "Quite right. Quidamortem is a dangerous place and I don't want to be ordering my " +
                "troops on any unnecessary rescue missions.",
        )
        chatNpc(quiz, "So, tell me about your research.")
        chatPlayer(
            neutral,
            "Many years ago there was an expedition to Quidamortem ordered by King Shayzien VII. " +
                "The expedition supposedly ended in failure.",
        )
        chatNpc(quiz, "But?")
        chatPlayer(
            neutral,
            "But I have reason to believe that wasn't the case. I think something was discovered " +
                "on that expedition. I want to find out what it was.",
        )
        chatNpc(neutral, "Fair enough. I will approve your research, on one condition.")
        chatPlayer(quiz, "What is it?")
        chatNpc(
            neutral,
            "If you discover anything, you will bring it to me first. King Shayzien VII was my " +
                "ancestor and I want to be made aware of any discoveries that would present him " +
                "in a bad light.",
        )
        chatPlayer(
            quiz,
            "But surely the library should be made aware of any important discoveries?",
        )
        chatNpc(
            neutral,
            "They will be made aware. But only after I have reviewed the discoveries first.",
        )
        chatPlayer(neutral, "Hmm. Fair enough.")
        quest.advance(player, STAGE_APPROVED)
        chatNpc(
            neutral,
            "Excellent. Consider your research approved. If you require assistance with your " +
                "work, I'd recommend talking to Historian Duffy on Quidamortem. He's been " +
                "researching the mountain for a while.",
        )
        chatNpc(neutral, "Good luck citizen.")
    }

    private suspend fun Dialogue.reportDiscoveries() {
        chatNpc(quiz, "How is your research going citizen?")
        chatPlayer(neutral, "We've made some important discoveries.")
        chatNpc(quiz, "Well?")
        chatPlayer(
            neutral,
            "We've discovered a small cave on the western face of Quidamortem. It's manmade and " +
                "it predates the time of Xeric.",
        )
        chatPlayer(
            neutral,
            "Inside, we found an altar. It seems to be giving off the same power as the Dark Altar.",
        )
        chatPlayer(
            neutral,
            "We also discovered a unique lizard species, one that shares many similarities with " +
                "the lizardmen.",
        )
        chatNpc(quiz, "What does that mean?")
        chatPlayer(
            neutral,
            "It seems that this cave was the origin of the lizardmen. The fact that it predates " +
                "Xeric suggests the lizardmen do as well.",
        )
        chatNpc(quiz, "You believe they were the creation of my ancestor?")
        chatPlayer(neutral, "Hard to say for sure. It would make sense though.")
        chatNpc(quiz, "How so?")
        chatPlayer(
            neutral,
            "From the evidence we have, I believe that King Shayzien VII ordered an expedition " +
                "to Quidamortem, hoping to discover a suitable species for his lizardman project.",
        )
        chatPlayer(
            neutral,
            "Once the expedition found one, he had them killed to keep the discovery a secret.",
        )
        chatNpc(neutral, "But we don't have proof?")
        chatPlayer(neutral, "Not definitive, but there's a lot of evidence.")
        chatNpc(
            neutral,
            "So you claim. However, you never actually told me where this evidence came from.",
        )
        chatPlayer(
            neutral,
            "It started with a parcel delivered to Phileas Rimor. It contained a journal written " +
                "by King Shayzien VII himself. The journal mentioned creatures on Quidamortem.",
        )
        chatNpc(
            quiz,
            "A parcel? King Shayzien VII's journal was delivered in a parcel? Who sent it?",
        )
        chatPlayer(neutral, "I don't know.")
        quest.advance(player, STAGE_FIND_PARCEL)
        chatNpc(
            neutral,
            "Well you need to find out. Go to Phileas Rimor and retrieve this parcel. I need to " +
                "see it for myself.",
        )
        chatPlayer(neutral, "Eugh, so much walking. Fine, I'll go see Phileas.")
    }

    private suspend fun Dialogue.reportRansackedHouse() {
        chatNpc(quiz, ASK_FOR_PARCEL)
        chatPlayer(
            neutral,
            "I'm afraid not. I went to see Phileas but his home was trashed and he was gone.",
        )
        chatNpc(quiz, "Gone? That's not good.")
        chatPlayer(quiz, "What do we do now?")
        chatNpc(
            neutral,
            "I'll open an investigation into this immediately. Hopefully we can find out what " +
                "happened to Phileas.",
        )
        chatPlayer(quiz, "What about the research?")
        chatNpc(
            neutral,
            "I'm afraid that without that parcel we don't have anything to link King Shayzien " +
                "VII to your discoveries.",
        )
        chatNpc(
            neutral,
            "However, the rest of your research is still valid. I'll contact the research team " +
                "on the mountain and make sure their discoveries are documented in the Arceuus " +
                "Library.",
        )
        chatPlayer(quiz, "Anything I can do?")
        chatNpc(
            neutral,
            "You've done enough for now citizen. I'll be in touch if we require your assistance " +
                "again. For now, here is payment for your time.",
        )
    }

    private suspend fun Dialogue.answerQuestions() {
        while (true) {
            when (choice4(YOURSELF, 1, SHAYZIEN, 2, PLANS, 3, GOODBYE, 4)) {
                1 -> describeHimself()
                2 -> describeShayzien()
                3 -> describePlans()
                else -> {
                    chatPlayer(neutral, GOODBYE)
                    lordSays("Farewell citizen.")
                    return
                }
            }
            chatNpcSpecific(NAME, LORD, quiz, "Anything else I can help you with citizen?")
        }
    }

    private suspend fun Dialogue.describeHimself() {
        chatPlayer(quiz, YOURSELF)
        lordSays(
            "Well citizen, you are speaking to Lord Shiro Shayzien. I am the ruler of Shayzien " +
                "and the commander-in-chief of the Shayzien Army."
        )
        chatPlayer(quiz, "How long have you held this position?")
        lordSays(
            "Since my father passed away four years ago. He was a good man who took the defence " +
                "of Kourend very seriously. I have been working hard to continue his legacy."
        )
    }

    private suspend fun Dialogue.describeShayzien() {
        chatPlayer(quiz, SHAYZIEN)
        lordSays(
            "Most citizens of Shayzien are part of the Shayzien Army in some form or other. We " +
                "are responsible for defending Kourend against external and internal threats."
        )
        chatPlayer(quiz, "What are the current threats against Kourend?")
        lordSays(
            "Externally, we have recently being dealing with increased lizardman activity. We've " +
                "also been keeping a close eye on Varlamore to the south, just in case they try " +
                "anything."
        )
        lordSays(
            "Internally, we have seen a rise in gang crime across the kingdom. It seems to be " +
                "especially prevalent in Port Piscarilius."
        )
        chatPlayer(quiz, "How do you tackle these issues?")
        lordSays(
            "By doing what we do best citizen. There's no threat that can't be defeated by a " +
                "Shayzien soldier with a sword in their hand."
        )
    }

    private suspend fun Dialogue.describePlans() {
        chatPlayer(quiz, PLANS)
        lordSays("Our war plans? I'm afraid most of that is confidential.")
        lordSays(
            "What I can tell you is that our main focus right now is the lizardman threat. We've " +
                "moved a great number of troops into the Kebos Lowlands to combat the issue."
        )
        chatPlayer(quiz, "Is that going well?")
        lordSays(
            "Absolutely, we've pushed the lizardmen back to the point where we're finally able " +
                "to allow citizens such as yourself into the region."
        )
    }

    private suspend fun Dialogue.lordSays(text: String) {
        chatNpcSpecific(NAME, LORD, neutral, text)
    }

    private companion object {
        const val LORD = "npc.shiro_shayzien_vis"
        const val NAME = "Lord Shiro Shayzien"
        const val ASK_FOR_PARCEL = "Do you have the parcel citizen?"
        const val YOURSELF = "Tell me about yourself."
        const val SHAYZIEN = "Tell me about Shayzien."
        const val PLANS = "Tell me about your plans."
        const val GOODBYE = "Goodbye."
    }
}
