package org.rsmod.content.areas.city.desert.npcs

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.ItemServerType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.content.skills.herblore.HerbloreDefinitions
import org.rsmod.game.entity.Player
import org.rsmod.game.type.cert
import org.rsmod.game.type.getInvObj
import org.rsmod.game.type.uncert

/** The paid herb work Zahur does on whatever the player is carrying. */
object ZahurHerbs {
    const val FEE: Int = 200
    private const val COINS = "obj.coins"
    private const val WATER = "obj.vial_water"

    enum class Result {
        Nothing,
        Done,
        ShortOfSpace,
    }

    fun canPay(player: Player): Boolean = player.inv.count(COINS) >= FEE

    fun hasBase(player: Player): Boolean = Payment(player).bases.values.any { it > 0 }

    fun clean(player: Player, includeNoted: Boolean): Result {
        val cleaned = HerbloreDefinitions.cleaningHerbs.associate { it.input.id to it.output }
        val herbs = player.herbs(cleaned).filter { includeNoted || !it.noted }
        return player.exchange(herbs, usesBase = false)
    }

    fun makeUnfinished(player: Player): Result {
        val unfinished =
            HerbloreDefinitions.unfinishedPotions.associate { it.input.id to it.output }
        return player.exchange(player.herbs(unfinished), usesBase = true)
    }

    private fun Player.exchange(herbs: List<Herb>, usesBase: Boolean): Result {
        val payment = Payment(this)
        val jobs =
            herbs
                .map { it.copy(count = payment.take(it, usesBase)) }
                .filter { it.count > 0 }
        if (jobs.isEmpty()) {
            return Result.Nothing
        }
        val result =
            invTransaction(inv) {
                val target = select(inv)
                delete(target, COINS.asRSCM(), jobs.sumOf { it.count } * FEE)
                for (herb in jobs) {
                    delete(target, herb.obj, herb.count, slot = herb.slot)
                    if (usesBase) {
                        delete(target, waterId(herb.noted), herb.count)
                    }
                    add(target, herb.result, herb.count, slot = herb.slot.takeUnless { herb.noted })
                }
            }
        return if (result.success) Result.Done else Result.ShortOfSpace
    }

    private fun Player.herbs(results: Map<Int, ItemServerType>): List<Herb> =
        inv.mapIndexedNotNull { slot, obj ->
            val type = obj?.let(::getInvObj) ?: return@mapIndexedNotNull null
            val result = results[uncert(type).id] ?: return@mapIndexedNotNull null
            val resultId = if (type.isCert) result.certlink else result.id
            Herb(slot, obj.id, resultId, obj.count, type.isCert)
        }

    private fun waterId(noted: Boolean): Int = if (noted) cert(WATER).id else WATER.asRSCM()

    private data class Herb(
        val slot: Int,
        val obj: Int,
        val result: Int,
        val count: Int,
        val noted: Boolean,
    )

    /** What the player can still put towards herbs. Noted herbs only go with noted vials. */
    private class Payment(player: Player) {
        private var herbsAffordable = player.inv.count(COINS) / FEE
        val bases: MutableMap<Boolean, Int> =
            listOf(false, true).associateWithTo(mutableMapOf()) { noted ->
                player.inv.sumOf { if (it?.id == waterId(noted)) it.count else 0 }
            }

        fun take(herb: Herb, usesBase: Boolean): Int {
            val base = if (usesBase) bases.getValue(herb.noted) else Int.MAX_VALUE
            val count = minOf(herb.count, herbsAffordable, base)
            herbsAffordable -= count
            if (usesBase) {
                bases[herb.noted] = base - count
            }
            return count
        }
    }
}
