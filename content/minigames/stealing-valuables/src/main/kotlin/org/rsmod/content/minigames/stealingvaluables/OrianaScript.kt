package org.rsmod.content.minigames.stealingvaluables

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.config.Constants
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class OrianaScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.varlamore_dodgy_character") { startDialogue(it.npc) { introduce() } }
        onOpNpc1(ORIANA) { startDialogue(it.npc) { talk() } }
        onOpNpc4(ORIANA) { startDialogue(it.npc) { tradeIn() } }
        onOpNpcU(ORIANA) {
            if (it.objType.gameval == VALUABLE) {
                startDialogue(it.npc) { tradeIn() }
            } else {
                mes(Constants.dm_default)
            }
        }
    }

    private suspend fun Dialogue.introduce() {
        chatNpc(neutral, "Hello.")
        chatPlayer(quiz, "You look a bit shady, if I do say so myself.")
        chatNpc(happy, "Well, that's the nicest thing anyone has ever said to me!")
        player.metOriana = true
        chatNpc(happy, "The name's Oriana. Nice to meet ya!")
        mesbox(
            "Oriana shakes your hand with a strong and aggressive grip. She also tries to get " +
                "inside your pockets..."
        )
        chatPlayer(angry, "Hey, I saw that!")
        chatNpc(happy, "Sorry... Force of 'abit.")
        chatPlayer(quiz, "Right... Well, I'm ${player.displayName}. What is it you do around here?")
        chatNpc(happy, "Well, I'm the best thief to ever live, ain't I.")
        chatNpc(
            happy,
            "This place is filled to the brim with wealthy folk with lots of pricey stuff. It's " +
                "all prime for the takin'.",
        )
        chatNpc(quiz, "Now what can I do for you?")
        topics()
    }

    // UNVERIFIED: the expressions from here on, up to the trade-in.
    private suspend fun Dialogue.talk() {
        if (!player.agreedOnPrice && VALUABLE in player.inv) {
            haggle()
            return
        }
        chatNpc(happy, "How's it going, ${player.displayName}?")
        topics()
    }

    private suspend fun Dialogue.topics() {
        val options = buildList {
            if (HOUSE_KEY in player.inv) add("Do you know what these keys are for?" to Topic.Keys)
            add("Can you tell me more about these rich folk?" to Topic.RichFolk)
            add("Do you work alone?" to Topic.Crew)
            add("What's your story?" to Topic.Story)
            add("I'd better get going." to Topic.Leave)
        }
        when (menu(options)) {
            Topic.Keys -> explainKeys()
            Topic.RichFolk -> {
                chatPlayer(quiz, "Can you tell me more about these rich folk?")
                chatNpc(
                    happy,
                    "Yes I can. Some 'ave got houses full of loot, while others spend their days " +
                        "at the bazaar. What do you want to know?",
                )
                if (!describeRichFolk()) return
            }
            Topic.Crew -> describeCrew()
            Topic.Story -> tellStory()
            Topic.Leave -> {
                leave()
                return
            }
        }
        topics()
    }

    private suspend fun Dialogue.leave() {
        chatPlayer(neutral, "I'd better get going.")
        chatNpc(happy, "See you later.")
    }

    private suspend fun Dialogue.explainKeys() {
        chatPlayer(quiz, "Do you know what these keys are for?")
        chatNpc(neutral, "Let me take a look.")
        objbox(HOUSE_KEY, "You show Oriana the keys.")
        chatNpc(happy, "Those are keys to the houses round 'ere.")
        chatPlayer(quiz, "Oh, so I can just waltz right in?")
        chatNpc(
            happy,
            "Essentially yes! Though the keys you showed me look a bit old. I'd try to find as " +
                "many as you can just in case they break.",
        )
    }

    private suspend fun Dialogue.describeRichFolk(): Boolean {
        val subject =
            menu(
                "Tell me about the houses." to RichFolk.Houses,
                "Tell me about the bazaar." to RichFolk.Bazaar,
                "I'd better get going." to RichFolk.Leave,
            )
        when (subject) {
            RichFolk.Houses -> describeHouses()
            RichFolk.Bazaar -> describeBazaar()
            RichFolk.Leave -> leave()
        }
        return subject != RichFolk.Leave
    }

    private suspend fun Dialogue.describeHouses() {
        chatPlayer(neutral, "Tell me about the houses.")
        chatNpc(
            happy,
            "Some of them round here are filled with loot for sure. They've got so many bits and " +
                "bobs, trinkets and doodads, that they 'ardly ever notice they've been robbed.",
        )
        chatPlayer(quiz, "You rob them?")
        chatNpc(happy, "Oh yes.")
        chatPlayer(quiz, "How do you manage that?")
        chatNpc(
            neutral,
            "First we get keys for these houses, which are always conveniently under the doormat.",
        )
        chatPlayer(quiz, "Are you serious? It's that easy?")
        chatNpc(laugh, "Ha... No. I was just pulling your leg.")
        chatNpc(neutral, "You'll 'ave to steal the house keys from the citizens.")
        chatNpc(
            neutral,
            "All these wealthy folk buy and sell property like it's nothing, so they 'ave plenty " +
                "of spare keys to go round.",
        )
        chatPlayer(quiz, "So how do you steal them?")
        chatNpc(
            neutral,
            "We pick their pockets of course. I 'ave some of my crew in the bazaar. If you fancy " +
                "gettin' involved, they might help you out every now and then.",
        )
        chatNpc(
            neutral,
            "Once you 'ave a key, you can break into a house. Not any ol' house though. It must " +
                "be one that's ready to be robbed.",
        )
        chatNpc(
            neutral,
            "The street urchins that roam the streets keep tabs on which houses are vulnerable.",
        )
        chatNpc(
            neutral,
            "Once you know a house is vulnerable, wait for the owner to leave. Then just simply " +
                "use your key to get in and steal to your heart's content!",
        )
        chatNpc(angry, "But whatever you do, dont get caught!")
        chatPlayer(
            quiz,
            "So... steal keys, use keys on the houses that are ready to be robbed, make buckets " +
                "of cash and don't be caught?",
        )
        chatNpc(happy, "That's it!")
        chatNpc(
            neutral,
            "If you're not sure where to begin, chat to the urchins in my crew posted round the " +
                "houses. They'll help you find the next one to plunder.",
        )
        chatNpc(neutral, "Though it might come at a price.")
    }

    private suspend fun Dialogue.describeBazaar() {
        chatPlayer(neutral, "Tell me about the bazaar.")
        chatNpc(
            happy,
            "Some of the wealthiest citizens in Varlamore shop in the bazaar and nearby. A " +
                "perfect place to pick some pockets!",
        )
        chatPlayer(quiz, "Surely it's not so easy though?")
        chatNpc(
            neutral,
            "You'd be right about that. If it were easy to steal from 'em, they wouldn't be so " +
                "rich, would they?",
        )
        chatPlayer(quiz, "Sounds like you might have some tips?")
        chatNpc(
            neutral,
            "Some of the street urchins in my crew hang around in the bazaar and on the " +
                "outskirts. They might be able to provide some sort of distraction.",
        )
        chatPlayer(quiz, "They do it just out of the goodness of their heart?")
        chatNpc(laugh, "You're funny, ${player.displayName}.")
        chatNpc(neutral, "They get a cut in all the wealth we make.")
        chatPlayer(quiz, "Can I get a cut?")
        chatNpc(angry, "Cheeky! You're lucky I don't steal from you right now!")
    }

    private suspend fun Dialogue.describeCrew() {
        chatPlayer(quiz, "Do you work alone?")
        chatNpc(
            happy,
            "Nah! I 'ave a network of spies and pickpockets that roam the city. You might've " +
                "seen 'em?",
        )
        chatPlayer(confused, "Seen them? Not sure I have.")
        chatNpc(
            happy,
            "Hidden in plain sight. Perfect! Well it's all the street urchins of course. You can " +
                "tell if they are part of my crew by the purple sash around their waist.",
        )
        chatNpc(
            sad,
            "Most of them lost their parents to the Colosseum, hoping to get glory for their " +
                "family. The Colosseum 'owever, had other plans...",
        )
        chatPlayer(sad, "That's awful.")
        chatNpc(
            sad,
            "It really is. They had nowhere to go and no food to eat, so I offered them a home, " +
                "food, and all the gold they would ever need to 'ave a good life.",
        )
        chatNpc(happy, "No one suspects them, which makes them perfect spies.")
        chatPlayer(quiz, "Can they help me in anyway?")
        chatNpc(
            happy,
            "Yes they can! Some in the residential area will point out houses free to rob, and " +
                "some will be in and around the bazaar, distracting the wealthy citizens.",
        )
        chatPlayer(happy, "Well that's handy.")
        chatNpc(
            angry,
            "It sure is, but give them any trouble, and I'll throw you in the Colosseum myself.",
        )
        chatPlayer(worried, "Understood.")
    }

    private suspend fun Dialogue.tellStory() {
        chatPlayer(quiz, "What's your story?")
        chatNpc(neutral, "Not much to tell really.")
        chatNpc(
            sad,
            "I was an orphan, much like these street urchins you see around the city. I spent my " +
                "days running around scrounging for food and struggling to find somewhere to " +
                "sleep.",
        )
        chatNpc(
            neutral,
            "Eventually, I turned to a life of crime and thievery. Turns out I'm quite good at it.",
        )
        chatNpc(
            neutral,
            "I took refuge in a small spot in the north east of the city. Out of sight, out of " +
                "mind.",
        )
        chatNpc(
            angry,
            "There I met with other orphans just like me. We all wanted payback. Payback on the " +
                "city for forgetting about us.",
        )
        chatPlayer(
            neutral,
            "I'm sure there are better places for you and your crew to find refuge outside of " +
                "the city. Even outside of Varlamore.",
        )
        chatNpc(
            neutral,
            "That may be the case, ${player.displayName}, but I can't in good conscience leave " +
                "any of the folk here who are struggling. I swore to help anyone in need.",
        )
        chatNpc(
            angry,
            "While the Colosseum still stands, family greed for glory will cost people. Some " +
                "just their livelihoods, others their lives!",
        )
        chatPlayer(quiz, "So you really want to make a difference?")
        chatNpc(laugh, "Well don't get me wrong, I still want to get filthy stinking rich as well!")
        chatPlayer(happy, "Don't we all...")
    }

    private suspend fun Dialogue.haggle() {
        chatNpc(quiz, "Managed to steal anything yet?")
        chatPlayer(
            happy,
            "I have actually! I've found these valuables from some of the houses.",
        )
        chatNpc(
            happy,
            "Want some coin for those? I'll give you a good deal... One coin a piece.",
        )
        chatPlayer(angry, "One measly coin? That hardly seems worth it.")
        chatNpc(
            neutral,
            "The thing is, you won't be able to sell those yourself, making them worthless. " +
                "Still, how 'bout five coins a piece?",
        )
        chatPlayer(angry, "200!")
        chatNpc(shocked, "That's crazy! Ever 'eard of inflation. It affects us thieves too...")
        chatNpc(neutral, "30 coins. No higher.")
        chatPlayer(angry, "100!")
        val title = player.gloryTitle
        if (title == null) {
            chatNpc(neutral, "$PRICE coins is my final offer.")
        } else {
            chatNpc(
                neutral,
                "$GLORY_PRICE coins is my final offer. I've even throw in a little extra as you " +
                    "seem to be the talk of the town, $title.",
            )
        }
        player.agreedOnPrice = true
        chatPlayer(neutral, "I suppose that's better than nothing.")
        chatNpc(quiz, "Good. Do you want to trade them in now?")
        if (menu("Sure thing." to true, "Not at the moment." to false)) {
            chatPlayer(happy, "Sure thing.")
            tradeIn()
        } else {
            chatPlayer(neutral, "Not at the moment.")
            chatNpc(neutral, "Suit yourself. What to chat 'bout something else?")
            topics()
        }
    }

    private suspend fun Dialogue.tradeIn() {
        val carried = player.inv.count(VALUABLE)
        if (carried == 0) {
            chatNpc(neutral, "You don't seem to anything to trade in to me.")
            doubleobjbox(
                COINS,
                VALUABLE,
                "You need some <col=990000>valuables</col> from nearby houses to trade in.",
            )
            return
        }
        val requested =
            access.countDialog(
                "How many valuables would you like to hand in? <col=990000>(0 - " +
                    "${carried.formatAmount})"
            )
        val price = if (player.gloryTitle == null) PRICE else GLORY_PRICE
        val sold = player.sellValuables(requested, price)
        if (sold == null) {
            access.mes("You don't have enough inventory space.")
            return
        }
        if (sold == 0) return
        doubleobjbox(
            COINS,
            VALUABLE,
            "You hand in <col=990000>${sold.formatAmount}</col> valuable items for " +
                "<col=990000>${(sold * price).formatAmount}</col> coins.",
        )
        chatNpc(happy, "There ya go! Don't spend it all at once.")
    }

    private enum class Topic {
        Keys,
        RichFolk,
        Crew,
        Story,
        Leave,
    }

    private enum class RichFolk {
        Houses,
        Bazaar,
        Leave,
    }

    companion object {
        const val ORIANA = "npc.varlamore_dodgy_character_met"
        const val COINS = "obj.coins"
        const val PRICE = 55
        const val GLORY_PRICE = 65
    }
}

/** How many were sold, at most as many as there is room for coins, or null without a free slot. */
fun Player.sellValuables(requested: Int, price: Int): Int? {
    val room = (Int.MAX_VALUE - inv.count(OrianaScript.COINS)) / price
    val selling = minOf(requested, inv.count(VALUABLE), room)
    if (selling == 0) return 0
    val sale =
        invTransaction(inv) {
            val pockets = select(inv)
            delete(pockets, VALUABLE.asRSCM(RSCMType.OBJ), selling)
            add(pockets, OrianaScript.COINS.asRSCM(RSCMType.OBJ), selling * price)
        }
    return selling.takeIf { sale.success }
}
