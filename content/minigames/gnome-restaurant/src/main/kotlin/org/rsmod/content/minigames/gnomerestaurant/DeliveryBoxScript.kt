package org.rsmod.content.minigames.gnomerestaurant

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerTimer
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The delivery box shows the current order, and the clock of the order runs down. */
class DeliveryBoxScript @Inject constructor(private val deliveries: Deliveries) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(DELIVERY_BOX) { check() }
        onPlayerTimer(DELIVERY_TIMER) { countDown() }
        onPlayerLogin { if (player.isDelivering) player.timer(DELIVERY_TIMER, 1) }
    }

    private suspend fun ProtectedAccess.check() {
        if (!player.isDelivering) {
            invDel(inv, DELIVERY_BOX)
            mesbox("You are not currently playing the game, so you don't need this box!")
            return
        }
        if (deliveries.minutesLeft(player) == 0) {
            runOutOfTime()
            return
        }
        mesbox(deliveries.describe(player))
        val details =
            choice2(
                "Yes.",
                true,
                "No.",
                false,
                title = "Do you want details of where to find your customer?",
            )
        if (details) {
            // UNVERIFIED: the box the details are in.
            mesbox(deliveries.customer(player).hint)
        }
    }

    private suspend fun ProtectedAccess.countDown() {
        val minutes = deliveries.minutesLeft(player)
        if (minutes == 0) {
            runOutOfTime()
            return
        }
        val time = if (minutes == 1) "a minute" else "$minutes minutes"
        mes("You have less than $time to deliver your current Aluft Aloft Delivery.")
        timer(DELIVERY_TIMER, MINUTE_TICKS)
    }

    private suspend fun ProtectedAccess.runOutOfTime() {
        deliveries.finish(player)
        mesbox(TOO_LATE)
    }

    companion object {
        const val TOO_LATE =
            "Your delivery is too late! Go back to Aluft jnr. to get another order. You discard " +
                "your delivery box as you don't need it any more."
        private const val MINUTE_TICKS = 100
    }
}
