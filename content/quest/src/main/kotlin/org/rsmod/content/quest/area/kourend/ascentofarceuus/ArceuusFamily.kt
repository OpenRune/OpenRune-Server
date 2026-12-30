package org.rsmod.content.quest.area.kourend.ascentofarceuus

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_DEVICE_SMASHED
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_FIND_TASAKAAL
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_NEWS_BROKEN
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_SOULS_FREED
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ArceuusFamily @Inject constructor(private val quest: AscentOfArceuusQuest) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(ASTEROS) { startDialogue(it.npc) { asteros() } }
        onOpNpc1("npc.trobin_arceuus_focus_visible") {
            startDialogue {
                chatPlayer(quiz, "Lord Arceuus?")
                asterosSays(
                    neutral,
                    "I'm afraid my father is deep in concentration and is unable to talk.",
                )
                asteros()
            }
        }
        onOpNpc1("npc.trobin_arceuus_visible") {
            startDialogue(it.npc) {
                if (quest.stage(player) == STAGE_DEVICE_SMASHED) thankPlayer() else greet()
            }
        }
    }

    private suspend fun Dialogue.asteros() {
        when (quest.stage(player)) {
            STAGE_SOULS_FREED -> {
                explainCrisis()
                discussDeath()
            }
            // UNVERIFIED: where the conversation goes on after it was cut short here.
            STAGE_NEWS_BROKEN -> discussDeath()
            in STAGE_FIND_TASAKAAL until STAGE_DEVICE_SMASHED ->
                asterosSays(
                    neutral,
                    "Please hurry to Mount Karuulm. The Tasakaal may be the only ones who can " +
                        "save us. You'll find the volcano on the other side of Lovakengj.",
                )
            STAGE_DEVICE_SMASHED ->
                asterosSays(
                    happy,
                    "Whatever you did, it seems to have worked. Everything is back to normal. " +
                        "You should talk to my father, he'll want to thank you.",
                )
            else ->
                asterosSays(
                    happy,
                    "You've done a great service to the people of Arceuus. Thank you.",
                )
        }
    }

    private suspend fun Dialogue.explainCrisis() {
        asterosSays(
            neutral,
            "Thank you for helping us out with those souls. As you can see, we're facing quite " +
                "the crisis.",
        )
        chatPlayer(quiz, "I don't understand. What's going on?")
        asterosSays(
            neutral,
            "I'm afraid we don't quite know ourselves yet. A short while ago, our instruments " +
                "detected fluctuations in power from the Dark Altar.",
        )
        asterosSays(
            neutral,
            "Before we could do anything, we all felt a strange loss of power, as if the Altar " +
                "had failed altogether.",
        )
        asterosSays(
            neutral,
            "My father was quick to act, using himself as a conduit to channel what little power " +
                "the Altar had left.",
        )
        asterosSays(
            neutral,
            "It seems the loss in power had an interesting impact on our experiments though. " +
                "Some trapped souls that we were working to free were suddenly released.",
        )
        quest.advance(player, STAGE_NEWS_BROKEN)
        asterosSays(
            neutral,
            "Alas, whatever happened seemed to cause them great pain, making them to go feral. " +
                "They are now at peace though, thanks to you.",
        )
    }

    private suspend fun Dialogue.discussDeath() {
        chatPlayer(
            sad,
            "Well I'm afraid I have some bad news which is likely related to this. A citizen of " +
                "Arceuus has died.",
        )
        asterosSays(
            shocked,
            "A death? No! My father acted as fast as he could, but it sounds like he was not " +
                "fast enough. This is a dark day for Arceuus.",
        )
        asterosSays(sad, "Tell me, who has fallen?")
        chatPlayer(sad, "Thana. Mori is with her next to the pond.")
        asterosSays(
            sad,
            "Dear Thana, you did not deserve this fate. Thank you for bringing this terrible " +
                "news to us. I will make sure someone is sent out to take care of Thana and Mori.",
        )
        chatPlayer(sad, "I still don't understand how this happened.")
        asterosSays(
            neutral,
            "Ever since the Ascent of Arceuus, our people have been kept alive by the Dark " +
                "Altar. Its power sustains our bodies in the same way yours is sustained by food " +
                "and drink.",
        )
        asterosSays(
            sad,
            "Without the power of the Dark Altar, there's nothing to keep our people alive. The " +
                "loss in power from the Altar will be what killed Thana.",
        )
        asterosSays(
            neutral,
            "The Altar is currently giving out a fraction of the power it normally would. The " +
                "only thing keeping us alive is my father. His strength won't last forever though.",
        )
        chatPlayer(quiz, "So what do we do?")
        asterosSays(
            neutral,
            "If we can't find and fix whatever has caused this loss of power, our people are " +
                "surely doomed. Now that those souls have been dealt with, we can perform tests " +
                "both here and at the Altar to try and find the problem.",
        )
        asterosSays(
            neutral,
            "Time is not on our side though, and I fear we won't be fast enough.",
        )
        chatPlayer(quiz, "Can I help?")
        revealSecret()
    }

    private suspend fun Dialogue.revealSecret() {
        asterosSays(
            neutral,
            "Well... There is a secret known only to a few of us. At any other time, I would " +
                "never dream of telling an outsider.",
        )
        asterosSays(
            neutral,
            "But our people's lives are in danger and you may well be the only one who can save " +
                "us.",
        )
        chatPlayer(quiz, "What is this secret?")
        asterosSays(
            neutral,
            "It's believed by most that the knowledge of immortality was discovered by my " +
                "father. The truth is, the discovery was not his.",
        )
        asterosSays(
            neutral,
            "To the west of here, lies the sulphur volcano of Mount Karuulm. Within live the " +
                "Tasakaal, three ancient beings with power over life and death. They granted my " +
                "father the knowledge that led to the Ascent of Arceuus.",
        )
        chatPlayer(quiz, "And you think they can help us?")
        asterosSays(
            neutral,
            "Their knowledge of the Dark Altar far exceeds ours. If anyone can help us, it's " +
                "them. Ideally I'd send one of our own, but I have no one to spare. You are the " +
                "only one who can help us.",
        )
        quest.advance(player, STAGE_FIND_TASAKAAL)
        chatPlayer(neutral, "I'd better not waste any time then.")
        asterosSays(
            neutral,
            "Thank you friend. You'll find Mount Karuulm on the other side of Lovakengj. Please " +
                "hurry.",
        )
    }

    private suspend fun Dialogue.asterosSays(mood: MesAnimType, text: String) {
        if (npc != null) chatNpc(mood, text)
        else chatNpcSpecific("Asteros Arceuus", ASTEROS, mood, text)
    }

    private suspend fun Dialogue.thankPlayer() {
        chatPlayer(quiz, "Lord Arceuus?")
        lordSays(
            "You're the one that saved our people. On behalf of all of Arceuus, I thank you."
        )
        chatPlayer(quiz, "So everything is okay now?")
        lordSays(
            "It seems so. A short while ago I felt the power of the Dark Altar return to normal " +
                "levels. I was safely able to stop my ritual and let the Altar work on its own " +
                "again."
        )
        lordSays("Now tell me, what was the cause of this and how did you stop it?")
        chatPlayer(
            neutral,
            "Your son recommended that I speak to the Tasakaal. They had me perform a task for " +
                "them but after that they agreed to help. They didn't seem to like you much " +
                "though.",
        )
        lordSays(
            "Well that's no surprise. The Tasakaal seem to feel that only they deserve " +
                "immortality. It's rather hypocritical of them. It clearly didn't stop them " +
                "helping you though."
        )
        chatPlayer(
            neutral,
            "They were reluctant, but they admitted that the people of Arceuus were useful to " +
                "them.",
        )
        lordSays(
            "Such is their way. They act superior to us, but the reality is they'll work with " +
                "anyone if they think it will further their aims."
        )
        lordSays("So how did they help you?")
        chatPlayer(
            neutral,
            "They found out that the power of the Altar was being redirected into a device " +
                "hidden nearby. I found the device and destroyed it.",
        )
        lordSays("A device? What was it?")
        chatPlayer(neutral, "I'm not sure, but the Tasakaal said it was made by a mortal.")
        lordSays(
            "The Tasakaal view everyone who isn't one of them as a mere mortal, even those of us " +
                "who have also achieved immortality. That doesn't narrow down the options very " +
                "much."
        )
        lordSays(
            "This is most concerning though. If someone deliberately sabotaged the Altar, who " +
                "knows what else they might do. I'll have someone recover the remains of this " +
                "device. Maybe we can work out where it came from."
        )
        lordSays(
            "For now though, I'd like to once again thank you for your help. Today was a dark " +
                "day for our people but without you it would have been our end. Please accept " +
                "these gifts. They are the least you deserve."
        )
        val lord = checkNotNull(npc)
        quest.complete(access) {
            startDialogue(lord) {
                lordSays("Now, can I help you further?")
                answerQuestions()
            }
        }
    }

    private suspend fun Dialogue.greet() {
        lordSays("Good day friend.")
        if (quest.isOwedReward(player)) {
            lordSays(
                "Thank you for helping our people. Please accept these gifts, they are the least " +
                    "you deserve."
            )
            if (!quest.claimReward(access)) {
                // UNVERIFIED: the message without enough room.
                access.mes("You do not have enough inventory space for the full reward.")
            }
        }
        answerQuestions()
    }

    private suspend fun Dialogue.answerQuestions() {
        while (true) {
            when (
                menu(YOURSELF to 1, ARCEUUS to 2, ASCENT to 3, PLANS to 4, "Goodbye." to 5)
            ) {
                1 -> describeHimself()
                2 -> describeArceuus()
                3 -> describeAscent()
                4 -> describePlans()
                5 -> {
                    chatPlayer(neutral, "Goodbye.")
                    lordSays("Farewell.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.describeHimself() {
        chatPlayer(quiz, YOURSELF)
        lordSays(
            "I am Trobin Arceuus, lord of Arceuus. It's a position I've held for a thousand " +
                "years, ever since the Ascent of Arceuus."
        )
        chatPlayer(neutral, "That's a long time. I guess you've seen quite a bit.")
        lordSays(
            "Indeed. I've been present at some of the most notable moments in Kourend's history."
        )
        lordSays(
            "I was there when King Agata IV was deposed, I was there when Kharedst the Builder " +
                "opened Kourend Castle and I was there when Emperor Imafore was executed."
        )
        lordSays(
            "I tend to keep out of public affairs these days though. My presence is often more " +
                "of a distraction than a benefit. It also means I can focus on my work in peace."
        )
        chatPlayer(quiz, "Your work?")
        lordSays(
            "The freeing of souls. There are many souls that find themselves trapped here after " +
                "death. My people and I do our best to release them."
        )
    }

    private suspend fun Dialogue.describeArceuus() {
        chatPlayer(quiz, ARCEUUS)
        lordSays(
            "If you find something magical in Kourend, chances are it came from Arceuus. Our " +
                "people have lived for a thousand years. The knowledge we've gained in that time " +
                "has resulted in many a magical discovery."
        )
        lordSays(
            "Most of our discoveries start with the Dark Altar. It is the source of our " +
                "immortality and our people dedicate their lives to studying it."
        )
        lordSays(
            "Our people also serves an important role in the wider world. We work to free " +
                "trapped souls so that they may pass on to the next world. It is a crucial task " +
                "that the Dark Altar helps us to perform."
        )
        chatPlayer(quiz, "Was the Dark Altar always here?")
        lordSays(
            "Impossible to say. The Dark Altar has been mentioned in records dating back to the " +
                "earliest days of Kourend. Before then, who knows."
        )
        chatPlayer(quiz, "You weren't around back then?")
        lordSays(
            "No. The Ascent of Arceuus didn't occur until after Xeric's Age of Strife, hundreds " +
                "of years after Kourend was formed."
        )
    }

    private suspend fun Dialogue.describeAscent() {
        chatPlayer(quiz, ASCENT)
        lordSays(
            "It was a thousand years ago, during the time of King Byrne II. I went to my people " +
                "and shared the secrets of immortality with them."
        )
        lordSays(
            "Not all of them accepted this gift of course, as was their right. Those that did, " +
                "were granted new bodies to house their souls. These bodies are sustained by the " +
                "Dark Altar."
        )
        chatPlayer(quiz, "It wasn't you that discovered this secret though was it?")
        lordSays(
            "No. It was granted to us by the Tasakaal. They are ancient beings, ones that make " +
                "us seem like mere children."
        )
        lordSays(
            "Their age and experience have granted them knowledge over life and death that we " +
                "can only dream of."
        )
        chatPlayer(
            neutral,
            "The Tasakaal don't like you very much. They called you a liar and claimed you " +
                "misused the knowledge.",
        )
        lordSays(
            "The events that led to the Ascent of Arceuus are more complicated than even the " +
                "Tasakaal know. But that is a story for another day."
        )
    }

    private suspend fun Dialogue.describePlans() {
        chatPlayer(quiz, PLANS)
        lordSays(
            "I had one of my people recover the remains of that device. The one that was " +
                "absorbing the Dark Altars power."
        )
        lordSays(
            "We're performing tests to see if we can learn more about it. We haven't made any " +
                "meaningful progress yet though."
        )
        lordSays(
            "Once we've learnt more about it, we'll be in a better position to determine our " +
                "next move."
        )
        lordSays(
            "I admit, the idea of someone sabotaging the Altar is more than a bit concerning. I " +
                "hope we can make some progress soon."
        )
    }

    private suspend fun Dialogue.lordSays(text: String) =
        chatNpc(mesanim("mesanim.arcquest_lord"), text)

    private companion object {
        const val ASTEROS = "npc.asteros_arceuus_vis"
        const val YOURSELF = "Tell me about yourself."
        const val ARCEUUS = "Tell me about Arceuus."
        const val ASCENT = "Tell me about the Ascent of Arceuus."
        const val PLANS = "Tell me about your plans."
    }
}
