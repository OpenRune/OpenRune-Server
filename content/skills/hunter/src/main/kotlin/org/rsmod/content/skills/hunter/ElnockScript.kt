package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.utils.time.epochMinute
import org.rsmod.content.skills.hunter.ElnockExchange.Companion.openExchange
import org.rsmod.content.skills.hunter.ImplingScript.Companion.IMPLING_JAR
import org.rsmod.content.skills.hunter.ImplingScript.Companion.NET
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.learnedToCatch by boolVarBit("varbit.ii_elnock_var")
private var Player.givenEquipment by boolVarBit("varbit.ii_elnock_given_freestuff")
private var Player.jarsBought by intVarBit("varbit.ii_daily_jars_purchased")
private var Player.jarsBoughtDay by intVarp("varp.ii_daily_jars_day")

private enum class FirstQuestion {
    Place,
    Implings,
    Catching,
    Wheat,
    Dragon,
    Buy,
    Leave,
}

private enum class CatchingQuestion(val option: String) {
    Jars("Tell me more about these jars."),
    Imps("Tell me more about these thieving imps."),
    Equipment("So what's this equipment you can give me then?"),
    Spare(ElnockScript.SPARE),
    Buy(ElnockScript.BUY),
    Leave(ElnockScript.LEAVE),
}

