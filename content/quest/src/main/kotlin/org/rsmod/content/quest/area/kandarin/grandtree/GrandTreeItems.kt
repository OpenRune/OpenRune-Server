package org.rsmod.content.quest.area.kandarin.grandtree

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.game.entity.Player

internal object GrandTreeItems {
    const val BARK = "obj.grandtree_barksample"
    const val BOOK = "obj.grandtree_translationbook"
    const val SCROLL = "obj.grandtree_scroll"
    const val JOURNAL = "obj.grandtree_journal"
    const val ORDER = "obj.grandtree_order"
    const val KEY = "obj.grandtree_gloughskey"
    const val PLANS = "obj.grandtree_invasionplans"
    const val TWIG_T = "obj.grandtree_twigt"
    const val TWIG_U = "obj.grandtree_twigu"
    const val TWIG_Z = "obj.grandtree_twigz"
    const val TWIG_O = "obj.grandtree_twigo"
    const val ROCK = "obj.grandtree_daconiarock"
    const val TOPAZ = "obj.uncut_red_topaz"
    const val COINS = "obj.coins"

    const val ITEM_ZOOM = 400
    const val FEMI_PRICE = 1000

    val TWIGS = listOf(TWIG_T, TWIG_U, TWIG_Z, TWIG_O)

    fun owns(player: Player, item: String): Boolean =
        item in player.inv || item in player.invMap.getOrPut("inv.bank")

    fun give(player: Player, item: String): Boolean = swap(player, gained = listOf(item))

    fun take(player: Player, item: String, count: Int = 1): Boolean = swap(player, item, count)

    fun payFemi(player: Player): Boolean = take(player, COINS, FEMI_PRICE)

    fun swapBarkForScroll(player: Player): Boolean = swap(player, BARK, 1, listOf(SCROLL))

    fun swapPlansForTwigs(player: Player): Boolean = swap(player, PLANS, 1, TWIGS)

    /** Hands over whichever twigs the player no longer has, or none when they don't all fit. */
    fun replaceTwigs(player: Player, missing: List<String>): Boolean =
        missing.isNotEmpty() && swap(player, gained = missing)

    private fun swap(
        player: Player,
        lost: String? = null,
        lostCount: Int = 0,
        gained: List<String> = emptyList(),
    ): Boolean =
        player.invTransaction(player.inv) {
            val inv = select(player.inv)
            if (lost != null) delete(inv, lost.asRSCM(RSCMType.OBJ), lostCount)
            for (item in gained) add(inv, item.asRSCM(RSCMType.OBJ), count = 1)
        }.success
}
