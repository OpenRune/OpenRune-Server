package org.rsmod.content.areas.misc.tutorialisland

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.ui.ifCloseSub
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player

internal object TutorialPoll {
    const val QUEUE = "queue.tutorial_poll"

    private val BUILD_PHASE = AttributeKey<Int>(temp = true)

    fun open(player: Player, eventBus: EventBus) {
        player.ifOpenOverlay("interface.ballot", eventBus)
        player.ifSetEvents("component.ballot:frame", -1..-1, IfEvent.ScriptTrigger)
        player.ifSetEvents("component.ballot:list", -1..-1, IfEvent.ScriptTrigger)
        player.ifSetEvents("component.ballot:list_years_content", -1..-1, IfEvent.ScriptTrigger)
        player.ifSetEvents("component.ballot:list_filters", -1..-1, IfEvent.ScriptTrigger)
        player.ifSetEvents("component.ballot:exit_overview", -1..-1, IfEvent.ScriptTrigger)
        player.ifSetEvents("component.ballot:exit_voting", -1..-1, IfEvent.Op1)
        player.ifSetEvents("component.ballot:single_choice", -1..-1, IfEvent.ScriptTrigger)
        player.ifSetEvents("component.ballot:multiple_choice", -1..-1, IfEvent.ScriptTrigger)
        player.ifSetEvents("component.ballot:text", -1..-1, IfEvent.ScriptTrigger)
        player.ifSetEvents("component.ballot:matrix", -1..-1, IfEvent.ScriptTrigger)
        player.ifSetEvents("component.ballot:ranked", -1..-1, IfEvent.ScriptTrigger)
        player.runBallotScript("clientscript.ballot_list_begin_loading")
        player.attr[BUILD_PHASE] = 1
        player.weakQueue(QUEUE, 1, 1)
    }

    fun build(player: Player, phase: Int) {
        if (player.tutorialStage != TutorialStage.POLL_BOOTH ||
            player.attr[BUILD_PHASE] != phase ||
            !player.ui.containsOverlay("interface.ballot")
        ) {
            return
        }
        when (phase) {
            1 -> {
                player.attr[BUILD_PHASE] = 2
                player.pollVoteStatus = 1
                player.buildBallotOverviewFirstHalf()
                player.weakQueue(QUEUE, 1, 2)
            }
            2 -> {
                player.attr[BUILD_PHASE] = 0
                player.pollPollRunning = 1
                player.runBallotScript("clientscript.poll_booth_highlight_setup")
                player.buildBallotOverviewSecondHalf()
            }
        }
    }

    fun close(player: Player, eventBus: EventBus) {
        player.attr[BUILD_PHASE] = 0
        player.clearWeakQueue(QUEUE)
        if (player.ui.containsOverlay("interface.ballot")) {
            player.ifCloseSub("interface.ballot", eventBus)
        }
    }

    private fun Player.buildBallotOverviewFirstHalf() {
        runBallotScript(
            "clientscript.ballot_overview_build_start",
            "A Ruff Situation, Crab Quest & Bronzeman Mode",
        )
        runBallotScript(
            "clientscript.ballot_overview_poll_running",
            0,
            135,
            "Only members are eligible to vote.",
        )
        runBallotScript(
            "clientscript.ballot_add_text",
            0,
            "<col=ffffff>Have your say on a new game mode and two new quests!</col><br><br>",
            "",
            0,
            0,
            "",
            0,
            0,
        )
        runBallotScript(
            "clientscript.ballot_add_infolink",
            1,
            "Read the full blog here for more information!",
            "https://secure.runescape.com/m=news/bronzeman-mode--a-ruff-situation?oldschool=1&_gl=1",
            0,
            0,
        )
        runBallotScript("clientscript.ballot_add_header", 2, "Bronzeman Mode")
        runBallotScript(
            "clientscript.ballot_add_text",
            3,
            "In case you missed it in our Blog Update, note that we are " +
                "<col=ffffff>not moving ahead with Unbound Bronzeman mode</col>, this question " +
                "only encompasses the official Bronzeman mode outlined in the blog.",
            "",
            0,
            0,
            "",
            0,
            0,
        )
        runBallotScript(
            "clientscript.ballot_add_question",
            4,
            0,
            "Should we add the Bronzeman Mode to Old School RuneScape as described in the " +
                "newspost? This is a new game mode that will give you Ironman restrictions with " +
                "the caveat of being able to buy and sell items through the Grand Exchange once " +
                "an item has been obtained for the first time.",
            0,
        )
        runBallotSingleChoice(0, 0)
        runBallotScript("clientscript.ballot_add_header", 5, "A Ruff Situation")
        runBallotScript(
            "clientscript.ballot_add_question",
            6,
            1,
            "Would you like a new quest, A Ruff Situation, added to the game as described in " +
                "the blog? Rewards from this quest are polled separately.",
            0,
        )
        runBallotSingleChoice(1, 0)
        runBallotScript("clientscript.ballot_add_divider", 2)
        runBallotScript(
            "clientscript.ballot_add_question",
            7,
            2,
            "Should puppies and dogs be added as followers upon completion of A Ruff Situation, " +
                "similar to kittens and cats in Gertrude's Cat?",
            0,
        )
        runBallotSingleChoice(2, 0)
    }

    private fun Player.buildBallotOverviewSecondHalf() {
        runBallotScript(
            "clientscript.ballot_add_question",
            8,
            3,
            "Should fully grown dogs, and the Bloodhound, have extra utility to allow you to " +
                "dig for treasure trails?",
            0,
        )
        runBallotSingleChoice(3, 0)
        runBallotScript("clientscript.ballot_add_divider", 4)
        runBallotScript(
            "clientscript.ballot_add_question",
            9,
            4,
            "Should we add the ability to trade grown dogs to an NPC in exchange for Blood Runes " +
                "as described in the blog? (100, going up to 200 with completion of the Morytania " +
                "Medium Diary)",
            0,
        )
        runBallotSingleChoice(4, 0)
        runBallotScript("clientscript.ballot_add_header", 10, "Crab Quest")
        runBallotScript(
            "clientscript.ballot_add_question",
            11,
            5,
            "Should Crab Quest be added to the game as described in the blog?",
            0,
        )
        runBallotSingleChoice(5, 0)
        runBallotScript("clientscript.ballot_overview_build_end")
    }

    private fun Player.runBallotSingleChoice(question: Int, answer: Int) {
        runBallotScript(
            "clientscript.ballot_overview_build_single_choice",
            question,
            answer,
            arrayOf("Yes", "No"),
            intArrayOf(0, 0),
            intArrayOf(0, 0),
            0,
            -1,
            0,
            70,
        )
    }

    private fun Player.runBallotScript(script: String, vararg args: Any) {
        runClientScript(script.asRSCM(RSCMType.CLIENTSCRIPT), *args)
    }
}
