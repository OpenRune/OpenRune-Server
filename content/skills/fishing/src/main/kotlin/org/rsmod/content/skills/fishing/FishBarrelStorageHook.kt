package org.rsmod.content.skills.fishing

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.inv.storage.PlayerItemStorageContext
import org.rsmod.api.inv.storage.PlayerItemStorageHook

@Singleton
class FishBarrelStorageHook @Inject constructor() : PlayerItemStorageHook {
    override fun storeName(ctx: PlayerItemStorageContext): String = "fish_barrel"

    override fun shouldProcess(ctx: PlayerItemStorageContext): Boolean =
        ctx.inventory === ctx.player.inv && FishBarrel.takesIncoming(ctx.player, ctx.itemInternal)

    override fun contains(ctx: PlayerItemStorageContext): Int = 0

    override fun remove(ctx: PlayerItemStorageContext, amount: Int): Int = 0

    override fun space(ctx: PlayerItemStorageContext): Int = FishBarrel.freeSpace(ctx.player)

    override fun add(ctx: PlayerItemStorageContext, amount: Int): Int {
        val added = minOf(amount, FishBarrel.freeSpace(ctx.player))
        FishBarrel.deposit(ctx.player, ctx.itemInternal, added)
        return added
    }
}
