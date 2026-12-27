package org.rsmod.content.areas.city.karamja.npcs

import org.rsmod.api.invtx.invTakeFee
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Hajedy's and Vigroy's carts between Brimhaven and Shilo Village. */
class ShiloVillageCarts : PluginScript() {
    override fun ScriptContext.startup() {
        for (cart in listOf(HAJEDY, VIGROY)) {
            onOpNpc1(cart.driver) { startDialogue(it.npc) { offerRide(cart) } }
            onOpNpc3(cart.driver) { payFare(cart) }
            onOpLoc2(cart.loc) {
                arriveDelay()
                startDialogue { offerRide(cart) }
            }
            onOpLoc3(cart.loc) { payFare(cart) }
        }
    }

    private suspend fun ProtectedAccess.payFare(cart: Cart) {
        if (!QuestRequirements.hasCompleted(player, SHILO_VILLAGE)) {
            startDialogue { closed(cart) }
            return
        }
        if (!player.ridesFree) {
            if (!player.invTakeFee(MAX_FARE)) {
                startDialogue { cannotAfford(cart) }
                return
            }
            spam("You pay $MAX_FARE coins to ${cart.driverName}.")
        }
        ride(cart)
        spam(TIRED)
        fadeIn()
    }

    /** UNVERIFIED: the drivers' own dialogue comes from the wiki, only the paid ride was recorded. */
    private suspend fun Dialogue.offerRide(cart: Cart) {
        if (!QuestRequirements.hasCompleted(player, SHILO_VILLAGE)) {
            closed(cart)
            return
        }
        val fare = if (player.ridesFree) 0 else fare(player.inv.count("obj.coins"))
        val price = if (fare == 0) "For you, it's free." else "It will cost $fare coins. Is that okay?"
        driver(cart, "I am offering a cart ride to ${cart.town}, if you're interested. $price")
        val accept = "Yes please, I'd like to go to ${cart.town}."
        if (!choice2(accept, true, "No thanks.", false)) {
            chatPlayer(neutral, "No thanks.")
            driver(cart, "Okay, Bwana, let me know if you change your mind.")
            return
        }
        chatPlayer(happy, accept)
        if (fare > 0 && !player.invTakeFee(fare)) {
            cannotAfford(cart)
            return
        }
        val journey =
            "You hop into the cart and the driver urges the horses on. You take a taxing journey " +
                "through the jungle to ${cart.town}."
        mesboxNp(journey)
        access.ride(cart)
        access.fadeIn()
        mesbox("$journey $TIRED")
    }

    private suspend fun Dialogue.closed(cart: Cart) {
        driver(cart, cart.closedLine)
    }

    private suspend fun Dialogue.cannotAfford(cart: Cart) {
        driver(
            cart,
            "Sorry, but it looks as if you don't have enough money. Come and see me when you have " +
                "enough for the ride.",
        )
    }

    private suspend fun Dialogue.driver(cart: Cart, text: String) {
        chatNpcSpecific(cart.driverName, cart.driver, neutral, text)
    }

    private suspend fun ProtectedAccess.ride(cart: Cart) {
        fadeOverlay(0, 255, 0, 0, FADE_CYCLES)
        delay(RIDE_TICKS)
        telejump(cart.landing)
        delay(RIDE_TICKS)
    }

    private fun ProtectedAccess.fadeIn() {
        fadeOverlay(0, 0, 0, 255, FADE_CYCLES)
        closeFadeOverlay(RIDE_TICKS)
    }

    private fun fare(coins: Int): Int = (coins / FARE_DIVISOR).coerceIn(MIN_FARE, MAX_FARE)

    private class Cart(
        val driver: String,
        val driverName: String,
        val loc: String,
        val town: String,
        val landing: CoordGrid,
        val closedLine: String,
    )

    private companion object {
        const val SHILO_VILLAGE = "quest_shilovillage"
        const val TIRED =
            "You feel tired from the journey, but at least you didn't have to walk all that distance."

        const val MIN_FARE = 10
        const val MAX_FARE = 200
        const val FARE_DIVISOR = 20
        const val RIDE_TICKS = 2
        const val FADE_CYCLES = 50

        val Player.ridesFree by boolVarBit("varbit.karamja_diary_elite_complete")

        val HAJEDY =
            Cart(
                driver = "npc.brimhavencartdriver",
                driverName = "Hajedy",
                loc = "loc.brimhavencart",
                town = "Shilo Village",
                landing = CoordGrid(2834, 2951, 0),
                closedLine =
                    "We used to run cart trips down to Shilo Village in south Karamja. Since the " +
                        "troubles we had we've had to stop them though, too many people got killed.",
            )

        /** UNVERIFIED: nobody was recorded riding back; the landing is Shortest Path's. */
        val VIGROY =
            Cart(
                driver = "npc.shilocartdriver",
                driverName = "Vigroy",
                loc = "loc.shilocart",
                town = "Brimhaven",
                landing = CoordGrid(2776, 3214, 0),
                closedLine =
                    "Sorry, I'm busy. I've got to get out of here! This place is swarming with " +
                        "zombies.",
            )
    }
}
