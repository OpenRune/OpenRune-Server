package org.rsmod.content.quest.area.kandarin.fishingcontest

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestBonzo.Companion.PIPE_SPOT
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestBonzo.Companion.STRANGER
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestBonzo.Companion.WILLOW_SPOT
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.CARP
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.SARDINE
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.WORM
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.STAGE_PIPES
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.STAGE_WILLOW
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.STAGE_WON
import org.rsmod.game.entity.NpcList
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FishingContestFishing
@Inject
constructor(
    private val contest: FishingContestQuest,
    private val bonzo: FishingContestBonzo,
    private val npcList: NpcList,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.0_41_53_compofishspot") {
            useSpot(STAGE_WILLOW, STRANGER) { strangerAtWillow() }
        }
        onOpNpc1("npc.0_41_53_sinisterfishspot") {
            useSpot(STAGE_PIPES, STRANGER) { strangerAtPipes() }
        }
        onOpNpc1("npc.0_41_53_bigdavefishspot") { useSpot(null, "npc.bigdave") { bigDave() } }
        onOpNpc1("npc.0_41_53_joshuafishspot") { useSpot(null, "npc.joshua") { joshua() } }
        onPlayerQueue(CATCH_QUEUE) { continueFishing() }
    }

    private suspend fun ProtectedAccess.useSpot(
        ownStage: Int?,
        owner: String,
        refusal: suspend Dialogue.() -> Unit,
    ) {
        val stage = contest.stage(player)
        when {
            stage >= STAGE_WON ->
                mes(
                    "You have already won the fishing competition! You don't need to catch any " +
                        "more fish here."
                )
            !contest.inContest(player) -> with(bonzo) { callOver() }
            stage != ownStage -> refuseSpot(owner, refusal)
            else -> startFishing()
        }
    }

    private suspend fun ProtectedAccess.refuseSpot(
        owner: String,
        refusal: suspend Dialogue.() -> Unit,
    ) {
        val npc = npcList.firstOrNull { it.isType(owner) } ?: return
        startDialogue(npc, faceFar = true) { refusal() }
    }

    private suspend fun Dialogue.strangerAtWillow() {
        chatNpc(neutral, "I think you will find that is my spot.")
    }

    private suspend fun Dialogue.strangerAtPipes() {
        chatNpc(neutral, "I think you will find that is my spot.")
        chatPlayer(quiz, "Can't you go to another spot?")
        chatNpc(
            neutral,
            "I like this place. I like to savour the aroma coming from these pipes.",
        )
    }

    private suspend fun Dialogue.bigDave() {
        chatNpc(neutral, "Sorry mate, this is my spot.")
        chatPlayer(quiz, "I don't like my spot. Please can I have yours?")
        chatNpc(neutral, "Sorry mate. Big Dave don't like to lose!")
    }

    private suspend fun Dialogue.joshua() {
        chatNpc(angry, "Hey dude! This is my spot!")
        chatPlayer(quiz, "Um... can I fish here then please?")
        chatNpc(neutral, "No way man. I got a good feeling about this spot!")
    }

    private suspend fun ProtectedAccess.startFishing() {
        if (player.contestCatches >= CATCHES_PER_SPOT) {
            with(bonzo) { callTime() }
            return
        }
        if (!canFish()) return
        anim(CAST_ANIM)
        clearWeakQueue(CATCH_QUEUE)
        weakQueue(CATCH_QUEUE, FIRST_CATCH_TICKS)
    }

    private fun ProtectedAccess.canFish(): Boolean {
        if (!FishingContestItems.hasRod(player)) {
            // UNVERIFIED: the message without a rod, taken from the Fishing skill (guess).
            mes("You need a fishing rod to fish here.")
            return false
        }
        if (WORM !in player.inv) {
            // UNVERIFIED: the message for a player without red vine worms (guess).
            mes("You don't have any bait left.")
            return false
        }
        return true
    }

    private suspend fun ProtectedAccess.continueFishing() {
        val pipes = contest.stage(player) == STAGE_PIPES
        val spot = if (pipes) PIPE_SPOT else WILLOW_SPOT
        if (!contest.inContest(player) || coords.chebyshevDistance(spot) > 1) return
        if (player.contestCatches >= CATCHES_PER_SPOT) {
            with(bonzo) { callTime() }
            return
        }
        if (!canFish()) {
            resetAnim()
            return
        }
        if (!FishingContestItems.landFish(player, if (pipes) CARP else SARDINE)) {
            resetAnim()
            // UNVERIFIED: the full inventory sound and message, from the Fishing skill (guess).
            soundSynth("synth.pillory_wrong")
            mes("Your inventory is too full to hold any more fish.")
            return
        }
        player.contestCatches++
        // UNVERIFIED: the sardine message, as only carp were recorded (guess).
        spam(if (pipes) "You catch a giant carp." else "You catch a sardine.")
        weakQueue(CATCH_QUEUE, CATCH_TICKS)
    }

    private companion object {
        const val CATCH_QUEUE = "queue.fishing_contest_catch"
        const val CAST_ANIM = "seq.human_fishing_casting"
        const val FIRST_CATCH_TICKS = 2

        /** Catches land 6 ticks apart: a queue re-added by its own handler loses a tick. */
        const val CATCH_TICKS = 7
    }
}
