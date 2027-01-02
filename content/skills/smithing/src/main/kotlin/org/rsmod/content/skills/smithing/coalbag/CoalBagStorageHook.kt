package org.rsmod.content.skills.smithing.coalbag

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.inv.storage.PlayerItemStorageContext
import org.rsmod.api.inv.storage.PlayerItemStorageHook

@Singleton
internal class CoalBagStorageHook @Inject constructor() : PlayerItemStorageHook {
    override fun storeName(ctx: PlayerItemStorageContext): String = "coal_bag"

    override fun contains(ctx: PlayerItemStorageContext): Int = CoalBag.storedAmount(ctx.player)

    override fun remove(ctx: PlayerItemStorageContext, amount: Int): Int =
        CoalBag.removeStored(ctx.player, amount)

    override fun space(ctx: PlayerItemStorageContext): Int =
        if (CoalBag.shouldInterceptIncoming(ctx.player)) CoalBag.freeSpace(ctx.player) else 0

    override fun add(ctx: PlayerItemStorageContext, amount: Int): Int {
        if (!CoalBag.shouldInterceptIncoming(ctx.player)) return 0
        return CoalBag.depositUpTo(ctx.player, amount)
    }

    override fun shouldProcess(ctx: PlayerItemStorageContext): Boolean =
        CoalBag.isCoal(ctx.itemInternal) &&
            ctx.inventory === ctx.player.inv &&
            CoalBag.isInInventory(ctx.player)
}
