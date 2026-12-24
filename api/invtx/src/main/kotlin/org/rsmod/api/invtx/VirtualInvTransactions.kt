package org.rsmod.api.invtx

import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.inv.storage.VirtualItemConsumePolicy
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.objtx.TransactionResult
import org.rsmod.objtx.TransactionResultList

internal lateinit var cachedPlayerItemStorage: PlayerItemStorage

internal fun Player.invDelWithVirtualStorage(
    inv: Inventory,
    type: String,
    count: Int,
    slot: Int?,
    strict: Boolean,
    placehold: Boolean,
    autoCommit: Boolean,
    ignoreVirtualStorage: Boolean,
    raw: (
        inv: Inventory,
        type: String,
        count: Int,
        slot: Int?,
        strict: Boolean,
        placehold: Boolean,
        autoCommit: Boolean,
    ) -> TransactionResultList<InvObj>,
): TransactionResultList<InvObj> {
    val storage = cachedPlayerItemStorage
    if (ignoreVirtualStorage || !storage.isManaged(this, inv, type)) {
        return raw(inv, type, count, slot, strict, placehold, autoCommit)
    }

    val physical = inv.physicalCount(type)
    val virtual = storage.additionalCount(this, inv, type)
    val policy = storage.consumePolicy(this, inv, type)
    val (fromInv, fromStorage) =
        when (policy) {
            VirtualItemConsumePolicy.InventoryFirst -> {
                val fromSlots = minOf(count, physical)
                fromSlots to minOf(count - fromSlots, virtual)
            }
            VirtualItemConsumePolicy.StorageFirst -> {
                val fromStore = minOf(count, virtual)
                minOf(count - fromStore, physical) to fromStore
            }
        }

    if (fromStorage <= 0 || (strict && fromInv + fromStorage < count)) {
        return raw(inv, type, count, slot, strict, placehold, autoCommit)
    }

    if (fromInv > 0) {
        val invResult = raw(inv, type, fromInv, slot, true, placehold, autoCommit)
        if (invResult.failure) {
            return invResult
        }
        val removed = storage.removeFromStorage(this, inv, type, fromStorage)
        return invResult.withCounts(count, fromInv + removed)
    }

    val removed = storage.removeFromStorage(this, inv, type, fromStorage)
    return virtualOnlyTransactionResult(count, autoCommit, completed = removed)
}

internal fun Player.invAddWithVirtualStorage(
    inv: Inventory,
    type: String,
    count: Int,
    vars: Int,
    slot: Int?,
    strict: Boolean,
    cert: Boolean,
    uncert: Boolean,
    autoCommit: Boolean,
    ignoreVirtualStorage: Boolean,
    raw: (
        inv: Inventory,
        type: String,
        count: Int,
        vars: Int,
        slot: Int?,
        strict: Boolean,
        cert: Boolean,
        uncert: Boolean,
        autoCommit: Boolean,
    ) -> TransactionResultList<InvObj>,
): TransactionResultList<InvObj> {
    val storage = cachedPlayerItemStorage
    if (ignoreVirtualStorage || !storage.isManaged(this, inv, type)) {
        return raw(inv, type, count, vars, slot, strict, cert, uncert, autoCommit)
    }

    val redirected = minOf(count, storage.incomingSpace(this, inv, type))
    if (redirected <= 0) {
        return raw(inv, type, count, vars, slot, strict, cert, uncert, autoCommit)
    }

    val toInv = count - redirected
    val result =
        if (toInv > 0) {
            val invResult = raw(inv, type, toInv, vars, slot, strict, cert, uncert, false)
            if (invResult.failure) {
                return invResult
            }
            invResult.withCounts(count, redirected + invResult.completed()).also {
                it.commitInterceptor = invResult.commitInterceptor
            }
        } else {
            virtualOnlyTransactionResult(count, autoCommit = false)
        }
    result.storeOnCommit {
        val stored = storage.storeIncoming(this, inv, type, redirected)
        check(stored == redirected) { "Storage took $stored of $type, $redirected were expected." }
    }
    if (autoCommit) {
        result.commitAll()
    }
    return result
}

private fun TransactionResultList<InvObj>.storeOnCommit(store: () -> Unit) {
    val interceptor = commitInterceptor
    commitInterceptor = { inventories, commit ->
        if (interceptor == null) commit() else interceptor(inventories, commit)
        store()
    }
}

private fun virtualOnlyTransactionResult(
    count: Int,
    autoCommit: Boolean,
    completed: Int = count,
): TransactionResultList<InvObj> {
    val result =
        TransactionResultList<InvObj>(
            output = { null },
            inventories = emptyList(),
            results = listOf(TransactionResult.Ok(requested = count, completed = completed)),
        )
    if (autoCommit) {
        result.commitAll()
    }
    return result
}

private fun TransactionResultList<InvObj>.withCounts(
    requested: Int,
    completed: Int,
): TransactionResultList<InvObj> =
    TransactionResultList(
        output = output,
        inventories = inventories,
        results = listOf(TransactionResult.Ok(requested = requested, completed = completed)),
        err = err,
    )
