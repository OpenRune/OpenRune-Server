package org.rsmod.content.other.itemcontainers

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.inv.storage.PlayerItemStorageContext
import org.rsmod.api.inv.storage.PlayerItemStorageHook
import org.rsmod.api.player.output.mes

/** Puts incoming storable objs straight into an open container that has room for them. */
@Singleton
class ItemContainerStorageHook @Inject constructor() : PlayerItemStorageHook {
    override fun storeName(ctx: PlayerItemStorageContext): String? =
        ItemContainers.openAccepting(ctx.player, ctx.itemInternal)?.storeName()

    override fun shouldProcess(ctx: PlayerItemStorageContext): Boolean =
        ctx.inventory === ctx.player.inv &&
            ItemContainers.openAccepting(ctx.player, ctx.itemInternal) != null

    override fun contains(ctx: PlayerItemStorageContext): Int = 0

    override fun remove(ctx: PlayerItemStorageContext, amount: Int): Int = 0

    override fun space(ctx: PlayerItemStorageContext): Int {
        val container = ItemContainers.openAccepting(ctx.player, ctx.itemInternal) ?: return 0
        val slot = container.slot(ctx.itemInternal) ?: return 0
        return container.freeSpace(ctx.player, slot)
    }

    override fun add(ctx: PlayerItemStorageContext, amount: Int): Int {
        val container = ItemContainers.openAccepting(ctx.player, ctx.itemInternal) ?: return 0
        val slot = container.slot(ctx.itemInternal) ?: return 0
        val added = container.add(ctx.player, slot, amount)
        if (added > 0) {
            val name = ItemContainers.name(container.closed)
            ctx.player.mes("You put it straight into your open $name.")
        }
        return added
    }
}
