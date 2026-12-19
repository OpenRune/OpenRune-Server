package org.rsmod.content.raids.tob.raid

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

/**
 * Wiki: when the whole party dies, everyone loses their unprotected items, untradeables included,
 * to the storage chest at Ver Sinhaza; they cost 100,000 coins to unlock. Each wipe replaces what
 * the chest held before, and dying anywhere else before claiming them loses them for good.
 */
@Singleton
class TobRetrieval @Inject constructor(private val drops: PlayerDeathDrops) {
    fun store(player: Player, protectItem: Boolean): Boolean {
        val chest = player.tobRetrieval
        chest.fillNulls()
        player.tobRetrievalLocked = 0
        val carried = player.inv.filterNotNull { true } + player.worn.filterNotNull { true }
        if (carried.isEmpty()) return false

        val rules =
            PlayerDeathDrops.DeathDropRules(
                isUIM = player.gamemode == PlayerGamemode.ULTIMATE_IRONMAN
            )
        val result = drops.selectDrops(carried, rules, handling(protectItem))
        val lost = result.lostTradeable + result.lostUntradeable + result.supplyPile

        player.inv.fillNulls()
        player.worn.fillNulls()
        for (obj in result.kept) {
            val slot = player.inv.objs.indexOfFirst { it == null }
            if (slot >= 0) player.inv[slot] = obj
        }
        player.rebuildAppearance()

        for (obj in lost) {
            player.invAdd(chest, obj.id, obj.count, obj.vars, strict = false)
        }
        if (chest.isEmpty()) return false
        player.tobRetrievalLocked = 1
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

    companion object {
        const val INV = "inv.tob_retrieval"
        const val FEE = 100_000

        var Player.tobRetrievalLocked by intVarp("varp.tob_retrieval_locked")

        fun discard(player: Player) {
            val chest = player.invMap[INV] ?: return
            if (chest.isEmpty()) return
            chest.fillNulls()
            player.tobRetrievalLocked = 0
        }
        val Player.tobRetrieval: Inventory
            get() = invMap.getOrPut(INV)
    }
}
