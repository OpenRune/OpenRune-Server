package org.rsmod.content.minigames.stealingartefacts

import jakarta.inject.Inject
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.table.StealingArtefactsHousesRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CaptainKhaledScript @Inject constructor(private val objRepo: ObjRepository) :
    PluginScript() {
    private val houses = StealingArtefactsHousesRow.all()

    override fun ScriptContext.startup() {
        onOpNpc1(KHALED) { startDialogue(it.npc) { talk() } }
        onOpNpc3(KHALED) { startDialogue(it.npc) { discussTask() } }
    }

    private suspend fun Dialogue.talk() {
        if (player.artefactTask != ArtefactTask.NONE) return discussTask()
        chatNpc(quiz, "Eh, what do you want?")
        while (true) {
            val topic =
                choice3(
                    "What's your story?", Topic.Story,
                    "Looking for any help?", Topic.Help,
                    "I'll be on my way.", Topic.Leave,
                )
            when (topic) {
                Topic.Story -> tellStory()
                Topic.Help -> return offerTask()
                Topic.Leave -> return chatPlayer(neutral, "I'll be on my way.")
            }
        }
    }

    // UNVERIFIED: chatheads, and that Task goes straight to business. The wiki only names it.
    private suspend fun Dialogue.discussTask() {
        when (player.artefactTask) {
            ArtefactTask.NONE -> offerTask()
            ArtefactTask.FAILED -> admitLoss()
            ArtefactTask.DELIVER -> deliver()
            else -> remind()
        }
    }

    private suspend fun Dialogue.tellStory() {
        chatPlayer(quiz, "What's your story?")
        chatNpc(
            neutral,
            "Sea piracy just ain't what it used to be, so my crew and I have had to make do on " +
                "land. We specialise in 'acquiring' valuable antiquities from around the city " +
                "and shipping them to our friends overseas.",
        )
        chatPlayer(quiz, "And people just let you get away with this?")
        chatNpc(
            neutral,
            "Of course they do, for the right price. That's just how things work around here, kid.",
        )
    }

    private suspend fun Dialogue.offerTask() {
        chatPlayer(quiz, "Looking for any help?")
        if (player.statBase(THIEVING) < LEVEL) {
            chatNpc(
                neutral,
                "Sorry, you'll need to improve your Thieving skills before you can get involved " +
                    "with me or my crew.",
            )
            mesbox("You need a Thieving level of $LEVEL to assist Captain Khaled.")
            return
        }
        chatNpc(
            neutral,
            "Yeah, you look like you might be able to help me out. If you think you've got what " +
                "it takes, I might have a job for you.",
        )
        val accepts =
            choice2(
                "I have what it takes.", true,
                "I'm not sure I have the time right now.", false,
            )
        if (!accepts) {
            chatPlayer(neutral, "I'm not sure I have the time right now.")
            chatNpc(neutral, "Perhaps some other time.")
            return
        }
        chatPlayer(happy, "I have what it takes.")
        chatNpc(neutral, "We'll see about that.")
        val house = houses[access.random.of(houses.size)]
        player.removeArtefacts()
        player.artefactTask = house.task
        explain(house)
    }

    // UNVERIFIED: the wiki misses what he says on handing out a task, so he uses his reminder.
    private suspend fun Dialogue.explain(house: StealingArtefactsHousesRow) {
        chatNpc(
            neutral,
            "You need to recover an artefact for me. It can be found in the ${house.location} " +
                "house in the residential district over on the west side of the city.",
        )
        chatNpc(
            neutral,
            "Watch yourself, if the guards catch you carrying hot goods they'll throw you in " +
                "the brig.",
        )
    }

    private suspend fun Dialogue.remind() {
        chatNpc(angry, "What are you playing at? I've given you a job, get it done.")
        val asks =
            choice2(
                "What am I supposed to be doing?", true,
                "I'll get to it right away, boss.", false,
            )
        if (!asks) return chatPlayer(neutral, "I'll get to it right away, boss.")
        chatPlayer(quiz, "What am I supposed to be doing?")
        explain(houses.first { it.task == player.artefactTask })
    }

    private suspend fun Dialogue.admitLoss() {
        chatPlayer(sad, "I've lost the artefact...")
        chatNpc(
            angry,
            "Congratulations, you're a failure. Come back to me when you think you've got what " +
                "it takes to get the job done.",
        )
        player.artefactTask = ArtefactTask.NONE
    }

    private suspend fun Dialogue.deliver() {
        chatNpc(
            happy,
            "This is exactly what our friends overseas were looking for. Here's your cut. Let " +
                "me know when you're ready for more work.",
        )
        if (!player.hasArtefact) return
        player.removeArtefacts()
        player.artefactTask = ArtefactTask.NONE
        player.hasDelivered = true
        // TODO(content): [diary:kourend] Deliver an artefact to Captain Khaled.
        player.invAddOrDrop(objRepo, "obj.coins", access.random.of(COINS))
        // UNVERIFIED: the wiki does not say whether a boosted level counts.
        TrainingXpSource.note(access.player, "thieving:artefact_delivery")
        access.statAdvance(THIEVING, DELIVERY_XP * player.statBase(THIEVING))
    }

    private enum class Topic {
        Story,
        Help,
        Leave,
    }

    private companion object {
        const val KHALED = "npc.piscarilius_captain_khaled_multi"
        const val LEVEL = 49
        const val DELIVERY_XP = 40.0
        val COINS = 500..1000
    }
}
