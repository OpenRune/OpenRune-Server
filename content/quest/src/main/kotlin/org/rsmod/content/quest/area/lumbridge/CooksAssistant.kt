package org.rsmod.content.quest.area.lumbridge

import org.rsmod.api.bottomless.milk.MilkSources
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestProgressState
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class CooksAssistant : QuestScript(
    "quest_cooksassistant",
    "varp.cookquest",
    rewards { xp("stat.cooking", 300.0) },
    ItemRewardDisplay("obj.cake"),
    questVarbit = "varbit.cooks_assistant_progress",
    completeJingle = "jingle.quest_complete_1",
) {

    private var Player.givenMilk by boolVarBit("varbit.cooks_assistant_milk")
    private var Player.givenEgg by boolVarBit("varbit.cooks_assistant_egg")
    private var Player.givenFlour by boolVarBit("varbit.cooks_assistant_flour")

    private val legacyGivenMilk = quest.attribute(name = "GIVEN_MILK", default = false)
    private val legacyGivenEgg = quest.attribute(name = "GIVEN_EGG", default = false)
    private val legacyGivenFlour = quest.attribute(name = "GIVEN_FLOUR", default = false)

    private val potFlour = "obj.pot_flour"

    override fun ScriptContext.init() {
        check(quest.maxSteps == COMPLETE_STAGE) {
            "Cook's Assistant end state is ${quest.maxSteps} in the cache dbrow, " +
                "but the hand-in completes at $COMPLETE_STAGE."
        }

        onPlayerLogin { migrateLegacyIngredients(player) }
        onOpNpc1("npc.cook") { startCookDialogue(it.npc) }
    }

    internal fun migrateLegacyIngredients(player: Player) {
        if (legacyGivenMilk.getOrNull(player) == true) player.givenMilk = true
        if (legacyGivenEgg.getOrNull(player) == true) player.givenEgg = true
        if (legacyGivenFlour.getOrNull(player) == true) player.givenFlour = true
        legacyGivenMilk.clear(player)
        legacyGivenEgg.clear(player)
        legacyGivenFlour.clear(player)
    }

    private suspend fun ProtectedAccess.startCookDialogue(npc: Npc) {
        startDialogue(npc) { cookDialogue(npc) }
    }

    private suspend fun Dialogue.cookDialogue(npc: Npc) {
        when {
            quest.isQuestCompleted(player) -> dialogAfterCook(npc)
            quest.questState(player) == QuestProgressState.IN_PROGRESS -> dialogDuringCook(npc)
            else -> dialogQuestNotStarted(npc)
        }
    }

    override fun subTitle(): String {
        return "talking to the <col=800000>Cook</col> in <col=800000>Lumbridge Castle</col>."
    }

    override fun questLog(player: ProtectedAccess) = questJournal(player) {
        description("It's the <red>Duke of Lumbridge's</red> birthday and I have to help his <red>Cook</red> make him a <red>birthday cake</red>. To do this I need to bring him the following ingredients:")

        objective("I need to find a <red>bucket of milk</red>. There's a cattle field east of Lumbridge, I should make sure I take an empty bucket with me.") {
            custom(player.player.givenMilk, "I have given the cook a <red>bucket of milk</red>.", finalise = true).strike()
            hasItem("bucket_milk", "I have found a <red>bucket of milk</red> to give to the cook.")
        }

        objective("I need to find a <red>pot of flour</red>. There's a mill found north-west of Lumbridge, I should take an empty pot with me.") {
            custom(player.player.givenFlour, "I have given the cook a <red>pot of flour</red>.", finalise = true).strike()
            hasItem("pot_flour", "I have found a <red>pot of flour</red> to give to the cook.")
        }

        objective("I need to find an <red>egg</red>. The cook normally gets his eggs from the Groats' farm, found just to the west of the cattle field.") {
            custom(player.player.givenEgg, "I have given the cook an <red>egg</red>.", finalise = true).strike()
            hasItem("egg", "I have found an <red>egg</red> to give to the cook.")
        }
    }

    override fun completedLog(player: ProtectedAccess): String =
        finishedJournal(
            """
            It was the Duke of Lumbridge's birthday, but his cook had
            forgotten to buy the ingredients he needed to make him a
            cake. I brought the cook an egg, some flour and some milk and
            the cook made a delicious looking cake with them.

            As a reward he now lets me use his high quality range which
            lets me burn things less whenever I wish to cook there.
            """,
        )

    private fun holdsMilk(player: Player): Boolean = MilkSources.has(player.inv)

    private fun holdsEgg(player: Player): Boolean = player.inv.count("obj.egg") > 0

    private fun holdsFlour(player: Player): Boolean = player.inv.count(potFlour) > 0

    private fun holdsAll(player: Player): Boolean =
        holdsMilk(player) && holdsEgg(player) && holdsFlour(player)

    private fun holdsAnyNeeded(player: Player): Boolean =
        (!player.givenMilk && holdsMilk(player)) ||
            (!player.givenFlour && holdsFlour(player)) ||
            (!player.givenEgg && holdsEgg(player))

    private fun allItemsDelivered(player: Player): Boolean =
        player.givenMilk && player.givenEgg && player.givenFlour

    private suspend fun Dialogue.dialogDuringCook(npc: Npc) {
        chatNpc(worried, "How are you getting on with finding the ingredients?")

        if (!allItemsDelivered(player) && !holdsAnyNeeded(player)) {
            chatPlayer(sad, "I haven't got any of them yet, I'm still looking.")
            chatNpc(verymad, "Please get the ingredients quickly - I'm running out of time! The Duke will throw me into the streets!")
            val needed = buildList {
                if (!player.givenMilk) add("A bucket of milk")
                if (!player.givenFlour) add("A pot of flour")
                if (!player.givenEgg) add("An egg")
            }
            mesbox((listOf("You still need to get:") + needed).joinToString("<br>"))
            rightOnIt(npc)
            return
        }

        if (!player.givenMilk && MilkSources.take(access)) {
            player.givenMilk = true
            chatPlayer(happy, "Here's a bucket of milk.")
        }
        if (!player.givenFlour && holdsFlour(player) && access.invDel(access.inv, potFlour).success) {
            player.givenFlour = true
            chatPlayer(happy, "Here's a pot of flour.")
        }
        if (!player.givenEgg && holdsEgg(player) && access.invDel(access.inv, "obj.egg").success) {
            player.givenEgg = true
            chatPlayer(happy, "Here's a fresh egg.")
        }

        if (allItemsDelivered(player)) {
            questFinishing(npc)
        } else {
            chatNpc(happy, "Thanks for the ingredients you have got so far. Please get the rest quickly - I'm running out of time! The Duke will throw me into the streets!")
            rightOnIt(npc)
        }
    }

    private suspend fun Dialogue.rightOnIt(npc: Npc) {
        when (
            choice2(
                "I'll get right on it.",
                1,
                "Can you remind me how to find these things again?",
                2,
            )
        ) {
            1 -> chatPlayer(happy, "I'll get right on it.")
            2 -> askWhereToFind(npc)
        }
    }

    private suspend fun Dialogue.askWhereToFind(npc: Npc) {
        chatPlayer(quiz, "So where do I find these ingredients then?")
        showIngredientHelp(npc, first = true)
    }

    private suspend fun Dialogue.showIngredientHelp(npc: Npc, first: Boolean) {
        val last =
            if (first) "Actually, I know where to find this stuff." else "I've got all the information I need. Thanks."
        when (
            choice4(
                "Where do I find some flour?",
                1,
                "How about milk?",
                2,
                "And eggs? Where are they found?",
                3,
                last,
                4,
            )
        ) {
            1 -> {
                chatNpc(happy, "There is a Mill fairly close, go North and then West. Mill Lane Mill is just off the road to Draynor. I usually get my flour from there.")
                if (player.inv.count("obj.pot_empty") > 0) {
                    chatNpc(
                        happy,
                        "Talk to Millie, she'll help, she's a lovely girl and a fine Miller. Make sure you take a pot with you for the flour though, you've got one on you already.",
                    )
                } else {
                    chatNpc(
                        happy,
                        "Talk to Millie, she'll help, she's a lovely girl and a fine Miller. Make sure you take a pot with you for the flour though, there should be one on the table in here.",
                    )
                }
                showIngredientHelp(npc, first = false)
            }
            2 -> {
                chatNpc(happy, "There is a cattle field on the other side of the river, just across the road from the Groats' Farm.")
                chatNpc(happy, "Talk to Gillie Groats, she looks after the Dairy cows - she'll tell you everything you need to know about milking cows!")
                if (player.inv.count("obj.bucket_empty") > 0) {
                    chatNpc(
                        happy,
                        "You'll need an empty bucket for the milk itself. I do see you've got a bucket with you already luckily!",
                    )
                } else {
                    chatNpc(
                        happy,
                        "You'll need an empty bucket for the milk itself. The general store just north of the castle will sell you one for a couple of coins.",
                    )
                }
                showIngredientHelp(npc, first = false)
            }
            3 -> {
                chatNpc(happy, "I normally get my eggs from the Groats' farm, on the other side of the river.")
                chatNpc(happy, "But any chicken should lay eggs.")
                showIngredientHelp(npc, first = false)
            }
            4 -> chatPlayer(happy, last)
        }
    }

    private suspend fun Dialogue.questFinishing(npc: Npc) {
        chatNpc(happy, "You've brought me everything I need! I am saved! Thank you!")
        chatPlayer(happy, "So do I get to go to the Duke's Party?")
        chatNpc(sad, "I'm afraid not, only the big cheeses get to dine with the Duke.")
        chatPlayer(neutral, "Well, maybe one day I'll be important enough to sit on the Duke's table.")
        chatNpc(neutral, "Maybe, but I won't be holding my breath.")
        quest.advanceQuestStage(access)
    }

    private suspend fun Dialogue.dialogAfterCook(npc: Npc) {
        chatNpc(happy, "How is the adventuring going, my friend?")

        when (
            choice4(
                "Do you have any other quests for me?",
                1,
                "I am getting strong and mighty.",
                2,
                "I keep on dying.",
                3,
                "Can I use your range?",
                4,
            )
        ) {
            1 -> chatNpc(sad, "I don't have anything for you to do right now, sorry.")
            2 -> {
                chatPlayer(angry, "I am getting strong and mighty. Grrr")
                chatNpc(happy, "Glad to hear it.")
            }
            3 -> {
                chatPlayer(sad, "I keep on dying.")
                chatNpc(laugh, "Ah well, at least you keep coming back to life!")
            }
            4 -> {
                chatPlayer(quiz, "Can I use your range?")
                chatNpc(happy, "Go ahead - it's a very good range. It's easier to use than most other ranges.")
                chatNpc(happy, "Its called the Cook-o-matic 100. It uses a combination of state of the art temperature regulation and magic.")
                chatPlayer(quiz, "Will it mean my food will burn less often?")
                chatNpc(shifty, "Well, that's what the salesman told us anyway...")
                chatPlayer(confused, "Thanks?")
            }
        }
    }

    private suspend fun Dialogue.dialogQuestNotStarted(npc: Npc) {
        chatNpc(sad, "What am I to do?")

        when (
            choice4(
                "What's wrong?",
                1,
                "You're a cook, why don't you bake me a cake?",
                2,
                "You don't look very happy.",
                3,
                "Nice hat!",
                4,
            )
        ) {
            1 -> cooksWhatsWrong(npc)
            2 -> {
                chatPlayer(quiz, "You're a cook, why don't you bake me a cake?")
                chatNpc(sad, "*sniff* Don't talk to me about cakes...")
                cooksWhatsWrong(npc)
            }
            3 -> {
                chatPlayer(worried, "You don't look very happy.")
                chatNpc(sad, "No, I'm not. The world is caving in around me - I am overcome by dark feelings of impending doom.")
                when (choice2("What's wrong?", 1, "I'd take the rest of the day off if I were you.", 2)) {
                    1 -> cooksWhatsWrong(npc)
                    2 -> {
                        chatPlayer(neutral, "I'd take the rest of the day off if I were you.")
                        chatNpc(worried, "No, that's the worst thing I could do. I'd get in terrible trouble.")
                        chatPlayer(neutral, "Well maybe you need to take a holiday...")
                        chatNpc(sad, "That would be nice, but the Duke doesn't allow holidays for core staff.")
                        chatPlayer(happy, "Hmm, why not run away to the sea and start a new life as a Pirate?")
                        chatNpc(sad, "My wife gets sea sick, and I have an irrational fear of eyepatches. I don't see it working myself.")
                        chatPlayer(sad, "I'm afraid I've run out of ideas.")
                        chatNpc(sad, "I know I'm doomed.")
                        cooksWhatsWrong(npc)
                    }
                }
            }
            4 -> {
                chatPlayer(happy, "Nice hat!")
                chatNpc(confused, "Err thank you. It's a pretty ordinary cooks hat really.")
                chatPlayer(happy, "Still, suits you. The trousers are pretty special too.")
                chatNpc(bored, "Its all standard cook's issue uniform...")
                chatPlayer(laugh, "The whole hat, apron, stripey trousers ensemble - it works. It make you looks like a real cook.")
                chatNpc(angry, "I am a real cook! I haven't got time to be chatting about Culinary Fashion. I am in desperate need of help!")
                cooksWhatsWrong(npc)
            }
        }
    }

    private suspend fun Dialogue.cooksWhatsWrong(npc: Npc) {
        chatPlayer(neutral, "What's wrong?")
        chatNpc(worried, "Oh dear, oh dear, oh dear, I'm in a terrible terrible mess! It's the Duke's birthday today, and I should be making him a lovely big birthday cake.")
        chatNpc(
            sad,
            "I've forgotten to buy the ingredients. I'll never get them in time now. He'll sack me! What will I do? I have four children and a goat to look after. Would you help me? Please?",
        )

        when (choice2("Yes.", 1, "No.", 2, title = "Start the Cook's Assistant quest?")) {
            1 -> {
                chatPlayer(happy, "Yes, I'll help you.")
                quest.advanceQuestStage(access)
                chatNpc(happy, "Oh thank you, thank you. I need milk, an egg and flour. I'd be very grateful if you can get them for me.")
                if (!holdsAll(player)) {
                    askWhereToFind(npc)
                    return
                }
                chatPlayer(happy, "I have all of those ingredients on me already!")
                chatNpc(quiz, "That's an odd coincidence... Were you planning on making a cake too?")
                chatPlayer(happy, "Not exactly. I just had an odd feeling you might be needing these ingredients. If I see a cook, I presume there's food of some kind! Lucky guess I suppose.")
                chatNpc(happy, "Well thank you! Hand them over, please.")
                doubleobjbox(potFlour, MilkSources.MILK, "You hand the cook all of the ingredients.")
                if (!holdsAll(player)) return
                MilkSources.take(access)
                access.invDel(access.inv, "obj.egg")
                access.invDel(access.inv, potFlour)
                player.givenMilk = true
                player.givenFlour = true
                player.givenEgg = true
                questFinishing(npc)
            }
            2 -> {
                chatPlayer(sad, "No, I don't feel like it. Maybe later.")
                chatNpc(angry, "Fine. I always knew you Adventurer types were callous beasts. Go on your merry way!")
            }
        }
    }

    private companion object {
        const val COMPLETE_STAGE = 2
    }
}
