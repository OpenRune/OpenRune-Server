package org.rsmod.content.raids.toa.raid

import kotlin.math.min
import org.rsmod.api.death.DeathInventoryNet
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.boolVarp
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

internal object ToaRetrieval {
    const val INV = "inv.toa_retrieval"
    private const val LEGACY_INV = "inv.gravestone"
    private const val GRAVE_COORD = "varp.gravestone_coord"

    var Player.retrievalLocked by intVarp("varp.toa_retrieval_locked")
    private var Player.legacyChestMigrated by boolVarp("varp.toa_retrieval_migrated")
    var Player.protectItemAtDeath by boolVarBit("varbit.toa_protect_item_at_death")
    val Player.retrievalChest: Inventory
        get() = invMap.getOrPut(INV)

    fun store(
        player: Player,
        drops: PlayerDeathDrops,
        prices: MarketPrices,
        protectItem: Boolean,
    ): Boolean {
        val carried = player.inv.filterNotNull { true } + player.worn.filterNotNull { true }
        val chest = player.retrievalChest
        player.retrievalLocked = 0
        if (carried.isEmpty()) {
            chest.fillNulls()
            return false
        }

        val rules =
            PlayerDeathDrops.DeathDropRules(
                isUIM = player.gamemode == PlayerGamemode.ULTIMATE_IRONMAN
            )
        val result = drops.selectDrops(carried, rules, handling(protectItem))
        val lost = result.lostTradeable + result.lostUntradeable + result.supplyPile

        val before = DeathInventoryNet.snapshot(player)
        DeathInventoryNet.unobserved {
            chest.fillNulls()
            player.inv.fillNulls()
            player.worn.fillNulls()
            for (obj in result.kept) {
                val slot = player.inv.objs.indexOfFirst { it == null }
                if (slot >= 0) player.inv.set(slot, obj)
            }
        }
        DeathInventoryNet.publishNet(player, before)
        player.rebuildAppearance()

        for (obj in lost) {
            player.invAdd(chest, obj.id, obj.count, obj.vars, strict = false)
        }
        if (chest.isEmpty()) return false
        if (fee(player, prices) > 0) player.retrievalLocked = 1
        return true
    }

    private fun handling(protectItem: Boolean): PlayerDeathHandling =
        PlayerDeathHandling(
            keepCount = PlayerDeathDrops.standardKeepCount(protectItem),
            dropReceiver = null,
            dropDuration = 0,
            revealDelay = 0,
            supplyPile = false,
            untradeableHandling = UntradeableHandling.DROP,
        )

    fun discard(player: Player) {
        val chest = player.invMap[INV] ?: return
        if (chest.isEmpty()) return
        chest.fillNulls()
        player.retrievalLocked = 0
    }

    /**
     * The chest used to share the player's grave inv. Objs there belong to the chest when no grave
     * stands, or when the chest is locked, which only storing objs in it does. With a grave standing
     * and no lock the two look the same, so the objs stay in the grave, where they can be looted.
     *
     * Runs once per save even with nothing to move: a grave that expired on the shared inv left the
     * lock set, which would otherwise claim the next grave's objs.
     */
    fun migrateLegacyChest(player: Player) {
        if (player.legacyChestMigrated) return
        player.legacyChestMigrated = true
        val legacy = player.invMap[LEGACY_INV] ?: return
        if (legacy.isEmpty() || player.invMap[INV]?.isNotEmpty() == true) return
        if (player.hasGrave() && player.retrievalLocked == 0) return
        val chest = player.retrievalChest
        for (slot in legacy.indices) {
            chest.set(slot, legacy[slot])
            legacy.set(slot, null)
        }
    }

    private fun Player.hasGrave(): Boolean {
        val coord = vars[GRAVE_COORD]
        return coord != 0 && coord != CoordGrid.NULL.packed
    }

    fun fee(player: Player, prices: MarketPrices): Int {
        var total = 0L
        for (obj in player.retrievalChest.filterNotNull { true }) {
            val type = getInvObj(obj)
            val value = (prices[type] ?: type.cost).toLong() * obj.count
            total +=
                when {
                    value >= TIER_3 -> FEE_3
                    value >= TIER_2 -> FEE_2
                    value >= TIER_1 -> FEE_1
                    else -> 0
                }
        }
        var fee = min(total, MAX_FEE).toInt()
        val discounted =
            player.gamemode != PlayerGamemode.NORMAL &&
                player.gamemode != PlayerGamemode.ULTIMATE_IRONMAN
        if (discounted) fee /= 2
        return fee
    }

    private const val TIER_1 = 100_000L
    private const val TIER_2 = 1_000_000L
    private const val TIER_3 = 10_000_000L
    private const val FEE_1 = 1_000L
    private const val FEE_2 = 10_000L
    private const val FEE_3 = 100_000L
    private const val MAX_FEE = 500_000L
}
