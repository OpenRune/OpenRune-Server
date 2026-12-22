package org.rsmod.content.skills.herblore.decanting

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.InvGain
import org.rsmod.api.invtx.invConsumeAndAdd
import org.rsmod.api.market.MarketPrices
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

/** Pours every potion a player carries into vessels of one dose, buying any vessels that are missing. */
class PotionDecanter @Inject constructor(private val prices: MarketPrices) {
    enum class Result {
        Nothing,
        Done,
        PartlyDone,
        ShortOfVessels,
        ShortOfSpace,
    }

    private enum class Pour {
        Unchanged,
        Poured,
        ShortOfVessels,
        ShortOfSpace,
    }

    fun decantAll(player: Player, dose: Int): Result {
        val pours = PotionDoses.ALL.map { player.pour(it, dose) }
        val poured = Pour.Poured in pours
        return when {
            Pour.ShortOfVessels in pours -> if (poured) Result.PartlyDone else Result.ShortOfVessels
            Pour.ShortOfSpace in pours -> Result.ShortOfSpace
            poured -> Result.Done
            else -> Result.Nothing
        }
    }

    fun vesselPrice(vessel: ItemServerType): Int = (prices[vessel] ?: vessel.cost) + VESSEL_FEE

    private fun Player.pour(potion: PotionDoses, dose: Int): Pour {
        val held = (1..potion.capacity).associateWith { HeldStacks(inv, potion.ofDose(it)) }
        val vesselsHeld = held.values.sumOf { it.total }
        if (vesselsHeld == 0L || !potion.ofDose(1).canCert) {
            return Pour.Unchanged
        }

        val target = dose.coerceAtMost(potion.capacity)
        val doses = held.entries.sumOf { (size, stacks) -> size * stacks.total }
        val full = doses / target
        val remainder = (doses % target).toInt()
        val vesselsNeeded = full + if (remainder > 0) 1 else 0
        val alreadyPoured =
            held.all { (size, stacks) ->
                val wanted =
                    when (size) {
                        target -> full
                        remainder -> 1L
                        else -> 0L
                    }
                stacks.total == wanted
            }
        if (alreadyPoured) {
            return Pour.Unchanged
        }

        val consume = held.values.flatMapTo(mutableListOf()) { it.costs(it.total) }
        val spare = vesselsHeld - vesselsNeeded
        if (spare < 0) {
            val owned = HeldStacks(inv, potion.vessel)
            val taken = minOf(-spare, owned.total)
            val price = (-spare - taken) * vesselPrice(potion.vessel)
            if (price > inv.count(COINS)) {
                return Pour.ShortOfVessels
            }
            consume += owned.costs(taken)
            if (price > 0) {
                consume += InvCost(COINS.asRSCM(), price.toInt())
            }
        }

        // Pouring into smaller doses always hands back notes, even with room for the vials.
        val noted = dose < MAX_DOSE || held.values.any { it.noted > 0 }
        val outputs =
            listOfNotNull(
                potion.ofDose(target).takeIf { full > 0 }?.to(full),
                if (remainder > 0) potion.ofDose(remainder) to 1L else null,
                potion.vessel.takeIf { spare > 0 }?.to(spare),
            )
        if (outputs.any { (_, count) -> count > Int.MAX_VALUE }) {
            return Pour.ShortOfSpace
        }
        val gains =
            outputs.map { (type, count) ->
                InvGain(if (noted && type.canCert) type.certlink else type.id, count.toInt())
            }
        val main = gains.first()
        val result = invConsumeAndAdd(inv, consume, main.obj, main.count, gains.drop(1))
        return if (result.success) Pour.Poured else Pour.ShortOfSpace
    }

    private class HeldStacks(inv: Inventory, private val type: ItemServerType) {
        val noted: Long = if (type.canCert) inv.countOf(type.certlink) else 0L
        private val unnoted: Long = inv.countOf(type.id)

        val total: Long
            get() = noted + unnoted

        fun costs(count: Long): List<InvCost> {
            val fromNotes = minOf(count, noted)
            return listOf(type.certlink to fromNotes, type.id to count - fromNotes)
                .filter { (_, amount) -> amount > 0 }
                .map { (obj, amount) -> InvCost(obj, amount.toInt()) }
        }

        private fun Inventory.countOf(obj: Int): Long =
            objs.sumOf { if (it?.id == obj) it.count.toLong() else 0L }
    }

    companion object {
        const val MAX_DOSE: Int = 4
        private const val VESSEL_FEE: Int = 2
        private const val COINS: String = "obj.coins"
    }
}
