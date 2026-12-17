package org.rsmod.content.skills.woodcutting.forestry

import jakarta.inject.Inject
import org.rsmod.api.inv.storage.PlayerItemStorageContext
import org.rsmod.api.inv.storage.PlayerItemStorageHook
import org.rsmod.api.invtx.invDel

class ForestryKitStorageHook @Inject constructor() : PlayerItemStorageHook {
    override fun shouldProcess(ctx: PlayerItemStorageContext): Boolean =
        (ctx.itemInternal == ForestryKit.RATION || ctx.itemInternal == ForestryKit.ATTACHMENT) &&
            ctx.inventory === ctx.player.inv &&
            ForestryKit.hasAccess(ctx.player)

    override fun contains(ctx: PlayerItemStorageContext): Int {
        val kit = ctx.player.invMap[ForestryKit.INVENTORY] ?: return 0
        // Inventory.count adds the two counts as Int.
        val room = Int.MAX_VALUE - ctx.inventory.physicalCount(ctx.itemInternal)
        return minOf(kit.physicalCount(ctx.itemInternal), room)
    }

    override fun remove(ctx: PlayerItemStorageContext, amount: Int): Int {
        val kit = ctx.player.invMap[ForestryKit.INVENTORY] ?: return 0
        val take = minOf(amount, kit.physicalCount(ctx.itemInternal))
        if (take <= 0) return 0
        return ctx.player.invDel(kit, ctx.itemInternal, take, ignoreVirtualStorage = true).completed()
    }

    override fun add(ctx: PlayerItemStorageContext, amount: Int): Int = 0
}
