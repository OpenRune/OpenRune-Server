package org.rsmod.content.other.treasuretrails

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.resolveObj
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.player.protect.ProtectedAccess

data class CasketReward(val obj: String, val count: Int)

object CasketRoll {
    private val COMPANIONS =
        mapOf(
            "obj.cert_4dose2attack" to
                listOf(
                    CasketReward("obj.cert_4dose2strength", 5),
                    CasketReward("obj.cert_4dose2defense", 5),
                )
        )

    fun ProtectedAccess.rollCasket(difficulty: Int): List<CasketReward> {
        val table = CasketTables.forDifficulty(difficulty) ?: return emptyList()
        val rewards =
            when (val result = table.roll(player, ArgMap()).flatten()) {
                is RollResult.Single -> listOfNotNull(reward(result.result))
                is RollResult.ListOf -> result.results.mapNotNull { reward(it) }
                else -> emptyList()
            }
        return rewards.flatMap { reward -> listOf(reward) + COMPANIONS[reward.obj].orEmpty() }
    }

    private fun ProtectedAccess.reward(drop: DropRollItem): CasketReward? {
        if (drop.isNothing || !drop.condition(player)) return null
        val obj = drop.resolveObj(player) ?: return null
        return CasketReward(obj, drop.rollCount(random))
    }
}
