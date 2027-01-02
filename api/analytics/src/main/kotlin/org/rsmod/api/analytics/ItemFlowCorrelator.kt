package org.rsmod.api.analytics

/**
 * Pairs same-tick inventory, ground, and trade mutations into provenance movements.
 *
 * Unpaired gains become creations and unpaired losses become destructions. Call [flush] at the
 * end of the game cycle so drop/pickup/trade events that fire in either order can still match.
 */
class ItemFlowCorrelator {
    private val invChanges = ArrayList<InvChange>()
    private val groundSpawns = ArrayList<GroundChange>()
    private val groundRemoves = ArrayList<GroundChange>()
    private val trades = ArrayList<TradeMove>()

    fun invChange(
        characterId: Int,
        container: String,
        itemId: Int,
        delta: Int,
        x: Int,
        z: Int,
        plane: Int,
        worldType: String = "main",
        actionId: Long = 0,
    ) {
        if (delta == 0) return
        invChanges +=
            InvChange(characterId, container, itemId, delta, x, z, plane, worldType, actionId)
    }

    fun groundSpawn(
        ownerCharacterId: Int?,
        container: String,
        itemId: Int,
        quantity: Int,
        x: Int,
        z: Int,
        plane: Int,
        worldType: String = "main",
    ) {
        if (quantity <= 0) return
        groundSpawns +=
            GroundChange(
                ownerCharacterId,
                container,
                itemId,
                quantity,
                "GROUND_SPAWN",
                x,
                z,
                plane,
                worldType,
            )
    }

    fun groundRemove(
        container: String,
        itemId: Int,
        quantity: Int,
        reason: String,
        x: Int,
        z: Int,
        plane: Int,
        worldType: String = "main",
        actorCharacterId: Int? = null,
    ) {
        if (quantity <= 0) return
        groundRemoves +=
            GroundChange(
                actorCharacterId,
                container,
                itemId,
                quantity,
                reason,
                x,
                z,
                plane,
                worldType,
            )
    }

    fun trade(
        fromCharacterId: Int,
        toCharacterId: Int,
        itemId: Int,
        quantity: Int,
        worldType: String = "main",
    ) {
        if (quantity <= 0) return
        trades += TradeMove(fromCharacterId, toCharacterId, itemId, quantity, worldType)
    }

    fun flush(): List<ItemFlowEvent> {
        val events = ArrayList<ItemFlowEvent>()
        val gains = invChanges.filter { it.delta > 0 }.map { Qty(it, it.delta) }.toMutableList()
        val losses = invChanges.filter { it.delta < 0 }.map { Qty(it, -it.delta) }.toMutableList()

        for (trade in trades) {
            val source = "inv:${trade.worldType}:${trade.fromCharacterId}:inv.tradeoffer"
            val dest = "inv:${trade.worldType}:${trade.toCharacterId}:inv.inv"
            takeMatching(gains, trade.toCharacterId, dest, trade.itemId, trade.quantity)
            takeMatchingLoss(losses, trade.fromCharacterId, source, trade.itemId, trade.quantity)
            events +=
                ItemFlowEvent(
                    characterId = trade.toCharacterId,
                    eventType = "ITEM_MOVE",
                    itemId = trade.itemId,
                    quantity = trade.quantity,
                    sourceContainer = source,
                    destinationContainer = dest,
                    movementType = "TRADE",
                    originType = "PLAYER_TRADE",
                    worldType = trade.worldType,
                )
        }

        pairSameItemTransfers(losses, gains, events)
        pairTransforms(losses, gains, events)
        pairDrops(losses, events)
        pairPickups(gains, events)

        for (loss in losses) {
            if (loss.remaining <= 0) continue
            events +=
                ItemFlowEvent(
                    characterId = loss.change.characterId,
                    eventType = "ITEM_DELTA",
                    itemId = loss.change.itemId,
                    quantity = loss.remaining,
                    sourceContainer = loss.change.container,
                    destinationContainer = null,
                    movementType = "DESTROYED",
                    originType = null,
                    x = loss.change.x,
                    z = loss.change.z,
                    plane = loss.change.plane,
                    worldType = loss.change.worldType,
                )
        }
        for (gain in gains) {
            if (gain.remaining <= 0) continue
            events +=
                ItemFlowEvent(
                    characterId = gain.change.characterId,
                    eventType = "ITEM_DELTA",
                    itemId = gain.change.itemId,
                    quantity = gain.remaining,
                    sourceContainer = null,
                    destinationContainer = gain.change.container,
                    movementType = "CREATED",
                    originType = "GAME_MECHANIC",
                    x = gain.change.x,
                    z = gain.change.z,
                    plane = gain.change.plane,
                    worldType = gain.change.worldType,
                )
        }
        for (spawn in groundSpawns) {
            events +=
                ItemFlowEvent(
                    characterId = spawn.ownerCharacterId,
                    eventType = "GROUND_SPAWN",
                    itemId = spawn.itemId,
                    quantity = spawn.quantity,
                    sourceContainer = null,
                    destinationContainer = spawn.container,
                    movementType = "GROUND_SPAWN",
                    originType = "NPC_DROP",
                    x = spawn.x,
                    z = spawn.z,
                    plane = spawn.plane,
                    worldType = spawn.worldType,
                )
        }
        for (remove in groundRemoves) {
            events +=
                ItemFlowEvent(
                    characterId = remove.ownerCharacterId,
                    eventType = "GROUND_DESPAWN",
                    itemId = remove.itemId,
                    quantity = remove.quantity,
                    sourceContainer = remove.container,
                    destinationContainer = null,
                    movementType = remove.reason,
                    originType = null,
                    x = remove.x,
                    z = remove.z,
                    plane = remove.plane,
                    worldType = remove.worldType,
                )
        }

        invChanges.clear()
        groundSpawns.clear()
        groundRemoves.clear()
        trades.clear()
        return events
    }

