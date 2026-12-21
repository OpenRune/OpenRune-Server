package org.rsmod.content.interfaces.bank

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.game.entity.Player

private const val COINS = "obj.coins"
private const val PLATINUM = "obj.platinum"
private const val COINS_PER_TOKEN = 1000
private const val NO_SPACE = "You don't have enough inventory space to exchange those."

val ItemServerType.isBankCurrency: Boolean
    get() = internalName == COINS || internalName == PLATINUM

suspend fun Dialogue.confirmAndExchangeCurrency(objType: ItemServerType) {
    if (objType.internalName == PLATINUM) exchangeTokens() else exchangeCoins()
}

private suspend fun Dialogue.exchangeCoins() {
    if (access.player.inv.physicalCount(COINS) < COINS_PER_TOKEN) {
        access.mes("You need at least 1,000 coins to exchange them for platinum tokens.")
        return
    }
    if (!choice2("Yes", true, "No", false, "Exchange your coins for platinum tokens?")) {
        return
    }
    if (access.player.coinsToPlatinum() == 0) {
        access.mes(NO_SPACE)
        return
    }
    doubleobjbox(COINS, PLATINUM, "The bank exchanges your coins for platinum tokens.")
}

private suspend fun Dialogue.exchangeTokens() {
    if (!choice2("Yes", true, "No", false, "Exchange your platinum tokens for coins?")) {
        return
    }
    if (access.player.platinumToCoins() == 0) {
        access.mes(NO_SPACE)
        return
    }
    doubleobjbox(PLATINUM, COINS, "The bank exchanges your platinum tokens for coins.")
}

/** Returns how many tokens were gained. On `0` nothing moved. */
fun Player.coinsToPlatinum(): Int {
    val room = Int.MAX_VALUE - inv.physicalCount(PLATINUM)
    val tokens = minOf(inv.physicalCount(COINS) / COINS_PER_TOKEN, room)
    return if (swap(COINS, tokens * COINS_PER_TOKEN, PLATINUM, tokens)) tokens else 0
}

/** Returns how many tokens were spent. On `0` nothing moved. */
fun Player.platinumToCoins(): Int {
    val room = (Int.MAX_VALUE - inv.physicalCount(COINS)) / COINS_PER_TOKEN
    val tokens = minOf(inv.physicalCount(PLATINUM), room)
    return if (swap(PLATINUM, tokens, COINS, tokens * COINS_PER_TOKEN)) tokens else 0
}

/** Takes before it gives, so a stack that is used up leaves its slot for the other currency. */
private fun Player.swap(taken: String, takeCount: Int, given: String, giveCount: Int): Boolean {
    if (takeCount <= 0 || giveCount <= 0) {
        return false
    }
    val result =
        invTransaction(inv, autoCommit = false) {
            val target = select(inv)
            delete(target, taken.asRSCM(RSCMType.OBJ), takeCount)
            add(target, given.asRSCM(RSCMType.OBJ), giveCount)
        }
    if (result.failure) {
        return false
    }
    result.commitAll()
    return true
}
