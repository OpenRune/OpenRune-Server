package org.rsmod.content.quest.area.kandarin.fishingcontest

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.game.entity.Player

internal object FishingContestItems {
    const val PASS = "obj.fishing_competition_pass"
    const val TROPHY = "obj.hemenster_fishing_trophy"
    const val WORM = "obj.red_vine_worm"
    const val SARDINE = "obj.raw_sardine"
    const val CARP = "obj.raw_giant_carp"
    const val GARLIC = "obj.garlic"
    const val SPADE = "obj.spade"
    const val COINS = "obj.coins"
    const val ROD = "obj.fishing_rod"

    const val ENTRANCE_FEE = 5
    const val ROD_PRICE = 5

    private val RODS = listOf(ROD, "obj.fishingrod_pearl")

    fun hasRod(player: Player): Boolean = RODS.any { it in player.inv }

    fun ownsTrophy(player: Player): Boolean =
        TROPHY in player.inv || TROPHY in player.invMap.getOrPut("inv.bank")

    fun give(player: Player, item: String): Boolean = swap(player, gained = item)

    fun payEntrance(player: Player): Boolean = take(player, COINS, ENTRANCE_FEE)

    fun buyRod(player: Player): Boolean = swap(player, COINS, ROD_PRICE, ROD)

    fun stashGarlic(player: Player): Boolean = take(player, GARLIC, 1)

    fun landFish(player: Player, fish: String): Boolean = swap(player, WORM, 1, fish)

    fun swapCarpForTrophy(player: Player): Boolean {
        val held = player.inv.count(CARP)
        return held > 0 && swap(player, CARP, held, TROPHY)
    }

    /** Takes the contest catch and leaves any further sardines the player brought along. */
    fun handInSardines(player: Player) {
        val catch = minOf(player.inv.count(SARDINE), CATCHES_PER_SPOT)
        if (catch > 0) take(player, SARDINE, catch)
    }

    fun handInTrophy(player: Player): Boolean = take(player, TROPHY, 1)

    private fun take(player: Player, item: String, count: Int): Boolean =
        swap(player, item, count, gained = null)

    private fun swap(
        player: Player,
        lost: String? = null,
        lostCount: Int = 0,
        gained: String?,
    ): Boolean =
        player.invTransaction(player.inv) {
            val inv = select(player.inv)
            if (lost != null) delete(inv, lost.asRSCM(RSCMType.OBJ), lostCount)
            if (gained != null) add(inv, gained.asRSCM(RSCMType.OBJ), count = 1)
        }.success
}
