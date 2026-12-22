package org.rsmod.content.areas.city.desert.nardah

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.InvGain
import org.rsmod.api.invtx.invConsumeAndAdd
import org.rsmod.api.table.PotionRow
import org.rsmod.game.entity.Player

/** Pools every dose of a potion and pours it back into vials of the chosen size. */
internal object Decanting {
    private const val VIAL = "obj.vial_empty"
    private const val COINS = "obj.coins"
    private const val VIAL_MARKUP = 2
    private const val MAX_DOSES = 4
    private val DOSES = Regex("""\(([1-4])\)$""")

    /** The vials of one potion by dose, 1 to 4. */
    private val potions: List<Map<Int, ItemServerType>> by lazy {
        PotionRow.all()
            .filter { it.emptyGameval == VIAL && !it.mix }
            .map { row -> row.items.mapNotNull { item -> item.doses()?.let { it to item } }.toMap() }
            .filter { it.size == MAX_DOSES }
            .distinctBy { it.getValue(MAX_DOSES).id }
    }

    private val notedVial: String by lazy {
        val vial = checkNotNull(ServerCacheManager.getItem(VIAL))
        checkNotNull(ServerCacheManager.getItem(vial.certlink)).internalName
    }

    enum class Result {
        Decanted,
        NothingToDecant,
        CannotPayForVials,
    }

    fun decant(player: Player, dose: Int): Result {
        var decanted = 0
        var failed = 0
        for (potion in potions) {
            for ((forms, spareVial) in listOf(potion to VIAL, potion.noted() to notedVial)) {
                when (decant(player, forms, dose, spareVial)) {
                    true -> decanted++
                    false -> failed++
                    null -> {}
                }
            }
        }
        return when {
            decanted > 0 -> Result.Decanted
            failed > 0 -> Result.CannotPayForVials
            else -> Result.NothingToDecant
        }
    }

    fun vialPrice(): Int = checkNotNull(ServerCacheManager.getItem(VIAL)).cost + VIAL_MARKUP

    /** Null when there is nothing to pour, false when the vials or the space are missing. */
    private fun decant(
        player: Player,
        forms: Map<Int, ItemServerType>,
        dose: Int,
        spareVial: String,
    ): Boolean? {
        val held = forms.mapValues { (_, item) -> player.inv.count(item.internalName) }
        val total = held.entries.sumOf { (doses, count) -> doses.toLong() * count }
        if (total / dose * vialPrice() > Int.MAX_VALUE) {
            return false
        }
        val full = (total / dose).toInt()
        val rest = (total % dose).toInt()
        val wanted = mutableMapOf<Int, Int>()
        if (full > 0) wanted[dose] = full
        if (rest > 0) wanted[rest] = 1
        if (total == 0L || held.filterValues { it > 0 } == wanted) {
            return null
        }
        val costs = held.filterValues { it > 0 }.map { (d, n) -> InvCost(forms.getValue(d).id, n) }
        val vialsNeeded = wanted.values.sum() - held.values.sum()
        val vials = vialsNeeded.coerceIn(0, player.inv.count(VIAL))
        val bought = (vialsNeeded - vials).coerceAtLeast(0)
        val payment =
            listOf(InvCost(VIAL.obj(), vials), InvCost(COINS.obj(), bought * vialPrice()))
                .filter { it.count > 0 }
        val gains = wanted.map { (d, n) -> InvGain(forms.getValue(d).id, n) }
        val spare = InvGain(spareVial.obj(), (-vialsNeeded).coerceAtLeast(0))
        val main = gains.first()
        val others = (gains.drop(1) + spare).filter { it.count > 0 }
        return player
            .invConsumeAndAdd(player.inv, costs + payment, main.obj, main.count, others)
            .success
    }

    private fun Map<Int, ItemServerType>.noted(): Map<Int, ItemServerType> =
        mapValues { (_, item) -> checkNotNull(ServerCacheManager.getItem(item.certlink)) }

    private fun ItemServerType.doses(): Int? = DOSES.find(name)?.groupValues?.get(1)?.toInt()

    private fun String.obj(): Int = asRSCM(RSCMType.OBJ)
}
