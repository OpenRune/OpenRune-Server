package org.rsmod.content.minigames.stealingvaluables

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.stat.stat
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.table.StealingValuablesHouseRow
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The street urchins near the houses, who know which owner is out. */
// TODO(content): giving Oli a stew.
class LookoutScript
@Inject
constructor(private val houses: Houses, private val cycle: HouseCycle) : PluginScript() {
    override fun ScriptContext.startup() {
        lookout("npc.varlamore_thieving_house_urchin_a") { fromRufus }
        lookout("npc.varlamore_thieving_house_urchin_b") { fromAva }
        lookout("npc.varlamore_thieving_house_urchin_c") { fromLucia }
        lookout("npc.varlamore_thieving_house_urchin_d") { fromOli }
        onPlayerSoftTimer(DIRECTIONS_TIMER) { stopPointingUpClose(player) }
    }

    private fun ScriptContext.lookout(npc: String, wayTo: StealingValuablesHouseRow.() -> String) {
        onOpNpc1(npc) { startDialogue(it.npc) { talk(wayTo) } }
        onOpNpc3(npc) {
            if (stat(THIEVING) < REQUIRED_LEVEL) {
                mesbox(LEVEL_MESSAGE)
            } else {
                startDialogue(it.npc) { tellAboutHouses(wayTo) }
            }
        }
    }

    private suspend fun Dialogue.talk(wayTo: StealingValuablesHouseRow.() -> String) {
        if (!player.metLookouts) {
            introduceCrew(wayTo)
            return
        }
        if (player.metOriana) {
            chatPlayer(neutral, "Hello there.")
            chatNpc(quiz, "Hello. A fine day for stealing, wouldn't you say?")
            chatPlayer(
                neutral,
                "I suppose so, just as long as you're not planning to steal from me.",
            )
        } else {
            chatNpc(quiz, "Hello. Have you met our crew leader yet?")
            chatPlayer(neutral, "I don't think I have...")
            chatNpc(neutral, "Go chat to them! They should be near the bank... naturally.")
            chatPlayer(neutral, "I'll head over there soon.")
            chatNpc(happy, "Happy thieving, stranger.")
        }
        val asks =
            menu(
                "I could do with some information on houses." to true,
                "I'd better get going." to false,
            )
        if (!asks) {
            chatPlayer(neutral, "I'd better get going.")
            return
        }
        chatPlayer(neutral, "I could do with some information on houses.")
        tellAboutHouses(wayTo)
    }

    private suspend fun Dialogue.introduceCrew(wayTo: StealingValuablesHouseRow.() -> String) {
        chatPlayer(quiz, "What are you doing out here on your own?")
        chatNpc(
            neutral,
            "I'm not alone! Me and my mates run these streets. You'd better watch your pockets, " +
                "stranger.",
        )
        chatPlayer(quiz, "What do you mean you run the streets?")
        chatNpc(quiz, "You see those fancy houses?")
        chatPlayer(confused, "I think so?")
        chatNpc(
            neutral,
            "We keep a lookout to see when the owners leave and come back. Once they're out, we " +
                "can break in and steal all their stuff!",
        )
        chatPlayer(quiz, "That sounds risky don't you think? There are guards everywhere.")
        chatNpc(neutral, "No one suspects us street urchins. Hidden in plain sight, as they say.")
        chatNpc(neutral, "I can give you some info on which houses are free if you like...")
        player.metLookouts = true
        if (menu("Sounds good." to true, "I'm alright for now." to false)) {
            chatPlayer(neutral, "Sounds good.")
            tellAboutHouses(wayTo)
        } else {
            chatPlayer(neutral, "I'm alright for now.")
            chatNpc(neutral, "Suit yourself.")
        }
    }

    // UNVERIFIED: the expressions without a key, with an owner coming back and for gladiators.
    private suspend fun Dialogue.tellAboutHouses(wayTo: StealingValuablesHouseRow.() -> String) {
        if (HOUSE_KEY !in player.inv) {
            chatNpc(
                angry,
                "You don't have any house keys, do you? You won't find yourself getting very far " +
                    "without any. Maybe come back later?",
            )
            return
        }
        if (player.lastCheckedHouse != cycle.house.number) player.lastCheckedHouse = 0
        if (cycle.phase == HousePhase.OwnerReturning) {
            if (player.canAffordTip) sayOwnerReturns() else refuse()
            return
        }
        if (player.lastCheckedHouse != 0) {
            val house = cycle.house
            chatNpc(
                angry,
                "Already forgotten? Head over to <col=990000>${house.owner.name}'s</col> house.",
            )
            offerDirections(house, wayTo)
            return
        }
        if (!payForTip()) return
        val house = cycle.house
        when (cycle.phase) {
            HousePhase.Occupied ->
                chatNpc(
                    happy,
                    "I hear that <col=990000>${house.owner.name}</col> might be leaving " +
                        "${house.possessive} house soon.",
                )
            else ->
                chatNpc(
                    happy,
                    "Looks like <col=990000>${house.owner.name}</col> isn't home right now. Go " +
                        "quickly!",
                )
        }
        offerDirections(house, wayTo)
    }

    private suspend fun Dialogue.sayOwnerReturns() {
        val house = cycle.house
        chatNpc(
            neutral,
            "Looks like <col=990000>${house.owner.name}</col> is returning to " +
                "${house.possessive} house. You'll have to wait a moment until we get word of " +
                "the next house.",
        )
    }

    private suspend fun Dialogue.payForTip(): Boolean {
        val title = player.gloryTitle
        val free = player.getsFreeTip
        if (title != null) {
            chatNpc(
                happy,
                "Wow! You're that $title from the Colosseum. I'll give you any information you " +
                    "need.",
            )
        } else if (free) {
            chatNpc(
                neutral,
                "You're new around here. Normally I'd charge $TIP_PRICE valuables for " +
                    "information, but I'm feeling generous.",
            )
        } else if (!player.canAffordTip) {
            refuse()
            return false
        } else if (!player.alwaysPaysForTips && !agreeToPay()) {
            chatPlayer(neutral, "I'll pass for now.")
            chatNpc(neutral, "Suit yourself.")
            return false
        }
        if (cycle.phase == HousePhase.OwnerReturning) {
            sayOwnerReturns()
            return false
        }
        if (!free && !access.invDel(player.inv, VALUABLE, TIP_PRICE).success) return false
        player.usedFreeTip = true
        player.lastCheckedHouse = cycle.house.number
        return true
    }

    private val Player.getsFreeTip: Boolean
        get() = gloryTitle != null || !usedFreeTip

    private val Player.canAffordTip: Boolean
        get() = getsFreeTip || inv.count(VALUABLE) >= TIP_PRICE

    private suspend fun Dialogue.refuse() {
        chatNpc(angry, "You don't have any valuables worth my time. Come back when you do!")
        chatPlayer(quiz, "Where do I get them from?")
        chatNpc(
            neutral,
            "Robbing those houses of course! Now beat it! I'm trying to lay low.",
        )
    }

    private suspend fun Dialogue.agreeToPay(): Boolean {
        val answer =
            menu(
                "Yes." to Payment.Once,
                "Yes, don't ask me again." to Payment.Always,
                "No." to Payment.Never,
                title = "Pay $TIP_PRICE valuables for information?",
            )
        if (answer == Payment.Always) player.alwaysPaysForTips = true
        return answer != Payment.Never
    }

    private suspend fun Dialogue.offerDirections(
        house: StealingValuablesHouseRow,
        wayTo: StealingValuablesHouseRow.() -> String,
    ) {
        chatNpc(quiz, "Do you want me to point you in the right direction?")
        if (!menu("Yes please." to true, "I'll find my own way." to false)) {
            chatPlayer(neutral, "I'll find my own way.")
            return
        }
        chatPlayer(neutral, "Yes please.")
        player.pointAt(house.outside, height = HOUSE_ARROW_HEIGHT)
        player.softTimer(DIRECTIONS_TIMER, 1)
        val possessive = house.possessive.replaceFirstChar(Char::uppercase)
        chatNpcNoAnim("$possessive house is <col=990000>${house.wayTo()}</col> of here.")
    }

    private fun stopPointingUpClose(player: Player) {
        val house = houses.all.firstOrNull { it.number == player.lastCheckedHouse }
        if (house != null && house.outside.chebyshevDistance(player.coords) > ARROW_RANGE) return
        player.clearSoftTimer(DIRECTIONS_TIMER)
        player.stopPointing()
    }

    private enum class Payment {
        Once,
        Always,
        Never,
    }

    private companion object {
        const val TIP_PRICE = 15
        const val HOUSE_ARROW_HEIGHT = 100
        const val ARROW_RANGE = 5
    }
}