// UNVERIFIED: the expressions (a Leagues capture alone for his first talk and the equipment, a guess for the rest)
class ElnockScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(ELNOCK) { startDialogue(it.npc) { if (player.learnedToCatch) welcomeBack() else introduce() } }
        onOpNpc3(ELNOCK) { openExchange() }
    }

    private suspend fun Dialogue.introduce() {
        chatPlayer(neutral, "What's a gnome doing here?")
        chatNpc(neutral, "I'm an investigator. I'm watching the implings.")
        // UNVERIFIED: this and the next question's expression (Leagues capture only)
        chatPlayer(neutral, "Why would you want to do that?")
        chatNpc(neutral, "My client has asked me to find out where certain missing items have been going.")
        chatPlayer(neutral, "Who is this client?")
        chatNpc(
            neutral,
            "I'm not at liberty to discuss that. Investigator-client confidentiality don't you know.",
        )
        var asked: FirstQuestion? = null
        while (true) {
            asked = firstQuestion(asked)
            when (asked) {
                FirstQuestion.Place -> tellOfPlace()
                FirstQuestion.Implings -> tellOfImplings()
                FirstQuestion.Wheat -> tellOfWheat()
                FirstQuestion.Dragon -> tellOfDragonEquipment()
                FirstQuestion.Buy -> {
                    // UNVERIFIED: that he sells before he has told how to catch implings (guess from the option)
                    chatPlayer(neutral, BUY)
                    return buyJars()
                }
                FirstQuestion.Leave -> return chatPlayer(neutral, LEAVE)
                FirstQuestion.Catching -> {
                    chatPlayer(quiz, "Can I catch these implings, then?")
                    chatNpc(neutral, "Indeed you may. In fact I encourage it. You will, however, require some equipment.")
                    tellHowToCatch("a butterfly net")
                    player.learnedToCatch = true
                    return catchingQuestions()
                }
            }
        }
    }

    private suspend fun Dialogue.firstQuestion(asked: FirstQuestion?): FirstQuestion {
        val place = "Where is this place?" to FirstQuestion.Place
        val implings = "So what are these implings?" to FirstQuestion.Implings
        val catching = "Can I catch these implings then?" to FirstQuestion.Catching
        val wheat = WHEAT to FirstQuestion.Wheat
        // UNVERIFIED: the second page on a normal world (a review's quote of a Leagues capture; the wiki words its first option differently)
        val dragon = DRAGON_OPTION to FirstQuestion.Dragon
        val buy = BUY to FirstQuestion.Buy
        val leave = LEAVE to FirstQuestion.Leave
        // UNVERIFIED: the pages once a question was asked (guess: it goes, and the rest move up)
        val left = listOf(place, implings, catching, wheat, dragon, buy, leave).filter { it.second != asked }
        while (true) {
            choose(left.take(4) + (MORE to null))?.let { return it }
            choose(left.drop(4) + (BACK to null))?.let { return it }
        }
    }

    private suspend fun Dialogue.tellOfPlace() {
        chatPlayer(quiz, "Where is this place?")
        chatNpc(neutral, "The fairies call it Puro-Puro. It seems to be the home plane of the implings.")
        chatNpc(
            neutral,
            "I don't think these creatures have a name for it. As you can see there isn't a lot else here other " +
                "than wheat.",
        )
        chatPlayer(quiz, "How did you get here?")
        chatNpc(neutral, "The same way you did, I suspect. Through a portal in a wheat field. I followed one back.")
        chatPlayer(neutral, "I haven't noticed them do that.")
        chatNpc(neutral, "That's why I'm the investigator and you're the adventurer.")
    }

    private suspend fun Dialogue.tellOfImplings() {
        chatPlayer(quiz, "So, what are these implings?")
        chatNpc(
            neutral,
            "That's a very interesting question. My best guess is that they are relatives to imps, which is why " +
                "there are imps here as well.",
        )
        chatNpc(
            neutral,
            "Implings do appear to like collecting objects and, as my clients have noted, have no concept of " +
                "ownership. However, I do not sense any malicious intent.",
        )
        chatNpc(
            neutral,
            "It is my observation that they collect things that other creatures want, rather than they want them " +
                "themselves. It seems to provide them with sustenance.",
        )
        chatPlayer(quiz, "So they feed off our desire for things?")
        chatNpc(
            neutral,
            "Possibly. Either way, it seems that they almost exclusively collect things that people want, except " +
                "their younglings who I infer haven't learnt the best things to collect yet.",
        )
        chatPlayer(quiz, "So the more experienced implings have the more desirable items?")
        chatNpc(neutral, "That is my observation. Yes.")
    }

    private suspend fun Dialogue.tellOfDragonEquipment() {
        chatPlayer(neutral, DRAGON)
        chatNpc(
            neutral,
            "Have you indeed? Well, that may well be true, though bear in mind that implings are quite small so " +
                "they are unlikely to be lugging a sizeable shield around with them. However, since it seems that " +
                "dragon items are",
        )
        chatNpc(
            neutral,
            "very desirable to humans then it certainly is possible that the most expert implings may try to " +
                "obtain such equipment.",
        )
        chatPlayer(happy, "So, it's true then? Cool!")
        chatNpc(
            neutral,
            "I should warn you, though, if the impling is strong enough to collect dragon equipment, then you will " +
                "have to be very skilled at hunting implings in order to catch them.",
        )
    }

    private suspend fun Dialogue.tellOfWheat() {
        chatPlayer(quiz, WHEAT)
        chatNpc(
            neutral,
            "The wheat here can be hard to push through and pushing through it can make you stronger. I found it " +
                "easier to push through it for about half an hour just after coming through a temporary crop " +
                "circle. I call it",
        )
        chatNpc(neutral, "the Farmer's Affinity.")
        if (player.wheatStrengthXpOff) {
            chatPlayer(neutral, "I want to become stronger pushing through the wheat.")
            if (choice2("Yes", true, "No", false, title = "Turn wheat Strength XP ON?")) player.wheatStrengthXpOff = false
            return
        }
        chatPlayer(quiz, "What if I didn't want to become stronger pushing through the wheat?")
        chatNpc(
            neutral,
            "I could give you oil to rub on you to reduce friction. Still as hard to push but you don't get stronger.",
        )
        if (choice2("Yes", true, "No", false, title = "Turn wheat Strength XP OFF?")) player.wheatStrengthXpOff = true
    }

    private suspend fun Dialogue.tellHowToCatch(net: String) {
        chatNpc(
            neutral,
            "Firstly you will need $net in which to catch them and at least one special impling jar to store an " +
                "impling.",
        )
        chatNpc(
            neutral,
            "You will also require some experience as a Hunter since these creatures are elusive. The more immature " +
                "implings require less experience, but some of the rarer implings are extraordinarily hard to find " +
                "and catch.",
        )
        chatNpc(
            neutral,
            "Once you have caught one, you may break the jar open and obtain the object the impling is carrying. " +
                "Alternatively, you may exchange certain combinations of jars with me. I will return the jars to my " +
                "clients. In",
        )
        chatNpc(
            neutral,
            "exchange I will be able to provide you with some equipment that may help you hunt butterflies more " +
                "effectively.",
        )
        chatNpc(
            neutral,
            "Also, beware. Those imps walking around the maze do not like the fact that their kindred spirits are " +
                "being captured and will attempt to steal any full jars you have on you, setting the implings free.",
        )
    }

    private suspend fun Dialogue.catchingQuestions() {
        var asked: CatchingQuestion? = null
        while (true) {
            val left = CatchingQuestion.entries.filter { it != asked }
            asked = choose(left.take(5).map { it.option to it })
            when (asked) {
                CatchingQuestion.Jars -> if (tellOfJars()) return buyJars()
                CatchingQuestion.Imps -> tellOfImps()
                CatchingQuestion.Equipment -> tellOfEquipment()
                CatchingQuestion.Spare -> return spareEquipment()
                CatchingQuestion.Buy -> {
                    // UNVERIFIED: the expression (Leagues capture only)
                    chatPlayer(neutral, BUY)
                    return buyJars()
                }
                CatchingQuestion.Leave -> return chatPlayer(neutral, asked.option)
            }
        }
    }

    private suspend fun Dialogue.tellOfJars(): Boolean {
        chatNpc(
            neutral,
            "You cannot use an ordinary butterfly jar as a container as the implings will escape from them with " +
                "ease. However, I have done some investigation and have come up with a solution - if a butterfly " +
                "jar is coated",
        )
        chatNpc(neutral, "with a thin layer of a substance noxious to them they become incapable of escape.")
        chatPlayer(quiz, "What substance is that, then?")
        chatNpc(
            neutral,
            "I have tried a few experiments with the help of a friend back home, and it turns out that a " +
                "combination of anchovy oil and flowers - marigolds, rosemary or nasturtiums - will work.",
        )
        chatPlayer(quiz, "How do you make anchovy oil then?")
        chatNpc(neutral, "I'd grind up some cooked anchovies and pass them through a sieve.")
        chatPlayer(quiz, "Where do I make these jars?")
        chatNpc(neutral, "Well, I believe there is a chemist in Rimmington that has a small still that you could use.")
        chatPlayer(quiz, "Is there anywhere I can buy these jars?")
        chatNpc(
            neutral,
            "Well I may be able to let you have a few - if it means you will start hunting these implings - " +
                "although I do not have an infinite supply.",
        )
        chatNpc(neutral, "Would you like to buy some?")
        return choice2("Yes", true, "No", false, title = "Would you like to buy some impling jars?")
    }

    private suspend fun Dialogue.tellOfImps() {
        chatPlayer(quiz, "Tell me more about these thieving imps.")
        chatNpc(
            neutral,
            "Imps and implings appear to be related, and the imps here are quite protective of their smaller " +
                "relations. If you allow them to get too close then they will attempt to steal jarred implings from " +
                "your pack, if you have them.",
        )
        chatNpc(
            neutral,
            "They will then set them free, dropping your jar on the floor. So, if you're quick, you may be able to " +
                "catch it again.",
        )
        chatNpc(
            neutral,
            "I have some impling deterrent which I may trade if you prove that you can catch implings well.",
        )
    }

    private suspend fun Dialogue.tellOfEquipment() {
        chatPlayer(quiz, "So what's this equipment you can give me, then?")
        chatNpc(
            neutral,
            "I have been given permission by my clients to give three pieces of equipment to able hunters.",
        )
        chatNpc(
            neutral,
            "Firstly, I have some imp deterrent. If you bring me three baby implings, two young implings and one " +
                "gourmet impling already jarred, I will give you a vial. Imps don't like the smell, so they will be " +
                "less likely to",
        )
        chatNpc(neutral, "steal jarred implings from you.")
        chatNpc(
            neutral,
            "Secondly, I have magical insect nets. If you bring me three gourmet implings, two earth implings and " +
                "one essence impling I will give you a new net. It will help you catch both implings and butterflies.",
        )
        chatNpc(
            neutral,
            "Lastly, I have magical jar generators. If you bring me three essence implings, two eclectic implings " +
                "and one nature impling I will give you a jar generator. This object will create either butterfly or " +
                "impling jars (up to",
        )
        chatNpc(neutral, "a limited number of charges) without having to carry a pack full of them.")
    }

    private suspend fun Dialogue.welcomeBack() {
        chatNpc(
            neutral,
            "Ah, good day, it's you again. Would you like to trade, or get an impling collector's scroll? Or can I " +
                "help you some other way?",
        )
        while (true) {
            when (returnQuestion()) {
                REMIND -> {
                    chatPlayer(quiz, REMIND)
                    chatNpc(neutral, "Certainly.")
                    tellHowToCatch("an insect net")
                    return catchingQuestions()
                }
                TRADE -> return access.openExchangeFromChat()
                SPARE -> return spareEquipment()
                SCROLL -> scroll()
                WHEAT -> return tellOfWheat()
                BUY -> {
                    // UNVERIFIED: the expression (Leagues capture only)
                    chatPlayer(neutral, BUY)
                    return buyJars()
                }
            }
        }
    }

    private suspend fun Dialogue.returnQuestion(): String {
        while (true) {
            val first = choice4(REMIND, REMIND, TRADE, TRADE, SPARE, SPARE, MORE, MORE, title = MENU_TITLE)
            if (first != MORE) return first
            // UNVERIFIED: how the second page leads back to the first (never recorded)
            val second = choice4(SCROLL, SCROLL, WHEAT, WHEAT, BUY, BUY, MORE, MORE, title = MENU_TITLE)
            if (second != MORE) return second
        }
    }

    private fun ProtectedAccess.openExchangeFromChat() {
        ifCloseChat()
        openExchange()
    }

    private suspend fun Dialogue.spareEquipment() {
        chatPlayer(quiz, SPARE)
        if (player.givenEquipment) {
            chatNpc(neutral, "I have already given you some equipment.")
        } else if (access.giveSpareEquipment()) {
            chatNpc(neutral, "There you go. You have everything you need now.")
        } else {
            // UNVERIFIED: the words on a normal world (Leagues capture only; not in the wiki's transcript)
            chatNpc(
                neutral,
                "You'd better clear some space in your inventory for a butterfly net and 7 jars and a collector's " +
                    "scroll, then.",
            )
            return
        }
        chatNpc(
            neutral,
            "If you are ready to start hunting implings, then enter the main part of the maze.",
        )
        chatNpc(
            neutral,
            "Just push through the wheat that surrounds the centre of the maze and get catching!",
        )
        // UNVERIFIED: the full stop on a normal world (Leagues captures of his other menus; the wiki has none here)
        if (choice2(WHEAT, true, LEAVE, false, title = MENU_TITLE)) tellOfWheat() else chatPlayer(neutral, LEAVE)
    }

    private fun ProtectedAccess.giveSpareEquipment(): Boolean {
        if (player.givenEquipment) return false
        val given =
            player.invTransaction(inv) {
                val target = select(inv)
                add(target, NET.asRSCM(RSCMType.OBJ), 1)
                add(target, IMPLING_JAR.asRSCM(RSCMType.OBJ), SPARE_JARS)
                add(target, IMPLING_SCROLL.asRSCM(RSCMType.OBJ), 1)
            }
        if (given.success) player.givenEquipment = true
        return given.success
    }

    private suspend fun Dialogue.scroll() {
        chatPlayer(quiz, SCROLL)
        if (IMPLING_SCROLL in player.inv) {
            chatNpc(
                neutral,
                "You've already got one with you - carrying more won't help! You can always get replacements from me " +
                    "if you lost it.",
            )
        } else if (access.invAdd(player.inv, IMPLING_SCROLL).success) {
            objbox(
                IMPLING_SCROLL,
                "Elnock gives you a scroll. If you check it whilst in the maze you will see how many of each " +
                    "impling you have captured.",
            )
        } else {
            // UNVERIFIED: the words (guess: those of the jars he sells)
            access.mes(NO_SPACE)
        }
    }

    private suspend fun Dialogue.buyJars() {
        if (player.jarsLeft() == 0) {
            chatNpc(
                neutral,
                "You've already purchased 10 jars today, that's enough. Please come back tomorrow if you'd like to " +
                    "buy more.",
            )
            return
        }
        chatNpc(
            neutral,
            "I usually prefer trading these jars for implings, but if you desperately need them I'm willing to sell " +
                "you up to 10 jars per day.",
        )
        chatNpc(neutral, "I will sell these jars for 2,000 coins each. How many would you like to purchase?")
        if (access.invCoinTotal() < JAR_PRICE) {
            chatPlayer(sad, "I haven't got enough coins to buy any at the moment.")
            return
        }
        val count = jarCount()
        if (count == 0 || !confirmJars(count)) {
            chatNpc(neutral, "My time is valuable, please give me a serious offer next time.")
            return
        }
        if (access.invCoinTotal() < count * JAR_PRICE) {
            chatNpc(
                neutral,
                "You don't seem to have brought enough coins, please come back with ${coins(count)} coins if you'd " +
                    "like to buy the jars.",
            )
            return
        }
        if (!access.sellJars(count)) {
            // UNVERIFIED: the words on a normal world (Leagues capture only; not in the wiki's transcript)
            access.mes(NO_SPACE)
            return
        }
        if (player.jarsLeft() == 0) {
            chatNpc(happy, "Here you go. If you need some more I'll have 10 new jars ready for purchase tomorrow.")
        } else {
            chatNpc(
                happy,
                "Here you go. You can come back if you need more and tomorrow I will have another 10 jars ready for " +
                    "purchase.",
            )
        }
    }

    private suspend fun Dialogue.jarCount(): Int {
        while (true) {
            val left = player.jarsLeft()
            // UNVERIFIED: the spaces round the dash on a normal world (Leagues capture only; the wiki has none)
            val count = access.countDialog("How many jars would you like to purchase? (1 - $left)")
            if (count <= left) return count
            chatNpc(
                neutral,
                "That's too many, I can let you purchase a maximum of ${jars(left)} for a total of ${coins(left)} " +
                    "coins today.",
            )
        }
    }

    private suspend fun Dialogue.confirmJars(count: Int): Boolean {
        chatNpc(
            neutral,
            "So you would like to purchase ${jars(count)}, costing you a total of ${coins(count)} coins. Is that " +
                "correct?",
        )
        val offer = if (count == 1) "1 impling jar" else "$count impling jars"
        // UNVERIFIED: the title on a normal world (Leagues capture only; not in the wiki's transcript)
        return choice2("Yes", true, "No", false, title = "Purchase $offer for ${coins(count)} coins?")
    }

    private fun ProtectedAccess.sellJars(count: Int): Boolean {
        val left = player.jarsLeft()
        if (count !in 1..left) return false
        val sold =
            player.invTransaction(inv) {
                val target = select(inv)
                delete(target, COINS.asRSCM(RSCMType.OBJ), count * JAR_PRICE)
                add(target, IMPLING_JAR.asRSCM(RSCMType.OBJ), count)
            }
        if (sold.failure) return false
        player.jarsBought = JARS_PER_DAY - left + count
        player.jarsBoughtDay = today()
        return true
    }

    private fun Player.jarsLeft(): Int = if (jarsBoughtDay == today()) JARS_PER_DAY - jarsBought else JARS_PER_DAY

    private fun today(): Int = epochMinute() / MINUTES_PER_DAY

    private fun jars(count: Int): String = if (count == 1) "1 jar" else "$count jars"

    private fun coins(count: Int): String = "%,d".format(count * JAR_PRICE)

    private suspend fun <T> Dialogue.choose(options: List<Pair<String, T>>): T {
        val (a, b) = options
        val c = options.getOrNull(2) ?: return choice2(a.first, a.second, b.first, b.second, title = MENU_TITLE)
        val d =
            options.getOrNull(3)
                ?: return choice3(a.first, a.second, b.first, b.second, c.first, c.second, title = MENU_TITLE)
        val e =
            options.getOrNull(4)
                ?: return choice4(
                    a.first, a.second, b.first, b.second, c.first, c.second, d.first, d.second,
                    title = MENU_TITLE,
                )
        return choice5(
            a.first, a.second, b.first, b.second, c.first, c.second, d.first, d.second, e.first, e.second,
            title = MENU_TITLE,
        )
    }

    internal companion object {
        const val ELNOCK = "npc.ii_elnock"
        const val IMPLING_SCROLL = "obj.ii_impling_scroll"
        const val COINS = "obj.coins"
        const val SPARE_JARS = 7
        const val JAR_PRICE = 2000
        const val JARS_PER_DAY = 10
        const val MINUTES_PER_DAY = 24 * 60
        const val NO_SPACE = "You don't have enough inventory space to do that."
        const val MENU_TITLE = "What would you like to say?"
        const val MORE = "More..."
        const val BACK = "Back..."
        const val LEAVE = "Thanks, I'll get going."
        const val WHEAT = "Can you tell me about the wheat?"
        const val DRAGON = "I've heard I may find dragon equipment in Puro-Puro."
        const val DRAGON_OPTION = "Can I find dragon equipment in Puro-Puro?"
        const val REMIND = "Can you remind me how to catch implings again?"
        const val TRADE = "Can I trade some jarred implings please?"
        const val SPARE = "Do you have some spare equipment I can use?"
        const val SCROLL = "Can I have an impling collector's scroll, please?"
        const val BUY = "Can I buy a few impling jars?"
    }
}
