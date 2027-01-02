package org.rsmod.api.invtx

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.objtx.Transaction
import org.rsmod.objtx.TransactionResult
import org.rsmod.objtx.TransactionResultList

internal fun inventoryTransactions(): InvTransactions = cachedInventoryTransactions

public fun Inventory.transaction(
    autoCommit: Boolean = true,
    transaction: Transaction<InvObj>.() -> Unit,
): TransactionResultList<InvObj> {
    val player = owner
    if (player != null) {
        return player.invTransaction(this, autoCommit, transaction)
    }
    return inventoryTransactions().transaction(autoCommit) {
        transaction()
    }
}

public fun Inventory.add(
    obj: Int,
    count: Int,
    vars: Int = 0,
    slot: Int? = null,
    strict: Boolean = true,
    cert: Boolean = false,
    uncert: Boolean = false,
    autoCommit: Boolean = true,
): TransactionResultList<InvObj> {
    val player = owner
    if (player != null) {
        return player.invAdd(this, obj, count, vars, slot, strict, cert, uncert, autoCommit)
    }
    return transaction(autoCommit) {
        add(select(this@add), obj, count, vars, slot, strict, cert, uncert)
    }
}

public fun Inventory.add(
    type: String,
    count: Int = 1,
    vars: Int = 0,
    slot: Int? = null,
    strict: Boolean = true,
    cert: Boolean = false,
    uncert: Boolean = false,
    autoCommit: Boolean = true,
): TransactionResultList<InvObj> =
    add(type.asRSCM(RSCMType.OBJ), count, vars, slot, strict, cert, uncert, autoCommit)

public fun Inventory.add(
    obj: InvObj,
    slot: Int? = null,
    strict: Boolean = true,
    cert: Boolean = false,
    uncert: Boolean = false,
    autoCommit: Boolean = true,
): TransactionResultList<InvObj> =
    add(obj.id, obj.count, obj.vars, slot, strict, cert, uncert, autoCommit)

public fun Inventory.del(
    obj: Int,
    count: Int,
    slot: Int? = null,
    strict: Boolean = true,
    placehold: Boolean = false,
    autoCommit: Boolean = true,
): TransactionResultList<InvObj> {
    val player = owner
    if (player != null) {
        return player.invDel(this, obj, count, slot, strict, placehold, autoCommit)
    }
    return transaction(autoCommit) {
        delete(select(this@del), obj, count, slot, strict, placehold)
    }
}

public fun Inventory.del(
    type: String,
    count: Int = 1,
    slot: Int? = null,
    strict: Boolean = true,
    placehold: Boolean = false,
    autoCommit: Boolean = true,
): TransactionResultList<InvObj> =
    del(type.asRSCM(RSCMType.OBJ), count, slot, strict, placehold, autoCommit)

public fun Inventory.swap(
    fromSlot: Int,
    intoSlot: Int,
    into: Inventory? = null,
    cert: Boolean = false,
    uncert: Boolean = false,
    mergeStacks: Boolean = true,
    strict: Boolean = true,
    autoCommit: Boolean = true,
): TransactionResultList<InvObj> {
    val player = owner ?: into?.owner
    if (player != null) {
        return player.invSwap(
            from = this,
            fromSlot = fromSlot,
            intoSlot = intoSlot,
            into = into,
            cert = cert,
            uncert = uncert,
            mergeStacks = mergeStacks,
            strict = strict,
            autoCommit = autoCommit,
        )
    }
    return transaction(autoCommit) {
        val fromInv = select(this@swap)
        val intoInv = into?.let { select(it) } ?: fromInv
        swap(fromInv, fromSlot, intoInv, intoSlot, cert, uncert, mergeStacks = mergeStacks, strict = strict)
    }
}

public fun Inventory.set(
    slot: Int,
    obj: InvObj?,
    autoCommit: Boolean = true,
): TransactionResultList<InvObj> =
    setAll(listOf(slot to obj), autoCommit)

public fun Inventory.set(
    slot: Int,
    type: String,
    count: Int = 1,
    vars: Int = 0,
    autoCommit: Boolean = true,
): TransactionResultList<InvObj> = set(slot, InvObj(type, count, vars), autoCommit)

public fun Inventory.setVars(
    slot: Int,
    vars: Int,
    autoCommit: Boolean = true,
): TransactionResultList<InvObj> {
    val current = this[slot] ?: return transaction(autoCommit) {
        execute { TransactionResult.ObjNotFound }
    }
    return set(slot, current.copy(vars = vars), autoCommit)
}

public fun Inventory.setAll(
    updates: Iterable<Pair<Int, InvObj?>>,
    autoCommit: Boolean = true,
): TransactionResultList<InvObj> =
    transaction(autoCommit) {
        val target = select(this@setAll)
        for ((slot, obj) in updates) {
            overwrite(target, slot, obj)
        }
    }

public fun Inventory.clear(): TransactionResultList<InvObj> =
    setAll(indices.map { it to null })

public fun Player.invAdd(
    type: String,
    count: Int = 1,
    vars: Int = 0,
    slot: Int? = null,
    strict: Boolean = true,
    inv: Inventory = this.inv,
): TransactionResultList<InvObj> =
    invAdd(inv, type, count, vars, slot, strict)

public fun Player.invDel(
    type: String,
    count: Int = 1,
    slot: Int? = null,
    strict: Boolean = true,
    inv: Inventory = this.inv,
): TransactionResultList<InvObj> =
    invDel(inv, type, count, slot, strict)

public fun Player.invSwap(
    fromSlot: Int,
    intoSlot: Int,
    from: Inventory = this.inv,
    into: Inventory? = null,
): TransactionResultList<InvObj> =
    invSwap(from, fromSlot, intoSlot, into)
