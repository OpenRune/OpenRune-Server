package org.rsmod.content.minigames.pyramidplunder

import dev.openrune.types.ItemServerType
import org.rsmod.api.invtx.delete
import org.rsmod.api.table.PyramidPlunderArtefactRow
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.cert
import org.rsmod.objtx.Transaction
import org.rsmod.objtx.TransactionInventory

/** Some artefacts of one kind, either all noted or all unnoted. */
class ArtefactStack(val obj: ItemServerType, val count: Int, val price: Int)

/** What the guardian mummy takes for one recharge, freely mixed within a material. */
class SceptreOffering(
    val material: String,
    val count: Int,
    val artefacts: List<PyramidPlunderArtefactRow>,
)

object PlunderArtefacts {
    private val rows: List<PyramidPlunderArtefactRow> =
        PyramidPlunderArtefactRow.all().sortedBy { it.price }

    val objs: List<String> = rows.map { it.obj.internalName }

    /** From the fewest artefacts to the most. */
    val offerings: List<SceptreOffering> =
        rows
            .groupBy { it.material }
            .map { (material, rows) -> SceptreOffering(material, rows.first().rechargeCount, rows) }
            .sortedBy { it.count }

    /** UNVERIFIED: a recharge takes the cheapest artefacts first, and unnoted ones before notes. */
    fun carried(
        inv: Inventory,
        noted: Boolean,
        artefacts: List<PyramidPlunderArtefactRow> = rows,
    ): List<ArtefactStack> {
        val unnoted = artefacts.map { stackOf(inv, it.obj, it.price) }
        val certs = artefacts.map { stackOf(inv, cert(it.obj.internalName), it.price) }
        return (if (noted) unnoted + certs else unnoted).filter { it.count > 0 }
    }

    /** The first [count] artefacts out of [stacks], or null when there are not enough. */
    fun split(stacks: List<ArtefactStack>, count: Int): List<ArtefactStack>? {
        var missing = count
        val taken = mutableListOf<ArtefactStack>()
        for (stack in stacks) {
            if (missing == 0) break
            val amount = minOf(stack.count, missing)
            taken += ArtefactStack(stack.obj, amount, stack.price)
            missing -= amount
        }
        return taken.takeIf { missing == 0 }
    }

    private fun stackOf(inv: Inventory, obj: ItemServerType, price: Int) =
        ArtefactStack(obj, inv.count(obj.internalName), price)
}

fun Transaction<InvObj>.deleteAll(
    from: TransactionInventory<InvObj>,
    stacks: List<ArtefactStack>,
) {
    for (stack in stacks) delete(from, stack.obj.id, stack.count)
}
