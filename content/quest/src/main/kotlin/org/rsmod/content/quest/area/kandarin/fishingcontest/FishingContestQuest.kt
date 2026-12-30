package org.rsmod.content.quest.area.kandarin.fishingcontest

import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.PASS
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.TROPHY
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.menu
import org.rsmod.content.quest.manager.rewards
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

/** Austri and Vestri, who guard either end of the tunnel, and the quest's overall progress. */
class FishingContestQuest @Inject constructor(private val objRepo: ObjRepository) :
    QuestScript(
        "quest_fishingcontest",
        "varp.fishingcompo",
        rewards {
            xp("stat.fishing", FISHING_XP)
            extra("Access to the tunnel shortcut")
            extra("under White Wolf Mountain")
        },
        ItemRewardDisplay(TROPHY, zoom = ITEM_ZOOM),
        questVarbit = "varbit.fishing_contest_progress",
    ) {
    override fun ScriptContext.init() {
        onOpNpc1(AUSTRI) { startDialogue(it.npc) { dwarf() } }
        onOpNpc1(VESTRI) { startDialogue(it.npc) { dwarf() } }
        onOpNpcU(AUSTRI) { offerTrophy(it.npc, it.objType.gameval) }
        onOpNpcU(VESTRI) { offerTrophy(it.npc, it.objType.gameval) }
    }

    // UNVERIFIED: the journal wording before completion (guess).
    override fun subTitle(): String =
        "I can start this quest by speaking to <red>Austri</red> or <red>Vestri</red> at the " +
            "stairs on either side of <red>White Wolf Mountain</red>. I need level " +
            "<red>10 Fishing</red>."

    override fun questLog(player: ProtectedAccess): String =
        questJournal(player) {
            strike("The dwarves will let me use their tunnel if I win the")
            strike("Hemenster fishing competition for them.")
            line("")
            when (stage(player.player)) {
                STAGE_STARTED -> {
                    line("I should show my <red>fishing pass</red> at the gate in <red>Hemenster</red>,")
                    line("and pay <red>Bonzo</red> the <red>5 coin</red> entrance fee.")
                    line("I will need a <red>fishing rod</red> and some good <red>bait</red>.")
                }
                STAGE_WILLOW -> {
                    line("I've entered. My spot is beside the <red>willow tree</red>, but the")
                    line("<red>stranger</red> by the <red>pipes</red> seems to have the better one.")
                }
                STAGE_PIPES -> {
                    line("I've entered, and my spot is now beside the <red>pipes</red>.")
                    line("I should catch the biggest fish I can and give it to <red>Bonzo</red>.")
                }
                else -> {
                    strike("I won the competition with a giant carp.")
                    line("")
                    line("I should take the <red>trophy</red> to <red>Austri</red> or <red>Vestri</red>.")
                }
            }
        }

    override fun completedLog(player: ProtectedAccess): String =
        completionJournal(player) {
            listOf(
                "The Dwarves wanted me to earn their friendship by winning the",
                "Hemenster Fishing Competition.",
                "I scared away a vampyre with some garlic and easily won the",
                "contest by catching some Giant Carp.",
                "As a reward for getting the Fishing Competition Trophy the",
                "Dwarves will let me use their tunnel to travel quickly and",
                "safely under White Wolf Mountain anytime I wish.",
            )
                .forEach { addRawLine("<blue>$it</blue>") }
        }

    fun stage(player: Player): Int = quest.getQuestStage(player)

    fun setStage(access: ProtectedAccess, stage: Int) {
        quest.setQuestStage(access, stage)
    }

    fun inContest(player: Player): Boolean = stage(player) in STAGE_WILLOW..STAGE_PIPES

    /** Gives up a paid entry, so the player has to pay again to compete. */
    fun leaveContest(access: ProtectedAccess) {
        access.player.contestPaid = false
        access.player.contestCatches = 0
        setStage(access, STAGE_STARTED)
    }

    private suspend fun Dialogue.dwarf() {
        when (stage(player)) {
            0 -> greetStranger()
            STAGE_WON -> collectTrophy()
            STAGE_COMPLETE -> welcomeChampion()
            else -> checkProgress()
        }
    }

    private suspend fun Dialogue.greetStranger() {
        chatNpc(angry, "Hmmph. What do you want?")
        while (true) {
            val ask =
                menu(
                    "I was wondering what was down those stairs?" to Ask.STAIRS,
                    "I was just stopping to say hello!" to Ask.HELLO,
                    "Do you have a brother?" to Ask.BROTHER,
                )
            when (ask) {
                Ask.HELLO -> {
                    chatPlayer(happy, "I was just stopping to say hello!")
                    chatNpc(neutral, "Hello then.")
                }
                Ask.BROTHER -> {
                    chatPlayer(quiz, "Do you have a brother?")
                    chatNpc(angry, "What if I do! It's no business of yours.")
                }
                Ask.STAIRS -> if (askAboutStairs()) return
            }
        }
    }

    /** Returns whether the conversation is over, rather than back at the first options. */
    private suspend fun Dialogue.askAboutStairs(): Boolean {
        chatPlayer(neutral, "I was just wondering what was down those stairs?")
        chatNpc(angry, "You can't go down there!")
        val reply =
            menu(
                "I didn't want to anyway." to 0,
                "Why not?" to 1,
                "I'm bigger than you. Let me by." to 2,
            )
        when (reply) {
            0 -> {
                chatPlayer(neutral, "I didn't want to anyway.")
                chatNpc(neutral, "Good. Because you can't.")
                chatPlayer(neutral, "Because I don't want to.")
                chatNpc(neutral, "Because you can't. So that's fine.")
                chatPlayer(neutral, "Yes, it is.")
                chatNpc(neutral, "Yes. Fine.")
                chatPlayer(neutral, "Absolutely.")
                chatNpc(neutral, "Well then.")
            }
            1 -> {
                askForPassage()
                return true
            }
            else -> {
                chatPlayer(angry, "I'm bigger than you. Let me by!")
                chatPlayer(angry, "...stumpy.")
                chatNpc(angry, "Go away! You're not going to bully your way in HERE!")
            }
        }
        return false
    }

    private suspend fun Dialogue.askForPassage() {
        chatPlayer(neutral, "Why not?")
        chatNpc(
            neutral,
            "This is the home of the Mountain Dwarves. How would you like it if I wanted to take " +
                "a shortcut through your home?",
        )
        val reply =
            menu(
                "Ooh... is this a shortcut to somewhere?" to 0,
                "Oh, sorry, I hadn't realised it was private." to 1,
                "If you were my friend I wouldn't mind it." to 2,
            )
        when (reply) {
            0 -> {
                chatPlayer(quiz, "Ooh... is this a shortcut to somewhere?")
                chatNpc(
                    neutral,
                    "Well, it is a lot easier to go this way to get past White Wolf Mountain " +
                        "than through those wolf filled passes.",
                )
            }
            1 -> {
                chatPlayer(neutral, "Oh, sorry, I hadn't realised it was private.")
                chatNpc(neutral, "Well, it is.")
            }
            else -> {
                chatPlayer(happy, "If you were my friend I wouldn't mind.")
                chatNpc(neutral, "Yes, but I don't even know you.")
                offerFriendship()
            }
        }
    }

    private suspend fun Dialogue.offerFriendship() {
        val friendly =
            menu(
                "Well, let's be friends!" to true,
                "You're a grumpy little man aren't you?" to false,
            )
        if (!friendly) {
            callGrumpy()
            return
        }
        chatPlayer(happy, "Well, let's be friends!")
        if (player.statBase("stat.fishing") < REQUIRED_FISHING) {
            chatNpc(neutral, "I'd rather not, thank you.")
            access.mes(
                "You do not meet all of the requirements to start the Fishing Contest quest."
            )
            return
        }
        chatNpc(neutral, "I don't make friends easily. People need to earn my trust first.")
        if (startQuestPrompt(quest)) beginQuest() else callGrumpy()
    }

    private suspend fun Dialogue.callGrumpy() {
        chatPlayer(angry, "You're a grumpy little man aren't you?")
        chatNpc(angry, "Don't you know it.")
    }

    private suspend fun Dialogue.beginQuest() {
        chatPlayer(confused, "And how am I meant to do that?")
        chatNpc(neutral, "My, we are the persistent one aren't we?")
        chatNpc(
            neutral,
            "Well, there's a certain gold artefact we're after. We dwarves are big fans of gold! " +
                "This artefact is the first prize at the Hemenster fishing competition.",
        )
        chatNpc(happy, "Fortunately we have acquired a pass to enter that competition...")
        chatNpc(sad, "Unfortunately Dwarves don't make good fishermen.")
        chatPlayer(happy, "Fortunately I'm alright at fishing!")
        chatNpc(
            happy,
            "Okay. I entrust you with our competition pass. Don't forget to take some gold with " +
                "you for the entrance fee.",
        )
        objbox(PASS, ITEM_ZOOM, "You got the Fishing Contest Pass!")
        if (stage(player) != 0) return
        setStage(access, STAGE_STARTED)
        // UNVERIFIED: a full inventory drops the pass at the player's feet (guess).
        access.invAddOrDrop(objRepo, PASS)
        chatNpc(happy, "Go to Hemenster and do us proud!")
    }

    private suspend fun Dialogue.checkProgress() {
        chatNpc(confused, "Have you won yet?")
        if (PASS in player.inv) {
            chatPlayer(sad, "No, not yet.")
            chatNpc(neutral, "Well don't give up! Maybe old Jack can give you a few tips.")
            return
        }
        val lostPass =
            menu(
                "I need another competition pass." to true,
                "No, it takes preparation to win fishing competitions." to false,
            )
        if (lostPass) {
            chatPlayer(sad, "I need another competition pass.")
            chatNpc(neutral, "Hmmm. It's a good job they sent us spares.")
            if (FishingContestItems.give(player, PASS)) {
                chatNpc(neutral, "There you go. Try not to lose that one.")
            } else {
                // UNVERIFIED: a full inventory refuses the spare pass (guess).
                access.mes("You don't have enough inventory space.")
            }
            return
        }
        chatPlayer(neutral, "No, it takes preparation to win fishing competitions.")
        chatNpc(confused, "Maybe that's where we are going wrong when we try fishing?")
        chatPlayer(neutral, "Probably.")
        chatNpc(
            neutral,
            "Maybe we should talk to that old Jack fella near the competition, everyone seemed " +
                "to be ranting about him.",
        )
    }

    private suspend fun Dialogue.collectTrophy() {
        chatNpc(confused, "Have you won yet?")
        chatPlayer(happy, "Yes I have!")
        chatNpc(happy, "Well done! That's brilliant! Do you have the trophy with you?")
        if (TROPHY !in player.inv) {
            // UNVERIFIED: the reply without the trophy (guess).
            chatPlayer(sad, "No, I don't have it with me.")
            return
        }
        chatPlayer(happy, "Yep, I have it right here!")
        chatNpc(happy, "Oh! It's even more shiny and gold than I thought possible...")
        if (stage(player) != STAGE_WON || !FishingContestItems.handInTrophy(player)) return
        player.garlicInPipe = false
        quest.completeQuest(access)
        delay(SCROLL_TICKS)
        chatNpc(
            happy,
            "You've done us proud. Thank you. I think we can now trust you enough to let you in...",
        )
        chatPlayer(confused, "In where?")
        chatNpc(
            happy,
            "Why the tunnel of course! You may now come and go freely, avoiding the wolves and " +
                "dangers of the cold, high mountain. You could even stop in for a beer or two!",
        )
        chatPlayer(happy, "Excellent. That will come in most handy.")
    }

    private suspend fun Dialogue.welcomeChampion() {
        chatNpc(
            happy,
            "Welcome, oh great Fishing Champion! Feel free to pop by and use our tunnel any time.",
        )
        chatPlayer(happy, "Thank you, I think I'll stop by for a beer one day.")
    }

    private suspend fun ProtectedAccess.offerTrophy(dwarf: Npc, item: String) {
        if (
            item != TROPHY ||
                stage(player) != STAGE_COMPLETE ||
                !FishingContestItems.handInTrophy(player)
        ) {
            mes(constants.dm_default)
            return
        }
        startDialogue(dwarf) {
            chatNpc(
                happy,
                "Well you already gave me one, but I won't say no to another, thank you kindly!",
            )
        }
    }

    private enum class Ask { STAIRS, HELLO, BROTHER }

    companion object {
        const val AUSTRI = "npc.tunnel_dwarf"
        const val VESTRI = "npc.tunnel_dwarf1"
        const val ITEM_ZOOM = 400

        const val STAGE_STARTED = 1
        const val STAGE_WILLOW = 2
        const val STAGE_PIPES = 3
        const val STAGE_WON = 4
        const val STAGE_COMPLETE = 5

        private const val REQUIRED_FISHING = 10
        private const val FISHING_XP = 2437.0
        private const val SCROLL_TICKS = 2
    }
}
