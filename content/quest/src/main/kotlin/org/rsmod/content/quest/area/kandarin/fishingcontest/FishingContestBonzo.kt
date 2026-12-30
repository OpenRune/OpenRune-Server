package org.rsmod.content.quest.area.kandarin.fishingcontest

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.random.GameRandom
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.CARP
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.COINS
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.SARDINE
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.TROPHY
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.ITEM_ZOOM
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.STAGE_PIPES
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.STAGE_WILLOW
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.STAGE_WON
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Bonzo takes the entrance fee, hands out the fishing spots and judges the catch. */
class FishingContestBonzo
@Inject
constructor(
    private val contest: FishingContestQuest,
    private val npcList: NpcList,
    private val routes: RouteFactory,
    private val random: GameRandom,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(BONZO) { startDialogue(it.npc) { talk() } }
        onOpNpc3(BONZO) { startDialogue(it.npc) { payDirectly() } }
    }

    private suspend fun Dialogue.talk() {
        val stage = contest.stage(player)
        when {
            stage >= STAGE_WON -> greetChampion()
            contest.inContest(player) -> askAboutCatch()
            player.contestPaid -> assignSpot()
            else -> offerEntry()
        }
    }

    private suspend fun Dialogue.offerEntry() {
        chatNpc(happy, "Roll up, roll up!")
        chatNpc(happy, "Enter the great Hemenster fishing competition!")
        chatNpc(happy, "Only 5gp entrance fee!")
        val enter =
            menu(
                "I'll enter the competition please." to true,
                "No thanks, I'll just watch the fun." to false,
            )
        if (!enter) {
            chatPlayer(neutral, "No thanks, I'll just watch the fun.")
            return
        }
        chatPlayer(neutral, "I'll enter the competition please.")
        chatNpc(happy, "Marvelous!")
        enter("You pay Bonzo 5 coins.")
    }

    private suspend fun Dialogue.payDirectly() {
        when {
            contest.stage(player) >= STAGE_WON ->
                chatNpc(
                    neutral,
                    "You've already won the Fishing Competition and don't need to enter again.",
                )
            contest.inContest(player) ->
                chatNpc(neutral, "You've already paid, you don't need to pay me again!")
            player.contestPaid -> assignSpot()
            else -> enter("You pay Bonzo 5 coins to enter the competition.")
        }
    }

    private suspend fun Dialogue.enter(receipt: String) {
        if (contest.stage(player) == 0) {
            // UNVERIFIED: a player who never took the dwarves' pass can't enter (guess).
            access.mes("You need a competition pass to enter.")
            return
        }
        if (!FishingContestItems.payEntrance(player)) {
            // UNVERIFIED: the reply to a player without 5 coins (guess).
            access.mes("You don't have enough coins.")
            return
        }
        player.contestPaid = true
        objbox(COINS, ITEM_ZOOM, receipt)
        assignSpot()
    }

    private suspend fun Dialogue.assignSpot() {
        chatNpc(happy, "Ok, we've got all the fishermen! It's time to roll!")
        chatNpc(
            neutral,
            "Ok, nearly everyone is in their place already. You fish in the spot by the willow " +
                "tree, and the Sinister Stranger, you fish by the pipes.",
        )
        access.ifCloseChat()
        access.startAtSpot(checkNotNull(npc))
    }

    private suspend fun ProtectedAccess.startAtSpot(bonzo: Npc) {
        delay(1)
        val stranger = stranger()
        stranger?.walkTo(routes, STRANGER_AT_PIPES)
        var waited = 0
        while (stranger != null && waited < STRANGER_TIMEOUT && !stranger.nearPipes()) {
            delay(1)
            waited++
        }
        if (player.garlicInPipe) {
            driveOffStranger(bonzo)
            return
        }
        player.contestCatches = 0
        contest.setStage(this, STAGE_WILLOW)
        mesbox("Your fishing competition spot is beside the willow tree.")
    }

    /** The stranger can't stand the garlic, so he and the player trade spots. */
    suspend fun ProtectedAccess.driveOffStranger(bonzo: Npc? = bonzo()) {
        val stranger = stranger()
        if (stranger != null) {
            stranger.facePlayer(player)
            startDialogue(stranger, faceFar = true) {
                chatNpc(
                    angry,
                    "Arrgh! WHAT is that GHASTLY smell??? I think I will move over here instead...",
                )
            }
            ifCloseChat()
            stranger.resetFaceEntity()
            delay(1)
            stranger.walkTo(routes, STRANGER_AT_WILLOW) { stranger.faceSquare(WILLOW_SPOT) }
            delay(STRANGER_WALK_TICKS)
        }
        player.contestCatches = 0
        contest.setStage(this, STAGE_PIPES)
        if (bonzo != null) {
            startDialogue(bonzo, faceFar = true) {
                chatNpc(confused, "Hmm. You'd better go and take the area by the pipes then.")
            }
        }
        mesbox("Your fishing competition spot is now beside the pipes.")
    }

    private suspend fun Dialogue.askAboutCatch() {
        if (player.contestCatches >= CATCHES_PER_SPOT) {
            judge()
            return
        }
        chatNpc(happy, "So how are you doing so far?")
        if (CARP !in player.inv) {
            if (SARDINE in player.inv) {
                chatPlayer(happy, "I caught some fish! Here...")
                judge()
            } else {
                // UNVERIFIED: the reply without a catch (guess).
                chatPlayer(neutral, "I haven't caught anything yet.")
            }
            return
        }
        val handIn =
            menu(
                "I have this big fish. Is it enough to win?" to true,
                "I think I might still be able to find a bigger fish." to false,
            )
        if (!handIn) {
            chatPlayer(neutral, "I think I might still be able to find a bigger fish.")
            chatNpc(happy, "Ok, good luck!")
            return
        }
        chatPlayer(happy, "I have this big fish.")
        chatPlayer(confused, "Is it enough to win?")
        chatNpc(neutral, "Well, we'll just wait till time is up.")
        mesboxNp("You wait")
        delay(WAIT_TICKS)
        judge()
    }

    suspend fun ProtectedAccess.callTime() {
        soundSynth("synth.end_whistle")
        delay(1)
        resetAnim()
        val bonzo = bonzo() ?: return
        startDialogue(bonzo, faceFar = true) {
            chatNpc(happy, "Okay folks, time's up! Let's see who caught the biggest fish!")
            access.ifCloseChat()
            access.walkToBonzo()
            delay(HAND_IN_TICKS)
            judge()
        }
    }

    suspend fun ProtectedAccess.callOver() {
        val bonzo = bonzo() ?: return
        startDialogue(bonzo, faceFar = true) {
            if (!player.contestPaid) {
                chatNpc(
                    angry,
                    "Hey, you need to pay to enter the competition first! Only 5 gp entrance fee!",
                )
                access.ifCloseChat()
            }
            access.walkToBonzo()
            talk()
        }
    }

    private suspend fun Dialogue.judge() {
        val won = CARP in player.inv
        if (won || SARDINE in player.inv) {
            access.anim("seq.human_pickuptable")
            objboxNp(if (won) CARP else SARDINE, ITEM_ZOOM, "You hand over your catch.")
            delay(HAND_IN_TICKS)
        }
        if (won) {
            if (contest.inContest(player) && FishingContestItems.swapCarpForTrophy(player)) {
                player.contestPaid = false
                player.contestCatches = 0
                contest.setStage(access, STAGE_WON)
                chatNpc(
                    happy,
                    "We have a new winner! The heroic-looking person who was fishing by the " +
                        "pipes has caught the biggest carp I've seen since Grandpa " +
                        "Jack used to compete!",
                )
                objbox(TROPHY, ITEM_ZOOM, "You are given the Hemenster fishing trophy!")
            }
            return
        }
        FishingContestItems.handInSardines(player)
        contest.leaveContest(access)
        if (random.of(LOSING_WINNERS) == 0) {
            chatNpc(happy, "And the winner is... The stranger in black!")
        } else {
            chatNpc(happy, "And the winner is... local favourite - Big Dave!")
        }
    }

    private suspend fun Dialogue.greetChampion() {
        chatNpc(happy, "Hello champ!")
        if (contest.stage(player) != STAGE_WON || FishingContestItems.ownsTrophy(player)) {
            chatNpc(happy, "So any hints on how to fish?")
            chatPlayer(neutral, "I think I'll keep them to myself.")
            return
        }
        chatPlayer(sad, "I don't feel like a champ...")
        chatNpc(confused, "Why not champ?")
        chatPlayer(sad, "I lost my fishing trophy...")
        chatNpc(happy, "Is that all chump? Don't worry, I have a spare!")
        if (!FishingContestItems.give(player, TROPHY)) {
            // UNVERIFIED: a full inventory refuses the spare trophy (guess).
            access.mes("You don't have enough inventory space.")
        }
    }

    private suspend fun ProtectedAccess.walkToBonzo() {
        if (coords == JUDGING_TILE) return
        val route =
            routes.create(player.avatar, JUDGING_TILE).map { CoordGrid(it.x, it.z, it.level) }
        if (route.lastOrNull() != JUDGING_TILE) return
        val distance = (listOf(coords) + route).zipWithNext { a, b -> a.chebyshevDistance(b) }.sum()
        forcedWalk(route, distance)
    }

    private fun bonzo(): Npc? = npcList.firstOrNull { it.isType(BONZO) }

    private fun stranger(): Npc? = npcList.firstOrNull { it.isType(STRANGER) }

    private fun Npc.nearPipes(): Boolean = coords.chebyshevDistance(STRANGER_AT_PIPES) <= 1

    companion object {
        const val BONZO = "npc.bonzo"
        const val STRANGER = "npc.sinister_stranger"

        val WILLOW_SPOT = CoordGrid(2630, 3435, 0)
        val PIPE_SPOT = CoordGrid(2637, 3444, 0)

        private val STRANGER_AT_PIPES = CoordGrid(2638, 3444, 0)
        private val STRANGER_AT_WILLOW = CoordGrid(2631, 3435, 0)
        private val JUDGING_TILE = CoordGrid(2639, 3437, 0)

        private const val STRANGER_TIMEOUT = 15
        private const val STRANGER_WALK_TICKS = 9
        private const val WAIT_TICKS = 12
        private const val HAND_IN_TICKS = 3
        private const val LOSING_WINNERS = 2
    }
}
