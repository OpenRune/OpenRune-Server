package org.rsmod.api.invtx

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.inv.storage.VirtualItemConsumePolicy
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.objtx.Transaction
import org.rsmod.objtx.TransactionInventory
import org.rsmod.objtx.TransactionResult
import org.rsmod.objtx.TransactionResultList

/**
 * [count] of [obj] taken as the cost of a crafted product. With [internal] set, virtual storage
 * holding the item (a coal bag, essence pouches) can pay some or all of the cost.
 */
public data class InvCost(val obj: Int, val count: Int, val internal: String? = null)

public data class InvGain(val obj: Int, val count: Int)

/**
 * Takes every [consume] cost from [inv] and adds [count] of [obj] and any [byproducts] to [into] as
 * one action. If any part fails (a missing input, not enough of one, no room for an output) nothing
 * at all changes, so inputs are never lost without the outputs and outputs are never created without
 * their inputs.
 *
 * Virtual storage pays its share when the inventory changes commit. Outputs always go to [into],
 * never to virtual storage.
 */
public fun Player.invConsumeAndAdd(
    inv: Inventory,
    consume: List<InvCost>,
    obj: Int,
    count: Int,
    byproducts: List<InvGain> = emptyList(),
    into: Inventory = inv,
): TransactionResultList<InvObj> =
    consumeWith(inv, consume, into) { output ->
        add(output, obj, count)
        for (byproduct in byproducts) {
            add(output, byproduct.obj, byproduct.count)
        }
    }

/**
 * Swaps [take] (symbols and how many of each) for [count] of [give] as one action. Returns false,
 * having changed nothing, if any part is missing or there is no room.
 */
public fun Player.invExchange(take: Map<String, Int>, give: String, count: Int = 1): Boolean =
    invConsumeAndAdd(
            inv = inv,
            consume = take.map { (obj, amount) -> InvCost(obj.asRSCM(RSCMType.OBJ), amount) },
            obj = give.asRSCM(RSCMType.OBJ),
            count = count,
        )
        .success

public fun Player.invConsume(
    inv: Inventory,
    consume: List<InvCost>,
): TransactionResultList<InvObj> = consumeWith(inv, consume, inv) {}

private fun Player.consumeWith(
    inv: Inventory,
    consume: List<InvCost>,
    into: Inventory,
    alongside: Transaction<InvObj>.(TransactionInventory<InvObj>) -> Unit,
): TransactionResultList<InvObj> {
    var debits: MutableMap<String, Int>? = null
    val separateOutput = into !== inv
    val result =
        invTransaction(inv, if (separateOutput) into else null, autoCommit = false) {
            val target = select(inv)
            val output = if (separateOutput) select(into) else target
            for (cost in consume) {
                val internal = cost.internal
                val fromStorage =
                    if (internal == null) {
                        0
                    } else {
                        val reserved = debits?.get(internal) ?: 0
                        val share = storedShare(inv, target, cost, internal, reserved)
                        if (share > 0) {
                            val pending = debits ?: mutableMapOf<String, Int>().also { debits = it }
                            pending[internal] = reserved + share
                        }
                        share
                    }
                val fromInv = cost.count - fromStorage
                if (fromInv > 0) {
                    delete(target, cost.obj, fromInv)
                }
                if (fromStorage > 0) {
                    execute { TransactionResult.Ok(fromStorage, fromStorage) }
                }
            }
            alongside(output)
        }
    if (result.failure) {
        return result
    }
    debits?.let { pending ->
        result.wrapInventoryCommit { commit ->
            commit()
            for ((internal, amount) in pending) {
                debitVirtualStorage(inv, internal, amount)
            }
        }
    }
    result.commitAll()
    return result
}

private fun Player.storedShare(
    inv: Inventory,
    target: TransactionInventory<InvObj>,
    cost: InvCost,
    internal: String,
    reserved: Int,
): Int {
    if (cost.count <= 0) return 0
    val storage = cachedPlayerItemStorage
    val available = storage.additionalCount(this, inv, internal) - reserved
    if (available <= 0) return 0
    return when (storage.consumePolicy(this, inv, internal)) {
        VirtualItemConsumePolicy.StorageFirst -> minOf(cost.count, available)
        VirtualItemConsumePolicy.InventoryFirst -> {
            val physical = target.image.sumOf { if (it?.id == cost.obj) it.count.toLong() else 0L }
            (cost.count - physical).coerceIn(0L, available.toLong()).toInt()
        }
    }
}