    private fun pairSameItemTransfers(
        losses: MutableList<Qty<InvChange>>,
        gains: MutableList<Qty<InvChange>>,
        events: MutableList<ItemFlowEvent>,
    ) {
        for (loss in losses) {
            if (loss.remaining <= 0) continue
            for (gain in gains) {
                if (gain.remaining <= 0) continue
                if (loss.change.characterId != gain.change.characterId) continue
                if (loss.change.itemId != gain.change.itemId) continue
                if (loss.change.container == gain.change.container) continue
                if (loss.change.worldType != gain.change.worldType) continue
                val qty = minOf(loss.remaining, gain.remaining)
                loss.remaining -= qty
                gain.remaining -= qty
                events +=
                    ItemFlowEvent(
                        characterId = loss.change.characterId,
                        eventType = "ITEM_MOVE",
                        itemId = loss.change.itemId,
                        quantity = qty,
                        sourceContainer = loss.change.container,
                        destinationContainer = gain.change.container,
                        movementType = movementFor(loss.change.container, gain.change.container),
                        originType = null,
                        x = gain.change.x,
                        z = gain.change.z,
                        plane = gain.change.plane,
                        worldType = loss.change.worldType,
                    )
                if (loss.remaining <= 0) break
            }
        }
    }

    private fun pairTransforms(
        losses: MutableList<Qty<InvChange>>,
        gains: MutableList<Qty<InvChange>>,
        events: MutableList<ItemFlowEvent>,
    ) {
        for (loss in losses) {
            if (loss.remaining <= 0) continue
            if (loss.change.actionId == 0L) continue
            val match =
                gains.firstOrNull { gain ->
                    gain.remaining == loss.remaining &&
                        gain.change.characterId == loss.change.characterId &&
                        gain.change.itemId != loss.change.itemId &&
                        gain.change.actionId == loss.change.actionId &&
                        gain.change.worldType == loss.change.worldType
                } ?: continue
            val qty = loss.remaining
            loss.remaining = 0
            match.remaining = 0
            events +=
                ItemFlowEvent(
                    characterId = loss.change.characterId,
                    eventType = "ITEM_TRANSFORM",
                    itemId = match.change.itemId,
                    quantity = qty,
                    sourceContainer = loss.change.container,
                    destinationContainer = match.change.container,
                    movementType = "TRANSFORMED",
                    originType = null,
                    inputItemId = loss.change.itemId,
                    x = match.change.x,
                    z = match.change.z,
                    plane = match.change.plane,
                    worldType = loss.change.worldType,
                )
        }
    }

    private fun pairDrops(losses: MutableList<Qty<InvChange>>, events: MutableList<ItemFlowEvent>) {
        val unmatched = ArrayList<GroundChange>()
        for (spawn in groundSpawns) {
            var remaining = spawn.quantity
            if (spawn.ownerCharacterId != null) {
                for (loss in losses) {
                    if (remaining <= 0) break
                    if (loss.remaining <= 0) continue
                    if (loss.change.characterId != spawn.ownerCharacterId) continue
                    if (loss.change.itemId != spawn.itemId) continue
                    if (loss.change.worldType != spawn.worldType) continue
                    val qty = minOf(loss.remaining, remaining)
                    loss.remaining -= qty
                    remaining -= qty
                    events +=
                        ItemFlowEvent(
                            characterId = spawn.ownerCharacterId,
                            eventType = "ITEM_MOVE",
                            itemId = spawn.itemId,
                            quantity = qty,
                            sourceContainer = loss.change.container,
                            destinationContainer = spawn.container,
                            movementType = "GROUND_DROP",
                            originType = "PLAYER_DROP",
                            x = spawn.x,
                            z = spawn.z,
                            plane = spawn.plane,
                            worldType = spawn.worldType,
                        )
                }
            }
            if (remaining > 0) {
                unmatched += spawn.copy(quantity = remaining)
            }
        }
        groundSpawns.clear()
        groundSpawns.addAll(unmatched)
    }

