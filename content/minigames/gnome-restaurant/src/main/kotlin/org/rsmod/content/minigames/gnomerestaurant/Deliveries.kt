package org.rsmod.content.minigames.gnomerestaurant

import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import jakarta.inject.Provider
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.table.GnomeRestaurantCustomersRow
import org.rsmod.api.table.GnomeRestaurantOrdersRow
import org.rsmod.api.utils.time.epochMinute
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionOp

const val DELIVERY_BOX = "obj.aluft_delivery_box"
const val DELIVERY_TIMER = "timer.gnome_restaurant_delivery"

/** Gives out orders and keeps track of the one the player is delivering. */
class Deliveries
@Inject
constructor(
    // A provider, because the interactions depend on the hook that takes the orders.
    private val interactions: Provider<NpcInteractions>,
    private val objRepo: ObjRepository,
    private val random: GameRandom,
) {
    private val orders by lazy { GnomeRestaurantOrdersRow.all() }
    private val customers by lazy { GnomeRestaurantCustomersRow.all() }

    fun order(player: Player): GnomeRestaurantOrdersRow = orders.first { it.id == player.deliveryOrder }

    fun customer(player: Player): GnomeRestaurantCustomersRow =
        customers.first { it.id == player.deliveryCustomer }

    /** The clock runs from the moment the order is given out, even if the player leaves then. */
    fun start(player: Player, hard: Boolean) {
        val customer = random.pick(customers.filter { it.hard == hard && isAround(player, it) })
        val order = random.pick(orders.filter { hard || it.easy })
        player.deliveryStart = epochMinute()
        player.deliveryMinutes = if (hard) HARD_MINUTES else EASY_MINUTES
        player.isDelivering = true
        player.deliveryCustomer = customer.id
        player.deliveryOrder = order.id
        replaceBox(player)
        player.timer(DELIVERY_TIMER, 1)
    }

    // UNVERIFIED: what happens to a box that does not fit.
    fun replaceBox(player: Player) {
        if (DELIVERY_BOX !in player.inv) {
            player.invAddOrDrop(objRepo, DELIVERY_BOX)
        }
    }

    /** The minutes the player has left, counting the one that is running, or 0 if it is too late. */
    fun minutesLeft(player: Player): Int =
        (player.deliveryMinutes + 1 - (epochMinute() - player.deliveryStart)).coerceAtLeast(0)

    fun describe(player: Player): String {
        val minutes = minutesLeft(player)
        // UNVERIFIED: the last minute.
        val time = if (minutes == 1) "1 minute" else "$minutes minutes"
        return "Your current customer is: ${customer(player).orderName} <br> Your current order is: " +
            "${order(player).text} <br> You have about $time to make your delivery."
    }

    /** Ends the delivery. Finishing one also lifts a wait for new orders. */
    fun finish(player: Player) {
        cancel(player)
        player.refusedEasyOrder = false
        player.refusedHardOrder = false
    }

    fun refuse(player: Player, hard: Boolean) {
        cancel(player)
        player.deliveryStart = epochMinute()
        if (hard) player.refusedHardOrder = true else player.refusedEasyOrder = true
    }

    private fun cancel(player: Player) {
        player.isDelivering = false
        player.deliveryCustomer = 0
        player.deliveryOrder = 0
        player.deliveryMinutes = 0
        player.clearTimer(DELIVERY_TIMER)
        player.invDel(player.inv, DELIVERY_BOX, player.inv.count(DELIVERY_BOX))
    }

    /** The full minutes until Gianne jnr. has new orders for a player who refused one, or null. */
    fun minutesToWait(player: Player): Int? {
        val minutes = REFUSAL_MINUTES - (epochMinute() - player.deliveryStart)
        if (minutes >= 0) {
            return minutes
        }
        player.refusedEasyOrder = false
        player.refusedHardOrder = false
        return null
    }

    fun isCustomer(player: Player, npc: Npc): Boolean =
        customer(player).npc.any { it.id == npc.type.id }

    /** Glider pilots have their gliders on the first option. */
    fun isTalk(player: Player, npc: Npc, op: InteractionOp): Boolean {
        val shown = shown(player, npc.visType) ?: npc.visType
        return shown.actions.getOpOrNull(op.slot - 1) == "Talk-to"
    }

    /** Some customers leave or move during quests, which the forms of their npc follow. */
    private fun isAround(player: Player, customer: GnomeRestaurantCustomersRow): Boolean =
        customer.npc.any { it.multiNpc.isEmpty() || shown(player, it) != null }

    private fun shown(player: Player, npc: NpcServerType): NpcServerType? =
        interactions.get().multiNpc(npc, player.vars)

    companion object {
        const val EASY_MINUTES = 5
        const val HARD_MINUTES = 10
        private const val REFUSAL_MINUTES = 5
    }
}
