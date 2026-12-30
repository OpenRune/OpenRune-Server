package org.rsmod.content.minigames.gnomerestaurant

import org.rsmod.game.entity.Player

const val REWARD_TOKEN = "obj.aluft_free_delivery_token"
const val MAX_FOOD = 10

private const val CREDITS_PER_FOOD = 12
private const val BANK = "inv.bank"

val Player.hasMaxedToken: Boolean
    get() = earnedFood >= MAX_FOOD

/** Whether Gianne jnr. has a token for the player: a first one, or a replacement for a lost one. */
val Player.isOwedToken: Boolean
    get() = earnedFood > 0 && REWARD_TOKEN !in inv && (invMap[BANK]?.count(REWARD_TOKEN) ?: 0) == 0

fun Player.addDeliveryCredits(credits: Int) {
    if (hasMaxedToken) {
        return
    }
    val total = deliveryCredits + credits
    earnedFood += total / CREDITS_PER_FOOD
    deliveryCredits = if (hasMaxedToken) 0 else total % CREDITS_PER_FOOD
}

// UNVERIFIED: that later credits are counted in full and in digits. Recorded is only the first one.
fun Player.describeCredits(): String {
    val total = earnedFood * CREDITS_PER_FOOD + deliveryCredits
    val credits = if (total == 1) "one credit" else "$total credits"
    val food =
        when (earnedFood) {
            0 -> "You are not eligible to get gnome food delivered to you yet."
            1 -> "You may get one piece of gnome food delivered to you."
            else -> "You may get $earnedFood pieces of gnome food delivered to you."
        }
    return "You have $credits towards your free delivery token. $food"
}
