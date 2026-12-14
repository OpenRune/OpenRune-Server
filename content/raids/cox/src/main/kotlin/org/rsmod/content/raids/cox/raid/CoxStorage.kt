package org.rsmod.content.raids.cox.raid

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.InvScope
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

/**
 * The raid's storage units (tsps `Storage.ChambersOfXeric.js`).
 *
 * Wiki (Chambers of Xeric, Storage units; Tiny storage unit): a tiny unit holds 25 personal items.
 * Upgrades are shared by every unit in the raid: small (Construction 30), medium (60), large (90),
 * massive (99), two mallignum root planks a tier, 150 XP and 100 points a tier; building straight
 * to a higher tier costs the planks of the tiers below. Personal / shared space: 30 / 250, 60 /
 * 500, 90 / 1,000, 120 / 1,500. A hammer is needed. The shared storage only takes the raid's items
 * (cache enum 1666); kindling can't be stored. Items left in a private storage are kept and taken
 * out at the unit on Mount Quidamortem, which must be emptied before entering again; raid items
 * never leave. Ultimate Ironmen can build but not store. Cache script raids_storage_shared_warning:
 * an Ironman can't take back what was donated unless they set out on the raid alone.
 */
object CoxStorage {
    const val PRIVATE_STORE = "inv.raids_privatestorage"
    const val SHARED_STORE = "inv.raids_sharedstorage"

    class Tier(val loc: String, val level: Int, val personal: Int, val shared: Int)

    val TIERS =
        listOf(
            Tier("loc.raids_storage_hotspot", 0, 25, 0),
            Tier("loc.raids_storage_1", 30, 30, 250),
            Tier("loc.raids_storage_2", 60, 60, 500),
            Tier("loc.raids_storage_3", 90, 90, 1000),
            Tier("loc.raids_storage_4", 99, 120, 1500),
        )
    const val PLANKS_PER_TIER = 2
    const val XP_PER_TIER = 150.0
    const val POINTS_PER_TIER = 100

    val Player.coxPrivateStore: Inventory
        get() = invMap.getOrPut(PRIVATE_STORE)

    fun newSharedStore(): Inventory {
        val template =
            checkNotNull(ServerCacheManager.getInventory(SHARED_STORE.asRSCM(RSCMType.INV)))
        val type = template.copy(scope = InvScope.Shared)
        return Inventory(type, arrayOfNulls(type.size))
    }

    /**
     * How many of [count] of an obj fit in [store] while it holds no more than [capacity] slots:
     * a stackable joins its own stack (up to the stack cap) or takes one free slot, anything else
     * takes a slot each.
     */
    fun room(store: Inventory, capacity: Int, obj: Int, stackable: Boolean, count: Int): Int {
        if (count <= 0) return 0
        val free = (minOf(capacity, store.size) - store.occupiedSpace()).coerceAtLeast(0)
        if (!stackable) return minOf(count, free)
        val existing = store.firstOrNull { it?.id == obj }
        if (existing != null) return minOf(count, Int.MAX_VALUE - existing.count)
        return if (free > 0) count else 0
    }

    /** Raid-only items never leave the chambers: they are gone from the store once outside. */
    fun clearRaidItems(store: Inventory, raidItems: Set<Int>): Int {
        var cleared = 0
        for (slot in store.indices) {
            val obj: InvObj = store[slot] ?: continue
            if (obj.id in raidItems) {
                store[slot] = null
                cleared++
            }
        }
        return cleared
    }
}
