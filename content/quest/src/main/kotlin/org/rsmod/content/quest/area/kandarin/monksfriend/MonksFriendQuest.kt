package org.rsmod.content.quest.area.kandarin.monksfriend

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.monksfriend.MonksFriendItems.BLANKET
import org.rsmod.content.quest.area.kandarin.monksfriend.MonksFriendItems.LAW_RUNE
import org.rsmod.content.quest.area.kandarin.monksfriend.MonksFriendItems.LAW_RUNE_COUNT
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class MonksFriendQuest
@Inject
constructor(private val party: MonksFriendParty) :
    QuestScript(
        "quest_monksfriend",
        "varp.drunkmonkquest",
        rewards {
            xp("stat.woodcutting", WOODCUTTING_XP)
            item(LAW_RUNE, LAW_RUNE_COUNT, label = "$LAW_RUNE_COUNT Law runes")
        },
        ItemRewardDisplay(LAW_RUNE, zoom = 400),
    ) {

    override fun ScriptContext.init() {
        check(quest.maxSteps == STAGE_COMPLETE) {
            "Monk's Friend end state is ${quest.maxSteps} in the cache dbrow, " +
                "but the script completes at $STAGE_COMPLETE."
        }
        onOpNpc1("npc.brother_omad") { startDialogue(it.npc) { omad() } }
    }

    override fun subTitle(): String =
        "talking to <col=800000>Brother Omad<col=000080> at the <col=800000>monastery" +
            "<col=000080> south of <col=800000>East Ardougne<col=000080>."

    // UNVERIFIED: journal wording follows the wiki walkthrough (wiki-only).
    override fun questLog(player: ProtectedAccess) =
        questJournal(player) {
            val stage = stage(player.player)
            description(
                "<red>Brother Omad</red> at the <red>Ardougne Monastery</red> asked me to help " +
                    "the monks after thieves stole a child's blanket."
            )
            objective(
                "I should recover the <red>child's blanket</red> from the thieves' cave under " +
                    "the ring of stones west of the monastery."
            ) {
                visibleWhen { stage == STAGE_BLANKET }
                hasItem("childs_blanket", "I have recovered the <red>child's blanket</red>.")
            }
            objective("I should return the <red>child's blanket</red> to <red>Brother Omad</red>.") {
                visibleWhen { stage == STAGE_BLANKET && MonksFriendItems.hasBlanket(access.player) }
            }
            objective("I should speak to <red>Brother Omad</red> now that he can sleep again.") {
                visibleWhen { stage == STAGE_BLANKET_RETURNED }
            }
            objective(
                "I should find <red>Brother Cedric</red> in the forest north of the monastery."
            ) {
                visibleWhen { stage == STAGE_FIND_CEDRIC }
            }
            objective("Brother Cedric needs a <red>jug of water</red> to sober up.") {
                visibleWhen { stage == STAGE_NEED_WATER }
            }
            objective("Brother Cedric needs help repairing his cart.") {
                visibleWhen { stage == STAGE_NEED_CART_HELP }
            }
            objective(
                "Brother Cedric needs <red>logs</red> or a <red>plank</red> to fix his cart."
            ) {
                visibleWhen { stage == STAGE_NEED_WOOD }
            }
            objective(
                "I should tell <red>Brother Omad</red> that Brother Cedric is on his way."
            ) {
                visibleWhen { stage == STAGE_RETURN_OMAD }
            }
        }

    override fun completedLog(player: ProtectedAccess): String =
        completionJournal(player) {
            line("Brother Omad could not sleep because thieves had stolen a child's blanket.")
            line("I recovered the blanket from their cave under a ring of stones.")
            line("I found Brother Cedric drunk in the forest, sobered him up with water,")
            line("and helped him repair his cart so he could bring the wine back.")
            line("Brother Omad rewarded me with law runes and woodcutting experience.")
        }

    fun stage(player: Player): Int = quest.getQuestStage(player)

    fun setStage(access: ProtectedAccess, stage: Int) {
        quest.setQuestStage(access, stage)
    }

    private suspend fun Dialogue.omad() {
        when (stage(player)) {
            0 -> beforeQuest()
            STAGE_BLANKET -> duringBlanket()
            STAGE_BLANKET_RETURNED -> organiseParty()
            STAGE_FIND_CEDRIC -> lookingForCedric()
            STAGE_NEED_WATER -> cedricIsDrunk()
            STAGE_NEED_CART_HELP,
            STAGE_NEED_WOOD -> cedricCartTrouble()
            STAGE_RETURN_OMAD -> finishQuest()
            else -> afterQuest()
        }
    }

    private suspend fun Dialogue.beforeQuest() {
        chatPlayer(quiz, "Hello there, What's wrong?")
        chatNpc(
            sad,
            "*yawn*...oh, hello...*yawn* I'm sorry! I'm just so tired! I haven't slept in a week!",
        )
        when (
            choice2(
                "Why can't you sleep, what's wrong?",
                1,
                "Sorry! I'm too busy to hear your problems!",
                2,
            )
        ) {
            2 -> chatPlayer(bored, "Sorry! I'm too busy to hear your problems!")
            else -> explainBlanket()
        }
    }

    private suspend fun Dialogue.explainBlanket() {
        chatPlayer(quiz, "Why can't you sleep, what's wrong?")
        chatNpc(
            sad,
            "It's brother Androe's son! With his constant: Waaaaaah! Waaaaaaaaah! Androe said " +
                "it's natural, but it's so annoying!",
        )
        chatPlayer(neutral, "I suppose that's what kids do.")
        chatNpc(
            sad,
            "He was fine, up until last week! Thieves broke in! They stole his favourite " +
                "sleeping blanket!",
        )
        chatNpc(sad, "Now he won't rest until it's returned... ...and that means neither can I!")
        if (!startQuestPrompt(quest)) {
            chatPlayer(sad, "I'm sorry to hear that! I hope you find his blanket.")
            return
        }
        chatPlayer(happy, "Can I help at all?")
        chatNpc(
            happy,
            "Please do. We won't be able to help you as we are peaceful men but we would be " +
                "grateful for your help!",
        )
        chatPlayer(quiz, "Where are they?")
        setStage(access, STAGE_BLANKET)
        chatNpc(
            neutral,
            "They hide in a secret cave in the forest. It's hidden under a ring of stones. " +
                "Please, bring back the blanket!",
        )
    }

    private suspend fun Dialogue.duringBlanket() {
        chatPlayer(neutral, "Hello.")
        chatNpc(sad, "*yawn*...oh, hello again...*yawn*")
        chatNpc(quiz, "Please tell me you have the blanket.")
        if (!MonksFriendItems.hasBlanket(player)) {
            chatPlayer(sad, "I'm afraid not.")
            chatNpc(sad, "I need some sleep!")
            return
        }
        chatPlayer(happy, "Yes! I've recovered it from the clutches of the evil thieves!")
        objbox(BLANKET, "You hand the monk the childs blanket.")
        if (!MonksFriendItems.takeBlanket(player)) {
            return
        }
        setStage(access, STAGE_BLANKET_RETURNED)
        chatNpc(
            happy,
            "Really, that's excellent, well done! Maybe now I will be able to get some rest.",
        )
        chatNpc(sad, "*yawn*..I'm off to bed! Farewell brave traveller!")
    }

    private suspend fun Dialogue.organiseParty() {
        chatPlayer(happy, "Hello, how are you?")
        chatNpc(happy, "Much better now I'm sleeping well! Now I can organise the party.")
        chatPlayer(quiz, "Ooh! What party?")
        chatNpc(happy, "The son of Brother Androe's birthday party. He's going to be one year old!")
        chatPlayer(happy, "That's sweet!")
        chatNpc(happy, "It's also a great excuse for a drink!")
        chatNpc(neutral, "We just need Brother Cedric to return with the wine.")
        when (choice2("Who's Brother Cedric?", 1, "Enjoy it! I'll see you soon!", 2)) {
            2 -> {
                chatPlayer(happy, "Enjoy it! I'll see you soon!")
                chatNpc(happy, "Take care traveller.")
            }
            else -> askAboutCedric()
        }
    }

    private suspend fun Dialogue.askAboutCedric() {
        chatPlayer(quiz, "Who's Brother Cedric?")
        chatNpc(
            neutral,
            "Cedric is a member of the order too. We sent him out three days ago to collect " +
                "wine. But he didn't return!",
        )
        chatNpc(neutral, "He most probably got drunk and lost in the forest!")
        chatNpc(quiz, "I don't suppose you could look for him?")
        when (
            choice3(
                "I've no time for that, sorry.",
                1,
                "Where should I look?",
                2,
                "Can I come to the party?",
                3,
            )
        ) {
            1 -> {
                chatPlayer(bored, "I've no time for that, sorry.")
                chatNpc(neutral, "Okay traveller, take care.")
            }
            3 -> {
                chatPlayer(quiz, "Can I come to the party?")
                chatNpc(happy, "Of course, but we need the wine first.")
            }
            else -> {
                chatPlayer(quiz, "Where should I look?")
                chatNpc(neutral, "Oh, he won't be far. Probably out in the forest.")
                chatPlayer(happy, "Ok, I'll go and find him.")
                setStage(access, STAGE_FIND_CEDRIC)
            }
        }
    }

    private suspend fun Dialogue.lookingForCedric() {
        chatPlayer(neutral, "Hello brother Omad.")
        chatNpc(quiz, "Hello adventurer, have you found Brother Cedric?")
        chatPlayer(sad, "Not yet.")
        chatNpc(neutral, "Well, keep looking, we need that wine!")
    }

    private suspend fun Dialogue.cedricIsDrunk() {
        chatNpc(quiz, "Hello adventurer, have you found Brother Cedric?")
        chatPlayer(neutral, "Yes I've seen him, he's a bit drunk!")
        chatNpc(neutral, "Well, try your best to get him back here!")
    }

    private suspend fun Dialogue.cedricCartTrouble() {
        chatPlayer(neutral, "Hello again brother Omad.")
        chatNpc(quiz, "Hello adventurer, where's Brother Cedric?")
        chatPlayer(neutral, "He's having a bit of trouble with his cart.")
        chatNpc(quiz, "Hmmm! Maybe you could help?")
    }

    private suspend fun Dialogue.finishQuest() {
        chatPlayer(happy, "Hi Omad, Brother Cedric is on his way!")
        chatNpc(happy, "Good! Good! Now we can party!")
        chatNpc(happy, "I have little to repay you with but please, take these runes.")
        if (!quest.canReceiveItemRewards(access)) {
            mesbox("You don't have enough inventory space.")
            return
        }
        objbox(LAW_RUNE, "Brother Omad gives you $LAW_RUNE_COUNT Law Runes.")
        chatPlayer(happy, "Thanks Brother Omad!")
        chatNpc(happy, "OK, let's party!")
        with(party) { access.play(npc) }
        quest.completeQuest(access)
    }

    private suspend fun Dialogue.afterQuest() {
        chatNpc(happy, "Dum dee do la la! *hiccup* That was some party!")
    }

    companion object {
        const val STAGE_BLANKET = 10
        const val STAGE_BLANKET_RETURNED = 20
        const val STAGE_FIND_CEDRIC = 30
        const val STAGE_NEED_WATER = 40
        const val STAGE_NEED_CART_HELP = 50
        const val STAGE_NEED_WOOD = 60
        const val STAGE_RETURN_OMAD = 70
        const val STAGE_COMPLETE = 80

        private const val WOODCUTTING_XP = 2000.0
    }
}
