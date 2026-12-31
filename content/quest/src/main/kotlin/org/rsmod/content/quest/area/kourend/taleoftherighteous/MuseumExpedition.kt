package org.rsmod.content.quest.area.kourend.taleoftherighteous

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_ALTAR_SEEN
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_APPROVED
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_CREVICE_KNOWN
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_DUFFY_IN_CAVE
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_FIND_GNOSI
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_REPORT
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MuseumExpedition @Inject constructor(private val quest: TaleOfTheRighteousQuest) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.raids_temple_duffy_visible") { startDialogue(it.npc) { duffyAtTemple() } }
        onOpNpc1("npc.shayzienquest_duffy") { startDialogue(it.npc) { duffyInCave() } }
        onOpNpc1("npc.raids_temple_gnosi_visible") { startDialogue(it.npc) { gnosiAtTemple() } }
        onOpNpc1("npc.shayzienquest_gnosi") { startDialogue(it.npc) { gnosiInCave() } }
    }

    private suspend fun Dialogue.duffyAtTemple() {
        when (quest.stage(player)) {
            in 0 until STAGE_APPROVED -> brushOff()
            STAGE_APPROVED -> askForHelp()
            in STAGE_CREVICE_KNOWN until STAGE_ALTAR_SEEN -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(quiz, "Find anything in that cave?")
                chatPlayer(neutral, "Not yet.")
                chatNpc(
                    neutral,
                    "Well let us know when you do. It's on the western face of the mountain.",
                )
            }
            else -> {
                chatPlayer(neutral, "Hello again.")
                chatNpc(quiz, "Hello. Did you find anything in that cave?")
                chatPlayer(
                    neutral,
                    "I did. There was a weird looking lizardman along with a strange altar.",
                )
                chatNpc(quiz, "A lizardman? Is it safe?")
                chatPlayer(neutral, "Don't worry, I took care of it.")
                chatNpc(neutral, "Well in that case, we'll go take a look.")
                quest.advance(player, STAGE_DUFFY_IN_CAVE)
            }
        }
    }

    private suspend fun Dialogue.brushOff() {
        chatPlayer(quiz, "Hello. What are you doing here?")
        chatNpc(
            neutral,
            "Duffy's the name. I'm a natural historian from Varrock Museum. My team and I are " +
                "here to explore this mountain.",
        )
        chatPlayer(
            quiz,
            "It's just an old mountain isn't it? What natural history are you hoping to find here?",
        )
        chatNpc(
            laugh,
            "Bahaha, you adventurers are all the same, never seeing past the fights and treasure...",
        )
        chatNpc(
            neutral,
            "This Mountain is steeped in natural history, but our main focus is to study the " +
                "lizard creatures that surround this area.",
        )
        chatPlayer(quiz, "You're studying lizardmen?")
        chatNpc(
            neutral,
            "Indeed, they're a fascinating species! We're hoping to learn about their origins " +
                "and how they've evolved.",
        )
        chatNpc(
            neutral,
            "However, we're not very familiar with this region so we've enlisted the help of the " +
                "Kourend Grand Library to aid us in our research.",
        )
        chatPlayer(quiz, "What have you learned so far?")
        chatNpc(
            neutral,
            "Well, we have a theory that lizard creatures aren't natural at all, but were " +
                "created by dark magical experiments.",
        )
        chatNpc(
            neutral,
            "Right now we're looking for evidence to prove this theory, but's it's proving " +
                "somewhat difficult.",
        )
        chatPlayer(quiz, "Can I help at all?")
        chatNpc(
            laugh,
            "No thanks adventurer, natural history studies are delicate and precise... but if we " +
                "ever need something haphazardly destroyed we'll let you know.",
        )
        chatPlayer(
            sad,
            "Not all adventurers only care about fighting, you know... I was only offering to help.",
        )
        chatNpc(
            neutral,
            "We don't need your help. Run along now, go and play in the dungeons with the other " +
                "adventurers. I hear they're full of monsters to fight!",
        )
        chatNpc(laugh, "Try not to get yourself killed, it would be such a tragedy!")
    }

    private suspend fun Dialogue.askForHelp() {
        chatPlayer(quiz, "Hello. Are you Duffy?")
        chatNpc(quiz, "That's me. Do you need something?")
        chatPlayer(
            neutral,
            "Lord Shayzien told me that you might be able to help with some research I'm doing.",
        )
        chatNpc(laugh, "I'm rather busy with my own research.")
        chatPlayer(neutral, "Please. It's important.")
        chatNpc(quiz, "Well what is it?")
        chatPlayer(
            neutral,
            "I'm trying to retrace the steps of an expedition ordered by King Shayzien VII. I " +
                "believe something important was found on that expedition, but I don't know what.",
        )
        chatNpc(quiz, "Interesting. So you don't know anything about what they found?")
        chatPlayer(
            neutral,
            "I have a quote which I believe is from someone on the expedition.",
        )
        chatPlayer(neutral, PhileasRimor.LIZARD_MESSAGE)
        chatNpc(
            neutral,
            "Fascinating. We've been researching the lizard creatures here for a while now. We " +
                "have reason to believe they are not of natural origin and may in fact have been " +
                "created by Xeric or his followers.",
        )
        chatNpc(
            neutral,
            "But this quote of yours suggests the lizardmen may have existed during the time of " +
                "King Shayzien VII, before Xeric's rule.",
        )
        chatPlayer(quiz, "So will you help me?")
        chatNpc(
            neutral,
            "Yes. This is definitely worth pursuing. In fact, I think I know where we should begin.",
        )
        chatPlayer(quiz, "Where?")
        quest.advance(player, STAGE_CREVICE_KNOWN)
        chatNpc(
            neutral,
            "We recently found a small crevice on the western face of the mountain. It seems to " +
                "be manmade and appears to be older than the rest of the caves around here.",
        )
        chatPlayer(neutral, "Alright, I'll start there.")
    }

    private suspend fun Dialogue.duffyInCave() {
        if (quest.stage(player) == STAGE_COMPLETE) {
            chatPlayer(quiz, "How are things going?")
            chatNpc(
                neutral,
                "Good thanks. Now that we've found this cave, we're learning more about the " +
                    "lizardmen than ever before.",
            )
            return
        }
        // UNVERIFIED: that he repeats this until the quest is complete.
        chatNpc(
            neutral,
            "This cave is quite fascinating. We could really be on to something big here.",
        )
        chatPlayer(quiz, "What have you discovered?")
        chatNpc(
            neutral,
            "We've never come across lizards like the ones in this cave before. It would appear " +
                "that they are a previously undiscovered species.",
        )
        chatPlayer(quiz, "Interesting.")
        chatNpc(
            neutral,
            "That's nothing. The really interesting part is that these lizards appear to be " +
                "directly related to the lizardmen that roam this region.",
        )
        chatPlayer(quiz, "So this is where the lizardmen came from?")
        chatNpc(
            neutral,
            "It would appear so. That's not all though. This cave definitely predates Xeric, who " +
                "we originally believed to be the creator of the lizardmen.",
        )
        chatPlayer(quiz, "So who did create them?")
        chatNpc(
            neutral,
            "Impossible to say for sure, but with what we've already learnt about King Shayzien " +
                "VII, I do wonder if he was the one responsible.",
        )
        chatPlayer(
            quiz,
            "But if King Shayzien VII did create the lizardmen, why did they fight for Xeric?",
        )
        chatNpc(
            neutral,
            "There are some who believe that King Shayzien VII and Xeric were one and the same. " +
                "They claim that after his death, the King was resurrected by his followers, " +
                "taking on the name Xeric.",
        )
        quest.advance(player, STAGE_FIND_GNOSI)
        chatNpc(
            neutral,
            "Anyway, I'm going to carry on with my research. I'd recommend you talk to Gnosi. " +
                "She's made some interesting discoveries of her own.",
        )
    }

    private suspend fun Dialogue.gnosiAtTemple() {
        chatPlayer(quiz, "Hello. What do you do here?")
        chatNpc(
            neutral,
            "My name is Gnosi. I am here to assist the Varrock Museum in their research.",
        )
        chatPlayer(
            quiz,
            "I didn't know the Varrock Museum was familiar with this continent. What research " +
                "are you conducting?",
        )
        chatNpc(
            neutral,
            "We're studying the history of the region, origins of the lizardmen and how it all " +
                "connects to Xeric.",
        )
        chatNpc(
            neutral,
            "We've wanted to study this place for a while, but haven't been able to explore due " +
                "to lizardmen blocking the way.",
        )
        chatNpc(
            neutral,
            "But now that the Shayzien Army have cleared the path and discovered the Chambers of " +
                "Xeric in the process, there is much to explore!",
        )
        askAboutXeric()
    }

    private suspend fun Dialogue.gnosiInCave() {
        if (quest.stage(player) == STAGE_COMPLETE) {
            chatPlayer(quiz, "Hello. How's it going?")
            chatNpc(
                neutral,
                "The discovery of this cave could change everything. We might finally be able to " +
                    "discover the link between the lizardmen, the Chambers of Xeric and Xeric " +
                    "himself.",
            )
            askAboutXeric()
            return
        }
        if (quest.stage(player) < STAGE_FIND_GNOSI) {
            // UNVERIFIED: that Gnosi waits until the player has spoken to Duffy.
            chatNpc(neutral, "You should speak to Duffy first.")
            return
        }
        // UNVERIFIED: that she repeats all of it once she has explained the altar.
        explainAltar()
    }

    private suspend fun Dialogue.explainAltar() {
        chatPlayer(quiz, "Hello. Duffy said you'd found something interesting.")
        chatNpc(
            neutral,
            "The Dark Altar was the key to Xeric's power. Because of it, he was able to rule " +
                "Kourend unopposed for nearly a hundred years. His reign was so dark, it became " +
                "known as the Age of Strife.",
        )
        chatNpc(
            neutral,
            "Once he was finally defeated, Xeric came to Quidamortem and built the Chambers of " +
                "Xeric deep below the mountain.",
        )
        chatNpc(
            neutral,
            "For many years we've tried to work out how he managed to survive out here without " +
                "the power of the Dark Altar. Thanks to this cave, I think we've found the answer.",
        )
        chatPlayer(quiz, "What is it?")
        chatNpc(
            neutral,
            "This altar, it seems to give off the same power as the Dark Altar.",
        )
        chatPlayer(quiz, "So this altar was how Xeric kept his power after he was defeated?")
        chatNpc(neutral, "I believe so.")
        chatPlayer(quiz, "But why is it here?")
        chatNpc(
            neutral,
            "It appears to be manmade. I believe this altar was created to amplify the power of " +
                "the Dark Altar, allowing it to reach areas it previously couldn't.",
        )
        chatNpc(neutral, "This discovery does bring about an intriguing question though.")
        chatPlayer(quiz, "What is it?")
        chatNpc(
            neutral,
            "The altar here is still giving out power. That means Xeric could have potentially " +
                "used it to live for hundreds of years after his defeat. It's long been believed " +
                "that Xeric eventually died here, but what if he didn't?",
        )
        chatPlayer(neutral, "That's a worrying thought.")
        chatNpc(
            neutral,
            "Indeed. I'm going to stay here and continue working. Do you mind heading to the " +
                "library to let them know what we've discovered.",
        )
        chatPlayer(
            neutral,
            "Actually, Lord Shayzien asked me to go to him first with any discoveries.",
        )
        quest.advance(player, STAGE_REPORT)
        chatNpc(
            neutral,
            "Hmm, I can see why he would take an interest. Very well, go let him know what we've " +
                "found.",
        )
        chatPlayer(neutral, "Will do, see you later.")
    }

    private suspend fun Dialogue.askAboutXeric() {
        while (true) {
            when (choice3(WHO_IS_XERIC, 1, WHAT_CHAMBERS, 2, GOODBYE, 3)) {
                1 -> describeXeric()
                2 -> if (!askAboutChambers()) return
                else -> {
                    chatPlayer(neutral, GOODBYE)
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.describeXeric() {
        chatPlayer(quiz, WHO_IS_XERIC)
        chatNpc(
            neutral,
            "Xeric was an incredibly powerful dark mage. He ruled Great Kourend for ten decades.",
        )
        chatNpc(
            neutral,
            "If you'd like to find out more you should visit the Historical Archive at the Grand " +
                "Library.",
        )
    }

    /** Returns false once the player says goodbye. */
    private suspend fun Dialogue.askAboutChambers(): Boolean {
        chatPlayer(quiz, WHAT_CHAMBERS)
        chatNpc(
            neutral,
            "At the summit of this mountain we've found an ancient temple and a vast network of " +
                "caves that we believe were formed by Xeric and his followers.",
        )
        chatNpc(
            neutral,
            "The discovery of the Chambers tells us Xeric invested significant time and " +
                "resources here, yet it was never documented.",
        )
        chatNpc(
            neutral,
            "While much of Kourend's history under Xeric remains unknown, it is very surprising " +
                "to discover such a huge area that was previously undiscovered to us.",
        )
        val topic =
            menu(
                MAY_EXPLORE to MAY_EXPLORE,
                WHAT_PURPOSE to WHAT_PURPOSE,
                WHO_IS_XERIC to WHO_IS_XERIC,
                GOODBYE to GOODBYE,
            )
        when (topic) {
            MAY_EXPLORE -> {
                chatPlayer(quiz, MAY_EXPLORE)
                chatNpc(
                    neutral,
                    "Of course, though be careful. The dangers of the Chambers of Xeric are as " +
                        "yet unknown. You should take a strong group of companions with you.",
                )
            }
            WHAT_PURPOSE -> describePurpose()
            WHO_IS_XERIC -> describeXeric()
            else -> {
                chatPlayer(neutral, GOODBYE)
                return false
            }
        }
        return true
    }

    private suspend fun Dialogue.describePurpose() {
        chatPlayer(quiz, WHAT_PURPOSE)
        chatNpc(
            neutral,
            "When he ruled Kourend, we know Xeric performed experiments on the living, using " +
                "power drawn from the Dark Altar. After he was overthrown, he would have needed " +
                "a new source of power.",
        )
        if (quest.stage(player) == STAGE_COMPLETE) {
            chatNpc(
                neutral,
                "We believe this altar is that source. It seems to act as an amplifier for the " +
                    "Dark Altar.",
            )
            chatNpc(
                neutral,
                "As for what he used the Chambers for, that we still don't know. There's a lot " +
                    "of creatures in the Chambers. Maybe he used them in his experiments.",
            )
            return
        }
        chatNpc(
            neutral,
            "We believe he came here to seek it. Xeric would also have required a source of many " +
                "creatures for these experiments, and the Chambers certainly contain many of " +
                "those!",
        )
        chatNpc(
            neutral,
            "He must have also had some form of teleportation in order to reach the temple " +
                "unnoticed.",
        )
        chatNpc(
            neutral,
            "With time and careful study we will uncover these secrets and be able to answer " +
                "these questions.",
        )
    }

    private companion object {
        const val WHO_IS_XERIC = "Who is Xeric?"
        const val WHAT_CHAMBERS = "What are the Chambers of Xeric?"
        const val MAY_EXPLORE = "Can I explore the Chambers?"
        const val WHAT_PURPOSE = "What do you think Xeric used this area for?"
        const val GOODBYE = "Goodbye."
    }
}
