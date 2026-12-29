package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.spells.runes.combo.ComboRune
import org.rsmod.content.skills.construction.NexusLayout
import org.rsmod.content.skills.construction.PohNexus
import org.rsmod.content.skills.construction.PohNexusTeleports
import org.rsmod.content.skills.construction.servants.ObjCount
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

/**
 * Picks the items that cover [needs], or null if [inv] cannot. The exact items go first, then bank
 * notes of them, then combination runes. A combination rune stands in for only one of its two
 * runes, so covering several shortages is a flow problem: when the spare combination runes for one
 * shortage are used up, another shortage that holds them is moved to a different combination.
 */
internal fun portalPayment(
    inv: Inventory,
    needs: List<ObjCount>,
    combos: List<ComboRune>,
): List<ObjCount>? {
    val taken = mutableListOf<ObjCount>()
    val shortages = mutableMapOf<Int, Int>()
    for (need in needs) {
        var left = need.count
        for (obj in listOfNotNull(need.obj, noteOf(need.obj))) {
            val used = minOf(left, held(inv, obj))
            if (used > 0) taken += ObjCount(obj, used)
            left -= used
        }
        if (left > 0) shortages[need.obj] = left
    }
    val covered = coverWithCombos(inv, shortages, combos) ?: return null
    return taken + covered
}

private fun coverWithCombos(
    inv: Inventory,
    shortages: Map<Int, Int>,
    combos: List<ComboRune>,
): List<ObjCount>? {
    val spare = combos.associate { it.rune.id to held(inv, it.rune.id) }.toMutableMap()
    val used = mutableMapOf<Pair<Int, Int>, Int>()

    fun assign(rune: Int, wanted: Int, visited: MutableSet<Int>): Int {
        for (combo in combos.filter { it.first.id == rune || it.second.id == rune }) {
            val id = combo.rune.id
            if (!visited.add(id)) continue
            var amount = minOf(wanted, spare.getValue(id))
            if (amount > 0) {
                spare[id] = spare.getValue(id) - amount
            } else {
                val other = if (combo.first.id == rune) combo.second.id else combo.first.id
                val holding = used[other to id] ?: 0
                if (holding == 0) continue
                amount = assign(other, minOf(wanted, holding), visited)
                if (amount == 0) continue
                used[other to id] = holding - amount
            }
            used[rune to id] = (used[rune to id] ?: 0) + amount
            return amount
        }
        return 0
    }

    for ((rune, shortage) in shortages) {
        var left = shortage
        while (left > 0) {
            val assigned = assign(rune, left, mutableSetOf())
            if (assigned == 0) return null
            left -= assigned
        }
    }
    return used.entries
        .groupBy({ it.key.second }, { it.value })
        .map { (combo, amounts) -> ObjCount(combo, amounts.sum()) }
        .filter { it.count > 0 }
}

/** Takes every item of [cost] from [inv], or nothing at all. */
internal fun takeAll(player: Player, inv: Inventory, cost: List<ObjCount>): Boolean {
    if (cost.isEmpty() || cost.any { it.count <= 0 }) return false
    val result =
        player.invTransaction(inv) {
            val source = select(inv)
            for (item in cost) {
                delete {
                    from = source
                    obj = item.obj
                    strictCount = item.count
                }
            }
        }
    return result.success
}

/** What the teleports in [layout] cost that [player] has not paid for yet. */
internal fun nexusCostOf(player: Player, layout: NexusLayout): List<ObjCount> =
    PohNexusTeleports.totalCost(layout.addedTo(PohNexus.saved(player)))

/** Pays for the teleports that were added to the nexus and saves them, or changes nothing. */
internal fun buyShownTeleports(player: Player, inv: Inventory): Boolean {
    val shown = PohNexus.shown(player)
    val cost = nexusCostOf(player, shown)
    if (cost.isNotEmpty() && !takeAll(player, inv, cost)) return false
    PohNexus.save(player, shown)
    return true
}

private fun noteOf(obj: Int): Int? =
    ServerCacheManager.getItem(obj)?.takeIf(ItemServerType::canCert)?.certlink

internal fun held(inv: Inventory, obj: Int): Int =
    inv.objs.sumOf { if (it?.id == obj) it.count.toLong() else 0L }.coerceAtMost(MAX_COUNT).toInt()

private const val MAX_COUNT = Int.MAX_VALUE.toLong()
