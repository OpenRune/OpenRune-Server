package org.rsmod.api.invtx

import dev.openrune.types.ItemServerType
import org.rsmod.game.inv.Inventory

public class HeldStacks(inv: Inventory, private val type: ItemServerType) {
    public val noted: Long = if (type.canCert) inv.countOf(type.certlink) else 0L
    private val unnoted: Long = inv.countOf(type.id)

    public val total: Long
        get() = noted + unnoted

    public fun costs(count: Long): List<InvCost> {
        val fromNotes = minOf(count, noted)
        return listOf(type.certlink to fromNotes, type.id to count - fromNotes)
            .filter { (_, amount) -> amount > 0 }
            .map { (obj, amount) -> InvCost(obj, amount.toInt()) }
    }

    private fun Inventory.countOf(obj: Int): Long =
        objs.sumOf { if (it?.id == obj) it.count.toLong() else 0L }
}
