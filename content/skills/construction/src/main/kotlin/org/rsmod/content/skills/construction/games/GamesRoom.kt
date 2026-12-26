package org.rsmod.content.skills.construction.games

import kotlin.random.Random
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.construction.ConstructionPrizeRewardRow

object GamesRoom {
    private const val PRIZE_KEY = "obj.poh_prize_key"

    fun ProtectedAccess.awardPrizeKey() {
        player.invAdd(inv, PRIZE_KEY, 1)
        mes("You have won a prize key!")
    }

    fun ProtectedAccess.openPrizeChest(tier: Int) {
        if (inv.count(PRIZE_KEY) <= 0) {
            mes("You need a prize key to open this chest.")
            return
        }
        val rewards = ConstructionPrizeRewardRow.all().filter { it.chestTier == tier }
        if (rewards.isEmpty()) {
            return
        }
        val totalWeight = rewards.sumOf { it.weight }
        if (totalWeight <= 0) {
            return
        }
        var roll = Random.nextInt(totalWeight)
        val chosen = rewards.first { roll -= it.weight; roll < 0 }
        val qty =
            if (chosen.maxQty > chosen.minQty) {
                Random.nextInt(chosen.minQty, chosen.maxQty + 1)
            } else {
                chosen.minQty
            }
        invDel(inv, PRIZE_KEY, 1)
        player.invAdd(inv, chosen.rewardObj, qty)
        mes("You unlock the chest and find a reward inside.")
    }
}
