package org.rsmod.content.skills.sailing.scripts

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.skills.sailing.SailingQuests
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.charting.ChartingSea
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Chartin' Charles McAtless, who pays for fully charted oceans (and for everything) as
 * "training" and sells the charting drinks. His lines are the OSRS Wiki's transcript
 * `Tutor.Charting.js`: the captain's log in the
 * inventory, an ocean's level, 78 for everything, and every owed bonus paid at once. His
 * Get-training form (1554) skips the menus.
 */
class CharlesScript @Inject constructor(private val objRepo: ObjRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        for (npc in CHARLES) {
            onOpNpc1(npc) { talk(it.npc) }
        }
        onOpNpc3(TRAINING_FORM) { training(it.npc) }
    }

    private enum class Menu {
        Initial,
        Types,
        MoreTypes,
        Rewards,
        Drinks,
        End,
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) {
        val firstTime = player.vars[Charting.TUTOR_MET] == 0
        startDialogue(npc) {
            chatPlayer(happy, "Hello!")
            var menu =
                if (firstTime) {
                    introduction()
                } else {
                    chatNpc(happy, "Good day!")
                    Menu.Initial
                }
            while (menu != Menu.End) {
                menu =
                    when (menu) {
                        Menu.Initial -> initialMenu(firstTime)
                        Menu.Types -> typesMenu()
                        Menu.MoreTypes -> moreTypesMenu()
                        Menu.Rewards -> rewardsMenu()
                        Menu.Drinks -> drinksMenu()
                        Menu.End -> Menu.End
                    }
            }
        }
    }

    private suspend fun Dialogue.introduction(): Menu {
        chatNpc(happy, "Good day! What can I do for you?")
        chatPlayer(neutral, "Junior Jim told me that you might be able to help me out with sea charting.")
        chatNpc(happy, "Ah, that I can do indeed. You see, I am a map maker extraordinaire.")
        chatPlayer(confused, "I find that a little hard to believe...")
        mesbox("Charles gestures at his blindfold.")
        chatNpc(
            neutral,
            "Don't let this fool you. It takes more than eyes to make a map. They named the mapping book " +
                "after me, you see...",
        )
        mesbox("He flashes a copy of a book at you titled 'McAtless's Multitude of Maps'.")
        chatNpc(neutral, "Both of them...")
        mesbox("He shows you another called 'The Charlespendium of Sea Charts'.")
        chatPlayer(neutral, "I see...")
        chatNpc(happy, "So, as you can now see, I am very much the man to speak to about this sort of thing.")
        if (SPYGLASS !in access.inv) {
            chatNpc(happy, "Here, I have a spare spyglass you can have.")
            access.invAddOrDrop(objRepo, SPYGLASS)
            mesbox("Charles thrusts a spyglass into your hands.")
            chatNpc(laugh, "You are quite welcome to use it to admire me from afar!")
        }
        access.player.setVarbit(Charting.TUTOR_MET, 1)
        chatNpc(happy, "So, what specifically would you like to know about charting?")
        return Menu.Initial
    }

    private suspend fun Dialogue.initialMenu(firstTime: Boolean): Menu {
        val pick =
            if (firstTime) {
                choice5(
                    "How do I go about charting the sea?",
                    0,
                    "Can you tell me more about a specific type of charting?",
                    1,
                    "What do I get from charting the sea?",
                    2,
                    "Can you tell me about your parrot?",
                    3,
                    "I'd better get going.",
                    4,
                )
            } else {
                choice4(
                    "How do I go about charting the sea?",
                    0,
                    "What do I get from charting the sea?",
                    2,
                    "Can you tell me about your parrot?",
                    3,
                    "I'd better get going.",
                    4,
                )
            }
        return when (pick) {
            0 -> {
                howToChart()
                Menu.Types
            }
            1 -> Menu.Types
            2 -> {
                whatDoIGet()
                Menu.Rewards
            }
            3 -> {
                parrot()
                Menu.Initial
            }
            else -> {
                chatPlayer(neutral, "I'd better get going.")
                chatNpc(happy, "Until we meet again!")
                Menu.End
            }
        }
    }

    private suspend fun Dialogue.parrot() {
        chatPlayer(neutral, "Can you tell me about your parrot?")
        mesbox("The previously still parrot turns its head to look you in the eye.")
        chatNpc(happy, "That's Spot. He's my seeing eye parrot. Say hello, Spot!")
        mesbox("The parrot reluctantly bows its head slightly.")
        chatPlayer(neutral, "Not very talkative is he?")
        mesbox("Spot narrows his eyes at you.")
        chatNpc(
            neutral,
            "Afraid he's mute. He hasn't talked for a good long time, but he still finds ways to express himself.",
        )
        mesbox("Spot sticks his tongue out at you.")
    }

    private suspend fun Dialogue.howToChart() {
        chatPlayer(neutral, "How do I go about charting the sea?")
        chatNpc(
            neutral,
            "Well, that very much depends. You see, when it comes to charting, there are quite a few different " +
                "things you'll want to track. What you need to do is going to vary depending on what it is you're " +
                "tracking.",
        )
        chatNpc(
            neutral,
            "That said, the starting point is always going to be your captain's log. I actually helped author the " +
                "standard log that we give out around the Pandemonium.",
        )
        chatNpc(
            happy,
            "I made sure to include some big hints in there about the things you might find on your sailing " +
                "adventures.",
        )
        mesbox("You get the distinct impression you were just winked at by a blindfolded eye.")
        chatPlayer(neutral, "You say there are a few different things I might want to track. What are they?")
        chatNpc(
            neutral,
            "Well, you have both big and small points of interest, water currents, sea depths, weather patterns, " +
                "and then there's also drink crates. They're a curious one that Steve likes people to track.",
        )
    }

    private suspend fun Dialogue.typesMenu(): Menu {
        val pick =
            choice5(
                "Can you tell me about charting smaller points of interest?",
                0,
                "Can you tell me about charting larger points of interest?",
                1,
                "Can you tell me about drink crates?",
                2,
                "Can you tell me about tracking currents?",
                3,
                "More options...",
                4,
            )
        when (pick) {
            0 -> {
                chatPlayer(neutral, "Can you tell me about charting smaller points of interest?")
                chatNpc(
                    neutral,
                    "Well, you'll likely spot some interesting things in the sea and on some of the less explored " +
                        "islands that you find whilst out sailing.",
                )
                chatNpc(
                    happy,
                    "Charting these things is simple. All you need to do is just make a note of them as you find them!",
                )
                mesbox(
                    "Many points of interest don't require any tools to chart. Just interact with them from your " +
                        "boat or while on foot when close enough to them."
                )
            }
            1 -> {
                chatPlayer(neutral, "Can you tell me about charting larger points of interest?")
                chatNpc(neutral, "Ah, for them, you'll want to find a good spot and use a spyglass to take it all in.")
                chatPlayer(confused, "But how do I know where a good spot is?")
                chatNpc(
                    neutral,
                    "That can take a bit of practice, but if you pay close attention, you might find some very " +
                        "subtle, definitely not obvious signs of where the best places are...",
                )
                mesbox(
                    "The spyglass can be used to chart larger points of interest. You can do so either from your " +
                        "boat or while on foot. Keep an eye out for the sparkly white circles that show where a " +
                        "spyglass can be used."
                )
            }
            2 -> drinkCrates()
            3 -> currents()
            else -> return Menu.MoreTypes
        }
        return Menu.Types
    }

    private suspend fun Dialogue.drinkCrates() {
        chatPlayer(neutral, "Can you tell me about drink crates?")
        if (!SailingQuests.completed(access.player, PRYING_TIMES)) {
            chatNpc(
                neutral,
                "They're a bit of an interesting one. It's been argued that they're not actually completely " +
                    "essential for charting the sea, but Steve thinks otherwise. Probably best you talk to him if " +
                    "you want to know more.",
            )
            mesbox("You need to complete the Prying Times quest to learn about drink crates.")
            return
        }
        chatNpc(
            neutral,
            "They're a bit of an interesting one. On your travels, you may spot some sealed crates floating in the sea.",
        )
        chatNpc(
            happy,
            "Once you find one, just pry it open with your crowbar. If you're lucky, there will be a refreshing " +
                "beverage inside for you to try.",
        )
        chatNpc(neutral, "Be careful though, as some of them can be a tinge on the ripe side...")
        chatPlayer(confused, "I must admit, I'm not totally sure what these crates have to do with charting...")
        chatNpc(
            neutral,
            "Yes, that opinion has come up before. However, according to Steve, it's an unwritten rule in this " +
                "world that alcohol is the key to solving all problems.",
        )
        chatNpc(neutral, "It's also been said that these crates add a bit of much needed danger to the whole charting effort.")
        chatPlayer(neutral, "I see...")
        mesbox(
            "Floating crates of drink can be found at sea and pried open with a crowbar. Once open, you can sample " +
                "what you find inside. However, take care, for expired alcohol can be dangerous..."
        )
    }

    private suspend fun Dialogue.currents() {
        chatPlayer(neutral, "Can you tell me about tracking currents?")
        chatNpc(
            happy,
            "Absolutely! Understanding the various currents around the seas is essential. As you sail around, " +
                "you'll likely spot many currents of potential interest.",
        )
        if (!SailingQuests.completed(access.player, CURRENT_AFFAIRS)) {
            chatPlayer(confused, "But once I spot them, how do I track them?")
            chatNpc(
                neutral,
                "Ah, for that, you'll need the right tool. Well, I suppose in this case, it's less of a tool and " +
                    "more of a friend.",
            )
            chatPlayer(confused, "What do you mean?")
            chatNpc(
                neutral,
                "It will probably make more sense if you head out and discover the art of tracking currents for " +
                    "yourself!",
            )
            chatNpc(
                neutral,
                "We had someone passing through recently who said that Arhein in Catherby was looking to track some " +
                    "currents. I'd suggest you go and speak to him.",
            )
            mesbox("You need to complete the Current Affairs quest to learn about tracking currents.")
            return
        }
        chatNpc(
            happy,
            "To track them, you'll need to make use of your good friend, the current duck! Specifically, once " +
                "you've found some currents you want to track, you'll want to let your current duck head out for a " +
                "swim.",
        )
        chatNpc(
            neutral,
            "He'll track the currents for you, so all you need to do is follow him wherever he goes. Once he's " +
                "done, just pick him up again and let him share what he discovered with you.",
        )
        chatPlayer(confused, "Is this really the standard way of doing this?")
        chatNpc(happy, "Of course! I simply can't think of any alternatives!")
        mesbox(
            "A current duck can be used to track currents. To do so, find an area of circularly expanding currents " +
                "and release your duck there. Then just follow the duck with your boat and collect it again once " +
                "it stops."
        )
    }

    private suspend fun Dialogue.moreTypesMenu(): Menu {
        val pick =
            choice4(
                "Can you tell me about checking sea depths?",
                0,
                "Can you tell me about tracking weather patterns?",
                1,
                "Let's talk about something else.",
                2,
                "Previous options...",
                3,
            )
        when (pick) {
            0 -> seaDepths()
            1 -> weather()
            2 -> {
                chatPlayer(neutral, "Let's talk about something else.")
                chatNpc(neutral, "Very well.")
                return Menu.Initial
            }
            else -> return Menu.Types
        }
        return Menu.MoreTypes
    }

    private suspend fun Dialogue.seaDepths() {
        chatPlayer(neutral, "Can you tell me about checking sea depths?")
        if (access.stat(Charting.SAILING) < SEA_DEPTHS_LEVEL) {
            chatNpc(
                neutral,
                "Ah, for that, you'll need to go diving. However, you don't want to rush it. You'll need to make " +
                    "sure you're skilled enough for that sort of thing before you... dive in.",
            )
            mesbox("You require $SEA_DEPTHS_LEVEL Sailing to learn about checking sea depths.")
            return
        }
        chatNpc(
            neutral,
            "Ah, for that, you'll need to go diving. Doing so will let you take a record of the sea depth, but it's " +
                "also great for learning more about the local underwater flora and fauna.",
        )
        chatNpc(
            neutral,
            "However, I wouldn't reccomend going it alone. Fortunately, a lot of mermaids have been popping up " +
                "recently, interested in the extra sea traffic.",
        )
        chatNpc(
            neutral,
            "I hear they will guide you for a price, and for some inexplicable reason, that price seems to be " +
                "solving a word-based puzzle for them.",
        )
        chatPlayer(confused, "A puzzle?")
        chatNpc(
            happy,
            "Indeed, so get your thinking cap on... under your diving gear of course. It's very important you " +
                "don't forget that.",
        )
        mesbox(
            "To check sea depths, you'll need to find a mermaid in the ocean, don some diving gear and then answer " +
                "her puzzle. She'll then guide you down to the bottom of the sea for you to document your findings."
        )
    }

    private suspend fun Dialogue.weather() {
        chatPlayer(neutral, "Can you tell me about tracking weather patterns?")
        if (access.stat(Charting.SAILING) < WEATHER_LEVEL) {
            chatNpc(
                neutral,
                "Well, all good captains need to have a strong understanding of the weather out at sea. However, it " +
                    "requires a fair bit of skill to do it well. I'd suggest you wait until you're more experienced.",
            )
            mesbox("You require $WEATHER_LEVEL Sailing to learn about tracking weather patterns.")
            return
        }
        chatNpc(
            happy,
            "Of course! All good captains need to have a strong understanding of the weather out at sea. However, " +
                "to do it well, you'll probably want to enlist the help of a meteorologist.",
        )
        chatPlayer(confused, "Where can I find one of those?")
        chatNpc(
            neutral,
            "Well, it's a bit of an odd one, but I've been told there's a troll who has started working as one " +
                "recently.",
        )
        chatPlayer(confused, "A troll?")
        chatNpc(
            neutral,
            "Indeed. It's a bit unusual, but who am I to judge! Anyway, apparently she's aquired a portable weather " +
                "station, a very fine piece of equipment for measuring weather data.",
        )
        chatNpc(
            neutral,
            "If you come across this troll, she'll hopefully allow you to use this weather station for yourself.",
        )
        chatPlayer(neutral, "And how is it used?")
        chatNpc(
            neutral,
            "Well, what you'll find is that the wind typically blows in large circles. What you need to do is find " +
                "the middle of this circle, or the eye as we often call it.",
        )
        chatNpc(
            neutral,
            "You can use the weather station to work out the wind direction. If you follow it for a bit, you " +
                "should be able to work out which way the circle is curving, and from that, you should be able to " +
                "find the eye.",
        )
        chatNpc(
            laugh,
            "Just remember not to keep following the wind forever, or you'll just keep going around in circles!",
        )
        chatNpc(
            neutral,
            "Anyway, once you reach the eye, you can use the weather station to take the readings you need. After " +
                "that, just make sure to return the weather station to the troll.",
        )
        mesbox(
            "To track weather patterns, you'll need to find the troll meteorologist, take her portable weather " +
                "station and use it to find the eye of a circular wind storm. Once there, you can use the weather " +
                "station to record your data."
        )
    }

    private suspend fun Dialogue.whatDoIGet() {
        chatPlayer(neutral, "What do I get from charting the sea?")
        chatNpc(happy, "Other than the thrill of exploration?")
        chatPlayer(neutral, "Yes, other than that.")
        chatNpc(
            neutral,
            "Well, the more you know about the sea, the more you'll be able to take advantage of it. Specifically, " +
                "learning about the seas will offer the discerning captain a shortcut or two.",
        )
        chatNpc(
            neutral,
            "And for the less discerning captain, I have a stock of alcohol I'd be willing to part with for up to " +
                "date charting information, along with some coins of course.",
        )
        chatNpc(laugh, "My observational skills are not what they used to be after all!")
        mesbox("You get the distinct impression you were just winked at by a blindfolded eye.")
        chatNpc(
            neutral,
            "Finally, in return for charting information, I can offer some training that will help you improve " +
                "your sailing abilities. Just let me know any time you completely chart an ocean.",
        )
    }

    private suspend fun Dialogue.rewardsMenu(): Menu {
        val pick =
            choice4(
                "Can you offer me some training?",
                0,
                "Can you tell me about these shortcuts?",
                1,
                "Can you tell me about these drinks?",
                2,
                "Let's talk about something else.",
                3,
            )
        return when (pick) {
            0 -> {
                training()
                Menu.End
            }
            1 -> {
                chatPlayer(neutral, "Can you tell me about these shortcuts?")
                chatNpc(
                    happy,
                    "Absolutely! As you become more familiar with the sea, you will likely start to notice rapid " +
                        "flowing waters where you hadn't before.",
                )
                chatNpc(
                    neutral,
                    "Assuming you have a strong enough helm on your boat, sailing over them should give you a " +
                        "noticable speed boost!",
                )
                Menu.Rewards
            }
            2 -> {
                chatPlayer(neutral, "Can you tell me about these drinks?")
                chatNpc(
                    happy,
                    "Of course! There's the kraken ink stout, the perildance bitter, the trawler's trust, and of " +
                        "course, the horizon's lure! Which do you want to hear more about?",
                )
                Menu.Drinks
            }
            else -> {
                chatPlayer(neutral, "Let's talk about something else.")
                chatNpc(neutral, "Very well.")
                Menu.Initial
            }
        }
    }

    /* Training */

    private suspend fun ProtectedAccess.training(npc: Npc) {
        startDialogue(npc) { training() }
    }

    /** The transcript's training branch, from the menu or from Get-training. */
    private suspend fun Dialogue.training() {
        chatPlayer(neutral, "Can you offer me some training?")
        mesbox("Charles takes your charts and shows them to his parrot.")
        val claim = with(Charting) { access.claimable() }
        if (!claim.owed) {
            chatNpc(
                neutral,
                "Sorry, but it doesn't look like you have anything in here that I don't already know.",
            )
            mesbox("The parrot glares at you.")
            return
        }
        chatNpc(happy, "Yes, it looks like I can...")
        if (claim.xp == 0) {
            chatNpc(
                neutral,
                "Oh, on second thoughts, it doesn't look like you have anything in here that I don't already know.",
            )
            return
        }
        access.fadeOverlay(0, 255, 0, 0, FADE_CYCLES)
        with(Charting) { access.payTraining(claim) }
        delay(FADE_BACK_TICKS)
        access.fadeOverlay(0, 0, 0, 255, FADE_CYCLES)
        access.closeFadeOverlay()
        mesbox(LECTURES.random())
    }

    /* Drinks */

    private class Drink(
        val obj: String,
        val name: String,
        val pitch: List<String>,
        val effect: String,
        val requirement: String,
        val unlocked: (ProtectedAccess) -> Boolean,
    )

    private suspend fun Dialogue.drinksMenu(): Menu {
        val pick =
            choice5(
                "Kraken ink stout.",
                0,
                "Perildance bitter.",
                1,
                "Trawler's trust.",
                2,
                "Horizon's lure.",
                3,
                "Actually, let's talk about something else.",
                4,
            )
        if (pick == 4) {
            chatPlayer(neutral, "Actually, let's talk about something else.")
            return Menu.Initial
        }
        val drink = DRINKS[pick]
        chatPlayer(neutral, drink.name.replaceFirstChar { it.uppercase() } + ".")
        for (line in drink.pitch) {
            chatNpc(neutral, line)
        }
        mesbox(drink.effect)
        if (!drink.unlocked(access)) {
            chatNpc(neutral, "While I'd love to sell you some, I'm afraid you need to do some more charting first.")
            mesbox(drink.requirement)
            chatNpc(neutral, "Would you like me to tell you about a different drink?")
            return Menu.Drinks
        }
        chatNpc(
            happy,
            "Anyway, I'm pleased to say that you've done enough charting for me to sell you some! Would you like to " +
                "buy a glass to sample it? Or do you want enough to fill a keg?",
        )
        val count =
            choice3("A glass (1).", 1, "A keg full (25).", KEG, "None (0).", 0, title = "How much ${drink.name} would you like to buy?")
        if (count == 0) {
            return passed()
        }
        val price = count * DRINK_PRICE
        val yes = choice2("Yes.", true, "No.", false, title = "Buy $count x ${drink.name} for ${"%,d".format(price)} coins?")
        if (!yes) {
            return passed()
        }
        val obj = if (count == 1) drink.obj else DRINK_CERTS.getValue(drink.obj)
        val inv = access.inv
        val room =
            if (count == 1) {
                inv.freeSpace() > 0 || inv.count(COINS) == price
            } else {
                (obj in inv && inv.count(obj) <= Int.MAX_VALUE - count) || inv.freeSpace() > 0 || inv.count(COINS) == price
            }
        if (inv.count(COINS) < price || !room) {
            chatNpc(
                neutral,
                "Even I can see you don't have space to hold that, and just to be completely clear, I am totally blind!",
            )
            return Menu.End
        }
        val tx =
            access.invDel(inv, COINS, price)
        if (tx.failure) {
            return Menu.End
        }
        val added = access.invAdd(inv, obj, count)
        if (added.failure) {
            access.invAdd(inv, COINS, price)
            chatNpc(
                neutral,
                "Even I can see you don't have space to hold that, and just to be completely clear, I am totally blind!",
            )
            return Menu.End
        }
        mesbox("Charles sells you $count x ${drink.name}.")
        chatNpc(happy, "There you go! Enjoy! Now, are you interested in any other drinks?")
        return Menu.Drinks
    }

    private suspend fun Dialogue.passed(): Menu {
        chatPlayer(neutral, "Actually, I'll pass.")
        chatNpc(neutral, "Very well. Would you like me to tell you about a different drink?")
        return Menu.Drinks
    }

    private companion object {
        val CHARLES =
            listOf("npc.sailing_charting_tutor", "npc.sailing_charting_tutor_1op", "npc.sailing_charting_tutor_2op")
        const val TRAINING_FORM = "npc.sailing_charting_tutor_2op"
        const val SPYGLASS = "obj.sailing_charting_spyglass"
        const val COINS = "obj.coins"
        const val PRYING_TIMES = "quest_pryingtimes"
        const val CURRENT_AFFAIRS = "quest_currentaffairs"
        const val SEA_DEPTHS_LEVEL = 38
        const val WEATHER_LEVEL = 57
        const val FADE_CYCLES = 50
        const val FADE_BACK_TICKS = 2
        const val DRINK_PRICE = 300
        const val KEG = 25

        val LECTURES =
            listOf(
                "Charles gives a long-winded lecture on luffing.",
                "Charles deep dives into the known history of mermaids.",
                "Charles gives a refresher on the safe consumption of alcohol (through mouthfuls of grog).",
                "Charles stops you in your tracks with his heavy analysis of anchor usage.",
                "Charles tells you a tall tale about mast management.",
                "Charles spots you through some spyglass handling training.",
                "Charles builds your confidence with a well constructed lesson on ship repairs.",
                "Charles goes round in circles explaining basic meteorological concepts.",
            )

        fun ocean(key: String): ChartingSea? = Charting.seas.values.firstOrNull { it.key == key }

        fun seas(access: ProtectedAccess, key: String): Int =
            ocean(key)?.let { Charting.completeSeas(access.player, it) } ?: 0

        val DRINKS =
            listOf(
                Drink(
                    "obj.kraken_ink_stout",
                    "kraken ink stout",
                    listOf(
                        "Well, kraken ink stout is the perfect drink if you consider yourself a bit of a magical " +
                            "sailor as it's said to improve both your sailing and magical abilities.",
                        "Many claim that it also increases the likelihood of encountering interesting things while " +
                            "out at sea. I'm not sure how a drink does that, but the world works in strange ways.",
                    ),
                    "Having a keg of kraken ink stout on your boat will improve the chance of random encounters " +
                        "spawning at sea by 4%.",
                    "Buying kraken ink stout requires the following:<br>Completely chart five seas in the Ardent " +
                        "Ocean.<br>Completely chart five seas in the Unquiet Ocean.",
                ) {
                    seas(it, "ardent_ocean") >= 5 && seas(it, "unquiet_ocean") >= 5
                },
                Drink(
                    "obj.perildance_bitter",
                    "perildance bitter",
                    listOf(
                        "Ah, they say perildance bitter is the best drink you'll find for a sailor who likes to get " +
                            "themselves into a fight or two. It will supposedly improve your strength, along with " +
                            "your sailing and ranging abilities.",
                        "But that's not all, for plenty of sailors also claim that a bit of perildance bitter has " +
                            "helped them out of a tight spot by improving their ability to man their boat cannons.",
                    ),
                    "Having a keg of perildance bitter on your boat will increase the max hit of your cannons by one.",
                    "Buying perildance bitter requires the following:<br>Completely chart eight seas in the Western " +
                        "Ocean.<br>Completely chart five seas in the Shrouded Ocean.",
                ) {
                    seas(it, "western_ocean") >= 8 && seas(it, "shrouded_ocean") >= 5
                },
                Drink(
                    "obj.trawlers_trust",
                    "trawler's trust",
                    listOf(
                        "Well, as the name suggests, trawler's trust is the drink you want if you're planning to head " +
                            "out trawling. It's said to improve both your sailing and fishing abilities.",
                        "I've been told before that drinking it also helps you catch more fish when out deep sea " +
                            "trawling.",
                    ),
                    "Having a keg of trawler's trust on your boat will give a 5% chance to catch an extra fish whilst " +
                        "deep sea trawling.",
                    "Buying trawler's trust requires the following:<br>Completely chart 50 seas across all oceans.",
                ) {
                    Charting.completeSeas(it.player) >= 50
                },
                Drink(
                    "obj.horizons_lure",
                    "horizon's lure",
                    listOf(
                        "Ah, the old classic. In many ways, there's nothing too fancy about horizon's lure. It's quite " +
                            "simply the perfect drink when all you care about is sailing.",
                        "Not only is it said to make you a better sailor, but it apparently also helps you improve " +
                            "your sailing abilities faster.",
                    ),
                    "Having a keg of horizon's lure on your boat will give a 2.5% boost to all Sailing experience " +
                        "gained.",
                    "Buying horizon's lure requires the following:<br>Completely chart 70 seas across all oceans.",
                ) {
                    Charting.completeSeas(it.player) >= 70
                },
            )
    }
}

private val DRINK_CERTS: Map<String, String> =
    mapOf(
        "obj.kraken_ink_stout" to "obj.cert_kraken_ink_stout",
        "obj.perildance_bitter" to "obj.cert_perildance_bitter",
        "obj.trawlers_trust" to "obj.cert_trawlers_trust",
        "obj.horizons_lure" to "obj.cert_horizons_lure",
    )
