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
    if (slot != null || ignoreVirtualStorage) {
        return raw(inv, type, count, slot, strict, placehold, autoCommit)
    }
    val storage = cachedPlayerItemStorage
    if (!storage.isManaged(this, inv, type)) {
        return raw(inv, type, count, null, strict, placehold, autoCommit)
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
        return raw(inv, type, count, null, strict, placehold, autoCommit)
    }

    val before = if (!autoCommit && fromInv > 0) inv.objs.copyOf() else null
    val result =
        if (fromInv > 0) {
            val invResult = raw(inv, type, fromInv, null, true, placehold, false)
            if (invResult.failure) {
                return invResult
            }
            invResult.withCounts(count, fromInv + fromStorage)
        } else {
            invTransaction(inv, autoCommit = false) {
                execute { TransactionResult.Ok(count, fromStorage) }
            }
        }
    if (result.failure) {
        return result
    }

    result.wrapInventoryCommit { commit ->
        if (!autoCommit) {
            check(before == null || before.contentEquals(inv.objs)) {
                "Inventory changed before the deferred delete of $type."
            }
            check(storage.additionalCount(this, inv, type) >= fromStorage) {
                "Not enough $type in storage to commit the deferred delete."
            }
        }
        commit()
        debitVirtualStorage(inv, type, fromStorage)
    }
    if (autoCommit) {
        result.commitAll()
    }
    return result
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
            invResult.withCounts(count, redirected + invResult.completed())
        } else {
            TransactionResultList<InvObj>(
                output = { null },
                inventories = emptyList(),
                results = listOf(TransactionResult.Ok(count, count)),
            )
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

internal fun TransactionResultList<InvObj>.wrapInventoryCommit(action: (() -> Unit) -> Unit) {
    val interceptor = commitInterceptor
    commitInterceptor = { inventories, commit ->
        if (interceptor == null) action(commit) else interceptor(inventories) { action(commit) }
    }
}

internal fun Player.debitVirtualStorage(inv: Inventory, type: String, amount: Int) {
    val removed = cachedPlayerItemStorage.removeFromStorage(this, inv, type, amount)
    check(removed == amount) { "Storage gave $removed of $type, $amount were counted." }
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
    ).also { it.commitInterceptor = commitInterceptor }
