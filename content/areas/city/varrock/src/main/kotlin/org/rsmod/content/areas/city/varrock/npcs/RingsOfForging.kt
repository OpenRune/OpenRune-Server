package org.rsmod.content.areas.city.varrock.npcs

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.invConsumeAndAdd
import org.rsmod.game.entity.Player

/** Murky Matt's enchanting of ruby rings into rings of forging, for a fee. */
internal object RingsOfForging {
    const val PRICE = 250
    private const val COINS = "obj.coins"
    private const val RUBY_RING = "obj.ruby_ring"
    private const val RING_OF_FORGING = "obj.ring_of_forging"

    fun hasRubyRing(player: Player): Boolean = RUBY_RING in player.inv

    fun canAfford(player: Player): Boolean = player.inv.count(COINS) >= PRICE

    /** Enchants up to [requested] rings, as far as the player's rings and coins go. */
    fun enchant(player: Player, requested: Int): Int {
        // UNVERIFIED: only requests within the player's means were recorded.
        val count =
            minOf(requested, player.inv.count(RUBY_RING), player.inv.count(COINS) / PRICE)
        if (count <= 0) {
            return 0
        }
        val cost =
            listOf(
                InvCost(RUBY_RING.asRSCM(RSCMType.OBJ), count),
                InvCost(COINS.asRSCM(RSCMType.OBJ), count * PRICE),
            )
        val result =
            player.invConsumeAndAdd(player.inv, cost, RING_OF_FORGING.asRSCM(RSCMType.OBJ), count)
        return if (result.success) count else 0
    }
}
