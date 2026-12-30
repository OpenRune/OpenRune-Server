package org.rsmod.content.quest.area.kandarin.fishingcontest

import org.rsmod.api.config.Constants
import org.rsmod.api.config.constants
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.subjectPronoun
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestBonzo.Companion.STRANGER
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.COINS
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.GARLIC
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.ROD_PRICE
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The rival contestants, and Grandpa Jack who used to be one. */
class FishingContestAnglers : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.grandpa_jack") { startDialogue(it.npc) { grandpaJack() } }
        onOpNpc1("npc.bigdave") { startDialogue(it.npc) { bigDave() } }
        onOpNpc1("npc.joshua") { startDialogue(it.npc) { joshua() } }
        onOpNpc1(STRANGER) { startDialogue(it.npc) { stranger() } }
        onOpNpcU(STRANGER) {
            if (it.objType.gameval == GARLIC) {
                startDialogue(it.npc) { offerGarlic() }
            } else {
                mes(constants.dm_default)
            }
        }
    }

    private suspend fun Dialogue.grandpaJack() {
        val address =
            when (player.subjectPronoun()) {
                "He" -> "man"
                "She" -> "lady"
                else -> "one"
            }
        chatNpc(
            happy,
            "Hello young $address! Come to visit old Grandpa Jack? I can tell ye stories for " +
                "sure. I used to be the best fisherman these parts have seen!",
        )
        val topic =
            menu(
                "Tell me a story then." to Topic.STORY,
                "Are you entering the fishing competition?" to Topic.COMPETITION,
                "Sorry, I don't have time now." to Topic.LEAVE,
                "Can I buy one of your fishing rods?" to Topic.ROD,
                "I've forgotten how to fish, can you remind me?" to Topic.REMINDER,
            )
        when (topic) {
            Topic.STORY -> story()
            Topic.COMPETITION -> competition()
            Topic.LEAVE -> {
                chatPlayer(neutral, "Sorry, I don't have time now.")
                chatNpc(sad, "Sigh...")
                chatNpc(sad, "Young people - always in such a rush.")
            }
            Topic.ROD -> sellRod()
            Topic.REMINDER -> fishingReminder()
        }
    }

    private suspend fun Dialogue.story() {
        chatPlayer(happy, "Tell me a story then.")
        chatNpc(
            happy,
            "Well, when I were a young man we used to take fishing trips over to Catherby; The " +
                "fishing over there - now that was something!",
        )
        chatNpc(
            neutral,
            "Anyway, we decided to do a bit of fishing with our nets, I wasn't having the best " +
                "of days turning up nothing but old boots and bits of seaweed. Then my net " +
                "suddenly got really heavy!",
        )
        chatNpc(neutral, "I pulled it up...")
        chatNpc(happy, "To my amazement I'd caught this little chest thing!")
        chatNpc(
            happy,
            "Even more amazing was when I opened it it contained a diamond the size of a " +
                "radish! That's the best catch I've ever had!",
        )
    }

    private suspend fun Dialogue.fishingReminder() {
        chatPlayer(quiz, "I've forgotten how to fish, can you remind me?")
        chatNpc(
            happy,
            "Of course! Let me see now...You'll need a rod and bait. You can fish with a net " +
                "too, but not in the competition.",
        )
        chatPlayer(neutral, "Ok... I think I can get those at Catherby.")
        chatNpc(
            neutral,
            "Then simply find yourself a fishing spot, either in the competition near here, or " +
                "wherever you can - I recommend net fishing in Catherby. Net or Lure the fish " +
                "in the fishing spot by clicking on it and then be",
        )
        chatNpc(neutral, "patient...")
        chatPlayer(quiz, "It's that simple?")
        chatNpc(happy, "Yep! Go get em tiger.")
    }

    private suspend fun Dialogue.competition() {
        chatPlayer(quiz, "Are you entering the fishing competition?")
        chatNpc(neutral, "Ah... the Hemenster fishing competition...")
        chatNpc(
            neutral,
            "I know all about that... I won that four years straight! I'm too old for that lark " +
                "now though...",
        )
        val hints =
            menu(
                "I don't suppose you could give me any hints?" to true,
                "That's less competition for me then." to false,
            )
        if (!hints) {
            chatPlayer(happy, "That's less competition for me then.")
            chatNpc(
                angry,
                "Why you young whippersnapper! If I was twenty years younger I'd show you " +
                    "something that's for sure!",
            )
            return
        }
        chatPlayer(quiz, "I don't suppose you could give me any hints?")
        chatNpc(
            neutral,
            "Well, you sometimes get these really big fish in the water just by the outflow pipes.",
        )
        chatNpc(neutral, "I think they're some kind of carp...")
        chatNpc(
            neutral,
            "I used to get those from McGrubor's wood, north of here. Just dig around in the red " +
                "vines up there but be careful of the guard dogs.",
        )
        chatPlayer(
            worried,
            "There's this weird creepy guy who says he's not a vampyre using that spot. He keeps " +
                "winning too.",
        )
        chatNpc(
            neutral,
            "Ahh well, I'm sure you'll find something to put him off. After all, there must be a " +
                "kitchen around here with some garlic in it, perhaps in Seers Village or " +
                "Ardougne. If he's pretending to be a vampyre then he can pretend",
        )
        chatNpc(neutral, "to be scared of garlic!")
        chatPlayer(happy, "You're right! Thanks Jack!")
    }

    private suspend fun Dialogue.sellRod() {
        chatPlayer(quiz, "Can I buy one of your fishing rods?")
        if (FishingContestItems.hasRod(player)) {
            chatNpc(
                neutral,
                "But young man, you have your own. I'll not sell you mine when you already have " +
                    "one!",
            )
            return
        }
        chatNpc(
            happy,
            "Of course you can young man. Let's see now...I think 5 gold is a fair price for a " +
                "rod which has won the Fishing contest before eh?",
        )
        if (player.inv.count(COINS) < ROD_PRICE) {
            chatPlayer(sad, "I don't have enough money for that, I'll go get some and come back.")
            chatNpc(neutral, "Right you are. I'll be here.")
            return
        }
        val buying =
            menu(
                "Very fair, I'll buy that rod!" to true,
                "That's too rich for me, I'll go to Catherby." to false,
            )
        if (!buying) {
            chatPlayer(neutral, "That's too rich for me, I'll go to Catherby.")
            chatNpc(
                neutral,
                "If you're sure.... passing up an opportunity of a lifetime you are.",
            )
            return
        }
        chatPlayer(happy, "Very fair, I'll buy that rod!")
        chatNpc(happy, "Excellent choice!")
        if (!FishingContestItems.buyRod(player)) {
            chatPlayer(
                sad,
                "Only problem is, I don't have any space to carry one right now. Let me get back " +
                    "to you on that.",
            )
            chatNpc(neutral, "Right you are. I'll be here.")
            return
        }
        mesbox("You hand over the money and receive a fishing rod.")
        chatPlayer(happy, "Thanks!")
        chatNpc(happy, "You're welcome young 'un.")
    }

    private suspend fun Dialogue.bigDave() {
        chatNpc(happy, "Hey guy! Always nice to see a fresh face!")
        val topic =
            menu(
                "So you're the champ?" to 0,
                "Can I fish here instead of you?" to 1,
                "Do you have any tips for me?" to 2,
            )
        when (topic) {
            0 -> {
                chatPlayer(quiz, "So you're the champ?")
                chatNpc(
                    happy,
                    "That's right, guy! Ain't nobody better at fishing round here than me! " +
                        "That's for sure!",
                )
            }
            1 -> {
                chatPlayer(quiz, "Can I fish here instead of you?")
                chatNpc(neutral, "Sorry guy! This is my lucky spot!")
            }
            else -> {
                chatPlayer(quiz, "Do you have any tips for me?")
                chatNpc(
                    neutral,
                    "Why would I help you? I wanna stay the best! I'm not givin' away my secrets " +
                        "like old Grampa Jack does!",
                )
                chatPlayer(quiz, "Who's Grampa Jack?")
                chatNpc(neutral, "You really have no clue do you! $JACK_LIVES_NEARBY")
            }
        }
    }

    private suspend fun Dialogue.joshua() {
        chatNpc(neutral, "Yeah? What you want?")
        val topic =
            menu(
                "Um... nothing really..." to 0,
                "Can I fish here instead of you?" to 1,
                "Do you have any tips for me?" to 2,
            )
        when (topic) {
            0 -> {
                chatPlayer(worried, "Um... nothing really...")
                chatNpc(angry, "Quit bugging me then! I got me some fish to catch!")
            }
            1 -> {
                chatPlayer(quiz, "Can I fish here instead of you?")
                chatNpc(neutral, "Nuh uh dude. Less talk, more fishing!")
            }
            else -> {
                chatPlayer(quiz, "Do you have any tips for me?")
                chatNpc(
                    neutral,
                    "Dude! Why should I help you? You like, might beat me! I'm not giving away " +
                        "my secrets like that dude Grampa Jack does!",
                )
                chatPlayer(quiz, "Who's Grampa Jack?")
                val says =
                    if (player.appearance.bodyType == Constants.bodytype_a) {
                        "he says"
                    } else {
                        "she says"
                    }
                chatNpc(neutral, "Who's Grampa Jack $says! $JACK_LIVES_NEARBY")
            }
        }
    }

    private suspend fun Dialogue.stranger() {
        chatNpc(neutral, "...")
        val topic =
            menu("...?" to 0, "Who are you?" to 1, "So... you like fishing?" to 2)
        when (topic) {
            0 -> {
                chatPlayer(confused, "...?")
                chatNpc(neutral, "...")
                chatPlayer(confused, ".....?")
                chatNpc(neutral, "......")
            }
            1 -> askWhoHeIs()
            else -> askAboutHobby()
        }
    }

    private suspend fun Dialogue.askWhoHeIs() {
        chatPlayer(quiz, "Who are you?")
        chatNpc(neutral, "My name iz Vlad. I come from far avay, vere the sun iz not so bright.")
        val topic =
            menu(
                "You're a vampyre aren't you?" to 0,
                "Is it nice there?" to 1,
                "So you like fishing?" to 2,
            )
        when (topic) {
            0 -> accuse()
            1 -> askAboutHome()
            else -> askAboutHobby()
        }
    }

    private suspend fun Dialogue.askAboutHome() {
        chatPlayer(quiz, "Is it nice there?")
        chatNpc(happy, "It is vonderful! Ze vomen are beautiful und ze nights are long!")
        val topic =
            menu(
                "You're a vampyre aren't you?" to 0,
                "So you like fishing?" to 1,
                "Well, good luck with the fishing." to 2,
            )
        when (topic) {
            0 -> accuse()
            1 -> askAboutHobby()
            else -> wishLuck()
        }
    }

    private suspend fun Dialogue.askAboutHobby() {
        chatPlayer(quiz, "So... you like fishing?")
        chatNpc(
            neutral,
            "My doctor told me to take up ein velaxing hobby. Vhen I am stressed I tend to get " +
                "ein little..",
        )
        chatNpc(neutral, "..thirsty.")
        val topic =
            menu(
                "You're a vampyre aren't you?" to 0,
                "If you get thirsty you should drink something." to 1,
                "Well, good luck with the fishing." to 2,
            )
        when (topic) {
            0 -> accuse()
            1 -> {
                chatPlayer(neutral, "If you get thirsty you should drink something.")
                chatNpc(neutral, "I tsink I may do zat soon...")
            }
            else -> wishLuck()
        }
    }

    private suspend fun Dialogue.accuse() {
        chatPlayer(shocked, "You're a vampyre aren't you?")
        chatNpc(
            angry,
            "Just because I can't stand ze smell ov garlic und I don't like bright sunlight " +
                "doesn't necessarily mean I'm ein vampyre!",
        )
    }

    private suspend fun Dialogue.wishLuck() {
        chatPlayer(happy, "Well, good luck with the fishing.")
        chatNpc(neutral, "Luck haz notsing to do vith it it is all in ze technique.")
    }

    // UNVERIFIED: the wording when garlic is used on him (wiki description).
    private suspend fun Dialogue.offerGarlic() {
        chatNpc(shocked, "Get that foul thing away from me!")
        chatPlayer(worried, "Sorry! I didn't mean any harm.")
    }

    private enum class Topic { STORY, COMPETITION, LEAVE, ROD, REMINDER }

    private companion object {
        const val JACK_LIVES_NEARBY =
            "He won this competition four years in a row! He lives in the house just outside the " +
                "gate."
    }
}
