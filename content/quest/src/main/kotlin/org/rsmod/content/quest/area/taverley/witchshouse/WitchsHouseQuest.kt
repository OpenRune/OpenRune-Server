package org.rsmod.content.quest.area.taverley.witchshouse

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.table.QuestRow
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.menu
import org.rsmod.content.quest.manager.rewards
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class WitchsHouseQuest @Inject constructor() :
    QuestScript(
        "quest_witchshouse",
        "varp.ballquest",
        rewards { xp("stat.hitpoints", HITPOINTS_XP) },
        ItemRewardDisplay(BALL, zoom = 240),
        questVarbit = "varbit.witchs_house_progress",
    ) {

    private var Player.pagePos by intVarp("varp.pagepos")

    override fun ScriptContext.init() {
        check(quest.maxSteps == STAGE_COMPLETE) {
            "Witch's House end state is ${quest.maxSteps} in the cache dbrow, " +
                "but the script completes at $STAGE_COMPLETE."
        }
        onOpNpc1(BOY) { startDialogue(it.npc) { boy() } }
        onOpHeld1(DIARY) { readDiary() }
    }

    override fun subTitle(): String =
        "speaking to the <col=800000>little boy<col=000080> standing by the long garden just " +
            "<col=800000>north of Taverley<col=000080>."

    override fun questLog(player: ProtectedAccess) =
        questJournal(player) {
            strike("A small boy kicked his ball over the fence into the nearby")
            strike("garden, and I have agreed to retrieve it for him.")
            line("")
            if (stage(player.player) < STAGE_EXPERIMENT_KILLED) {
                line("I should find a way into the <red>garden</red> where the <red>ball</red> is.")
            } else {
                line("I should return the <red>ball</red> to the <red>boy</red>.")
            }
        }

    override fun completedLog(player: ProtectedAccess): String =
        completionJournal(player) {
            strike("A small boy kicked his ball over the fence into the nearby")
            strike("garden, and I have agreed to retrieve it for him.")
            strike("After puzzling through the strangely elaborate security")
            strike("system, and defeating a very strange monster, I returned")
            strike("the child's ball to him, and he thanked me for my help.")
        }

    fun stage(player: Player): Int = quest.getQuestStage(player)

    fun setStage(access: ProtectedAccess, stage: Int) {
        quest.setQuestStage(access, stage)
    }

    private suspend fun Dialogue.boy() {
        when (stage(player)) {
            0 -> boyIntro()
            STAGE_COMPLETE -> chatNpc(happy, "Thank you for getting my ball back!")
            else ->
                if (stage(player) == STAGE_EXPERIMENT_KILLED && BALL in player.inv) {
                    returnBall()
                } else {
                    chatNpc(quiz, "Have you got my ball back yet?")
                    chatPlayer(neutral, "Not yet.")
                    chatNpc(neutral, "Well, it's in the shed in that garden.")
                }
        }
    }

    private suspend fun Dialogue.boyIntro() {
        chatPlayer(neutral, "Hello young man.")
        mesbox("The boy sobs.")
        when (
            menu(
                "What's the matter?" to true,
                "Well if you're not going to answer, I'll go." to false,
            )
        ) {
            true -> whatsTheMatter()
            false -> {
                chatPlayer(neutral, "Well if you're not going to answer, I'll go.")
                mesbox("The boy sniffs slightly.")
            }
        }
    }

    private suspend fun Dialogue.whatsTheMatter() {
        chatPlayer(quiz, "What's the matter?")
        chatNpc(
            sad,
            "I've kicked my ball over that hedge, into that garden! The old lady who lives " +
                "there is scary... She's locked the ball in her wooden shed! Can you get my ball " +
                "back for me please?",
        )
        val recommended = QuestRow.getRow(quest.rowID).recommendedCombat ?: 0
        if (player.combatLevel < recommended) {
            mesbox(
                "Before starting this quest, be aware that your combat level is lower than the " +
                    "recommended level of $recommended."
            )
        }
        if (!startQuestPrompt(quest)) {
            chatPlayer(angry, "Get it back yourself.")
            chatNpc(angry, "You're a meany!")
            mesbox("The boy starts crying again.")
            return
        }
        if (stage(player) == 0) {
            setStage(access, STAGE_STARTED)
        }
        chatPlayer(happy, "Ok, I'll see what I can do.")
        chatNpc(happy, "Thanks mister!")
    }

    private suspend fun Dialogue.returnBall() {
        chatPlayer(
            happy,
            "Hi, I have got your ball back. It was MUCH harder than I thought it would be.",
        )
        mesbox("You give the ball back.")
        chatNpc(happy, "Thank you so much!")
        // UNVERIFIED: Live inventory-update timing during the handover (wiki description).
        if (access.invDel(player.inv, BALL).failure) {
            return
        }
        quest.completeQuest(access)
    }

    private suspend fun ProtectedAccess.readDiary() {
        when (stage(player)) {
            STAGE_STARTED -> setStage(this, STAGE_DIARY_READ)
            STAGE_DOOR_UNLOCKED -> setStage(this, STAGE_DIARY_REREAD)
        }
        player.pagePos = 0
        anim("seq.human_readbook")
        showSpread()
        while (true) {
            val input = pauseButton()
            when {
                input.isComponentType("component.book:page_right_button") -> turnPage(SPREAD)
                input.isComponentType("component.book:page_left_button") -> turnPage(-SPREAD)
                else -> return
            }
        }
    }

    private fun ProtectedAccess.turnPage(delta: Int) {
        val next = player.pagePos + delta
        if (next !in DIARY_PAGES.indices step SPREAD) {
            return
        }
        player.pagePos = next
        if (delta > 0) {
            spotanim("spotanim.readbook_spotanim_turnright", height = PAGE_SPOTANIM_HEIGHT)
            anim("seq.human_readbook_turnright")
        } else {
            spotanim("spotanim.readbook_spotanim_turnleft", height = PAGE_SPOTANIM_HEIGHT)
            anim("seq.human_readbook_turnleft")
        }
        showSpread()
    }

    private fun ProtectedAccess.showSpread() {
        val left = player.pagePos
        ifOpenMainModal("interface.book")
        ifSetText("component.book:title", DIARY_TITLE)
        ifSetText("component.book:page_left_number", "${left + 1}")
        ifSetText("component.book:page_right_number", "${left + 2}")
        writePage("left", DIARY_PAGES.getOrElse(left) { emptyList() })
        writePage("right", DIARY_PAGES.getOrElse(left + 1) { emptyList() })
        for (line in 1..LINES_PER_PAGE) {
            ifSetHide("component.book:page_left_model_$line", true)
            ifSetHide("component.book:page_right_model_$line", true)
        }
        ifSetHide("component.book:page_right_button", left + SPREAD >= DIARY_PAGES.size)
        ifSetHide("component.book:page_left_button", left == 0)
    }

    private fun ProtectedAccess.writePage(side: String, lines: List<String>) {
        for (line in 1..LINES_PER_PAGE) {
            ifSetText("component.book:page_${side}_text_$line", lines.getOrElse(line - 1) { "" })
        }
    }

    companion object {
        const val STAGE_STARTED = 1
        const val STAGE_DIARY_READ = 2
        const val STAGE_DOOR_UNLOCKED = 3
        const val STAGE_DIARY_REREAD = 5
        const val STAGE_EXPERIMENT_KILLED = 6
        const val STAGE_COMPLETE = 7

        const val BOY = "npc.ballboy"
        const val BALL = "obj.ball"
        const val DIARY = "obj.witches_diary"
        const val DOOR_KEY = "obj.witches_doorkey"
        const val SHED_KEY = "obj.witches_shedkey"
        const val MAGNET = "obj.magnet"

        private const val HITPOINTS_XP = 6325.0
        private const val DIARY_TITLE = "Witches' Diary"
        private const val LINES_PER_PAGE = 15
        private const val SPREAD = 2
        private const val PAGE_SPOTANIM_HEIGHT = 92

        private const val DATE = "<col=ff0000>"

        private val DIARY_PAGES =
            listOf(
                listOf(
                    "${DATE}2nd of Pentember",
                    "Experiment is growing larger",
                    "daily. Making excellent",
                    "progress now. I am",
                    "currently feeding it on a",
                    "mixture of fungus, tar and",
                    "clay.",
                    "It seems to like this",
                    "combination a lot!",
                ),
                listOf(
                    "${DATE}3rd of Pentember",
                    "Experiment still going",
                    "extremely well. Moved it to",
                    "the wooden garden shed; it",
                    "does too much damage in the",
                    "house! It is getting very",
                    "strong now, but",
                    "unfortunately is not too",
                    "intelligent yet. It has a really",
                    "mean stare too!",
                    "${DATE}4th of Pentember",
                    "Sausages for dinner tonight!",
                    "Lovely!",
                    "",
                    "${DATE}5th of Pentember",
                ),
                listOf(
                    "A guy called Professor",
                    "Oddenstein installed a new",
                    "security system for me in",
                    "the basement. He seems to",
                    "have a lot of good security",
                    "ideas.",
                ),
                listOf(
                    "${DATE}6th of Pentember",
                    "Don't want people getting",
                    "into my back garden to see",
                    "the experiment. Professor",
                    "Oddenstein is fitting me a",
                    "new security system, after",
                    "his successful installation in",
                    "the cellar.",
                ),
                listOf(
                    "${DATE}7th of Pentember",
                    "That pesky kid keeps kicking",
                    "his ball into my garden. I",
                    "swear, if he does it AGAIN,",
                    "I'm going to lock his ball",
                    "away in the shed.",
                    "",
                    "${DATE}8th of Pentember",
                    "The security system is done.",
                    "By Zamorak! Wow, is it",
                    "contrived! Now, to open my",
                    "own back door, I lure a",
                    "mouse out of a hole in the",
                    "back porch, I fit a magic",
                    "curved piece of metal to the",
                ),
                listOf(
                    "harness on its back, the",
                    "mouse goes back in the hole,",
                    "and the door unlocks! The",
                    "prof tells me that this is",
                    "cutting edge technology! As",
                    "an added precaution I have",
                    "hidden the key to the shed in",
                    "a secret compartment of the",
                    "fountain in the garden. No",
                    "one will ever look there!",
                    "",
                    "${DATE}9th of Pentember",
                    "Still can't think of a good",
                    "name for 'The Experiment'.",
                    "Leaning towards 'Fritz'...",
                ),
                listOf("Although am considering", "Lucy as it reminds me of", "my mother!"),
            )
    }
}
