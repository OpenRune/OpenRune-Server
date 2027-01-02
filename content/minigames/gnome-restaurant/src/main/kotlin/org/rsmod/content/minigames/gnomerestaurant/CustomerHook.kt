package org.rsmod.content.minigames.gnomerestaurant

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.hook.PlayerNpcOpHook
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.table.GnomeRestaurantCustomersRow
import org.rsmod.api.table.GnomeRestaurantOrdersRow
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionOp

/** The customer of the current order takes it instead of talking about anything else. */
class CustomerHook
@Inject
constructor(
    private val deliveries: Deliveries,
    private val loot: LootDelivery,
) : PlayerNpcOpHook {
    override fun claims(player: Player, npc: Npc, op: InteractionOp): Boolean =
        player.isDelivering &&
            DELIVERY_BOX in player.inv &&
            deliveries.isCustomer(player, npc) &&
            deliveries.isTalk(player, npc, op)

    override suspend fun ProtectedAccess.op(npc: Npc, op: InteractionOp) {
        startDialogue(npc) { meetCustomer() }
    }

    private suspend fun Dialogue.meetCustomer() {
        if (deliveries.minutesLeft(player) == 0) {
            deliveries.finish(player)
            mesbox(DeliveryBoxScript.TOO_LATE)
            return
        }
        val order = deliveries.order(player)
        when {
            order.dishGameval in player.inv -> handOver(deliveries.customer(player), order)
            order.premadeGameval in player.inv ->
                mesbox(
                    "Premade dishes will not do I'm afraid. Only hand made Gnome Cuisine is good " +
                        "enough for customers of Aluft Aloft."
                )
            else ->
                mesbox(
                    "Although you have found your customer you don't appear to have brought the " +
                        "correct food with you! You need ${order.text}!"
                )
        }
    }

    private suspend fun Dialogue.handOver(
        customer: GnomeRestaurantCustomersRow,
        order: GnomeRestaurantOrdersRow,
    ) {
        mesbox("You hand over your delivery of ${order.text} to ${customer.name}")
        access.anim(HAND_OVER)
        access.delay(1)
        if (access.invDel(player.inv, order.dishGameval).failure) {
            return
        }
        // Everything is settled before the thanks, so walking off costs nothing.
        val tip = settle(customer, order)
        chatNpc(happy, customer.thanks.replace("@name", player.displayName))
        if (tip != null) {
            // UNVERIFIED: chathead and picture size, no hard delivery is recorded.
            chatNpc(happy, tip.line ?: customer.tipLine)
            objbox(tip.obj, TIP_ZOOM, "You are given ${tip.text} as a tip.")
        }
        mesbox(player.describeCredits())
        if (player.isOwedToken) {
            mesbox("Don't forget to pick up your free delivery token from Aluft Gianne jnr.")
        }
    }

    /** Pays the player and returns the tip if the customer comments on it. */
    private fun Dialogue.settle(
        customer: GnomeRestaurantCustomersRow,
        order: GnomeRestaurantOrdersRow,
    ): Tip? {
        val drops = DeliveryTips.roll(player, customer)
        deliveries.finish(player)
        TrainingXpSource.note(access.player, "cooking:gnome_restaurant")
        access.statAdvance("stat.cooking", order.xp.toDouble())
        if (customer.hard) {
            player.hardDeliveries++
            player.addDeliveryCredits(HARD_CREDITS)
        } else {
            access.spam("${customer.name} gives you some coins as a tip.")
            player.easyDeliveries++
            player.addDeliveryCredits(EASY_CREDITS)
        }
        val received =
            loot.give(player, LootSource.Obj(DELIVERY_BOX), drops, lootTracker = false)
        val event = access.mapClock
        ClientScripts.lootTrackerAddCustomSource(player, TRACKER_SOURCE, event, TRACKER_TYPE)
        for (item in received) {
            val obj = item.item.asRSCM(RSCMType.OBJ)
            ClientScripts.lootTrackerAddCustomLoot(player, TRACKER_SOURCE, event, obj, item.count)
        }
        val tip = received.firstOrNull() ?: return null
        return if (customer.hard) DeliveryTips.describe(tip.item, tip.count) else null
    }

    private companion object {
        const val HAND_OVER = "seq.aluft_player_handing_over"
        const val EASY_CREDITS = 1
        const val HARD_CREDITS = 3
        const val TIP_ZOOM = 400
        const val TRACKER_SOURCE = 8
        const val TRACKER_TYPE = 3
    }
}
