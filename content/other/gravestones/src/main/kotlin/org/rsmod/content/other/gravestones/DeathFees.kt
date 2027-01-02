package org.rsmod.content.other.gravestones

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.analytics.DeathFeeTracker
import org.rsmod.api.inv.storage.VirtualStorage
import org.rsmod.api.inv.storage.mutate
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

/** Death's Coffer: coins credited for items sacrificed to Death, spent only on death fees. */
private var Player.deathCofferValue by intVarp("varp.death_coffer")

internal object DeathCoffer : VirtualStorage {
    override fun snapshot(player: Player): Map<Int, Int> {
        val amount = player.deathCoffer
        return if (amount > 0) mapOf(COINS_ID to amount) else emptyMap()
    }
}

var Player.deathCoffer: Int
    get() = deathCofferValue
    set(value) {
        DeathCoffer.mutate(this) { deathCofferValue = value }
    }

private var Player.coinsLost by intVarp("varp.tracking_coins_lost")

enum class DeathFeeSource {
    Coffer,
    Inventory,
    Bank,
}

/**
 * Takes a death fee of [fee] coins and returns where it came from, or null when nothing covers it.
 * "The fee is deducted from Death's Coffer, if available, or else from the bank", and Death: "Cash
 * is always acceptable. Also, a gravestone can take it directly from your bank, in case you didn't
 * have enough with you."
 */
fun ProtectedAccess.payDeathFee(fee: Int): DeathFeeSource? =
    payDeathFee(fee) { from -> from == null || player.invDel(from, COINS, fee).success }

fun ProtectedAccess.payDeathFee(fee: Int, exchange: (Inventory?) -> Boolean): DeathFeeSource? {
    // UNVERIFIED: whether the coffer, carried coins and the bank are combined when none covers the
    // fee alone (the wiki's wording suggests one source).
    if (player.deathCoffer >= fee) {
        if (!exchange(null)) return null
        player.deathCoffer -= fee
        // UNVERIFIED: that coffer payments count as coins lost, like bank ones.
        player.coinsLost += fee
        DeathFeeTracker.paid(player, fee, DeathFeeSource.Coffer.name, "death_fee")
        return DeathFeeSource.Coffer
    }
    val (from, source) =
        when {
            inv.count(COINS) >= fee -> inv to DeathFeeSource.Inventory
            bank.count(COINS) >= fee -> bank to DeathFeeSource.Bank
            else -> return null
        }
    if (!exchange(from)) return null
    player.coinsLost += fee
    DeathFeeTracker.paid(player, fee, source.name, "death_fee")
    return source
}

/**
 * Takes an item retrieval service's [fee] and returns whether it could be covered. Unlike a grave's
 * fee it is split over several sources, the coins held in the service's [storage] among them.
 */
internal fun ProtectedAccess.payRetrievalFee(fee: Int, storage: Inventory): Boolean {
    // UNVERIFIED: the order beyond carried coins going before the stored ones.
    val sources = listOf(inv, storage, bank)
    val covered = player.deathCoffer.toLong() + sources.sumOf { it.count(COINS).toLong() }
    if (covered < fee) {
        return false
    }
    val fromCoffer = minOf(fee, player.deathCoffer)
    player.deathCoffer -= fromCoffer
    var left = fee - fromCoffer
    for (source in sources) {
        val taken = minOf(left, source.count(COINS))
        if (taken > 0) {
            invDel(source, COINS, taken, ignoreVirtualStorage = true)
            left -= taken
        }
    }
    player.coinsLost += fee
    DeathFeeTracker.paid(player, fee, "mixed", "retrieval")
    return true
}

fun deathFeeMessage(source: DeathFeeSource, fee: Int): String {
    val amount = fee.formatAmount
    return when (source) {
        DeathFeeSource.Bank -> "Payment has been taken from your bank: $amount x Coins"
        // UNVERIFIED: the coffer and inventory messages (the bank one, reworded).
        DeathFeeSource.Inventory -> "Payment has been taken from your inventory: $amount x Coins"
        DeathFeeSource.Coffer -> "Payment has been taken from Death's Coffer: $amount x Coins"
    }
}

private const val COINS = "obj.coins"
private val COINS_ID = COINS.asRSCM(RSCMType.OBJ)