    private fun pairPickups(gains: MutableList<Qty<InvChange>>, events: MutableList<ItemFlowEvent>) {
        val unmatched = ArrayList<GroundChange>()
        for (remove in groundRemoves) {
            var remaining = remove.quantity
            val actor = remove.ownerCharacterId
            if (remove.reason == "GROUND_PICKUP" && actor != null) {
                for (gain in gains) {
                    if (remaining <= 0) break
                    if (gain.remaining <= 0) continue
                    if (gain.change.itemId != remove.itemId) continue
                    if (gain.change.characterId != actor) continue
                    if (gain.change.worldType != remove.worldType) continue
                    val qty = minOf(gain.remaining, remaining)
                    gain.remaining -= qty
                    remaining -= qty
                    events +=
                        ItemFlowEvent(
                            characterId = gain.change.characterId,
                            eventType = "ITEM_MOVE",
                            itemId = remove.itemId,
                            quantity = qty,
                            sourceContainer = remove.container,
                            destinationContainer = gain.change.container,
                            movementType = "GROUND_PICKUP",
                            originType = null,
                            x = remove.x,
                            z = remove.z,
                            plane = remove.plane,
                            worldType = remove.worldType,
                        )
                }
            }
            if (remaining > 0) {
                unmatched += remove.copy(quantity = remaining)
            }
        }
        groundRemoves.clear()
        groundRemoves.addAll(unmatched)
    }

    private fun takeMatching(
        gains: MutableList<Qty<InvChange>>,
        characterId: Int,
        container: String,
        itemId: Int,
        quantity: Int,
    ) {
        var remaining = quantity
        for (gain in gains) {
            if (remaining <= 0) return
            if (gain.remaining <= 0) continue
            if (gain.change.characterId != characterId) continue
            if (gain.change.itemId != itemId) continue
            if (gain.change.container != container) continue
            val qty = minOf(gain.remaining, remaining)
            gain.remaining -= qty
            remaining -= qty
        }
    }

    private fun takeMatchingLoss(
        losses: MutableList<Qty<InvChange>>,
        characterId: Int,
        container: String,
        itemId: Int,
        quantity: Int,
    ) {
        var remaining = quantity
        for (loss in losses) {
            if (remaining <= 0) return
            if (loss.remaining <= 0) continue
            if (loss.change.characterId != characterId) continue
            if (loss.change.itemId != itemId) continue
            if (loss.change.container != container) continue
            val qty = minOf(loss.remaining, remaining)
            loss.remaining -= qty
            remaining -= qty
        }
    }

    private fun movementFor(source: String, dest: String): String =
        when {
            dest.contains("inv.bank") -> "BANK_DEPOSIT"
            source.contains("inv.bank") -> "BANK_WITHDRAWAL"
            dest.contains(":virt:") || dest.startsWith("virt:") -> "VIRTUAL_DEPOSIT"
            source.contains(":virt:") || source.startsWith("virt:") -> "VIRTUAL_WITHDRAWAL"
            dest.contains("inv.worn") || source.contains("inv.worn") -> "INVENTORY_TRANSFER"
            else -> "INVENTORY_TRANSFER"
        }

    private data class InvChange(
        val characterId: Int,
        val container: String,
        val itemId: Int,
        val delta: Int,
        val x: Int,
        val z: Int,
        val plane: Int,
        val worldType: String,
        val actionId: Long,
    )

    private data class GroundChange(
        val ownerCharacterId: Int?,
        val container: String,
        val itemId: Int,
        val quantity: Int,
        val reason: String,
        val x: Int,
        val z: Int,
        val plane: Int,
        val worldType: String,
    )

    private data class TradeMove(
        val fromCharacterId: Int,
        val toCharacterId: Int,
        val itemId: Int,
        val quantity: Int,
        val worldType: String,
    )

    private class Qty<T>(val change: T, var remaining: Int)
}

data class ItemFlowEvent(
    val characterId: Int?,
    val eventType: String,
    val itemId: Int,
    val quantity: Int,
    val sourceContainer: String?,
    val destinationContainer: String?,
    val movementType: String,
    val originType: String?,
    val inputItemId: Int? = null,
    val x: Int? = null,
    val z: Int? = null,
    val plane: Int? = null,
    val worldType: String = "main",
)
