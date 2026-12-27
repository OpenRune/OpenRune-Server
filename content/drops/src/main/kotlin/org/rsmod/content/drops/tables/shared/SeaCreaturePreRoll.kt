package org.rsmod.content.drops.tables.shared

import dtx.core.RollResult
import dtx.core.SingleByFun
import dtx.impl.chance.RateBoostChanceRollable
import org.rsmod.api.droptable.DropChanceTableScope
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.game.entity.Player

/**
 * A sea creature's pre-roll at 1 in [denominator], scaled by the player's share of the damage. On a
 * bounty that still wants parts it is 1 in [bountyDenominator] and gives [bountyCount].
 */
public fun DropChanceTableScope.seaCreaturePreRoll(
    denominator: Int,
    obj: String,
    count: IntRange = 1..1,
    bountyDenominator: Int = denominator,
    bountyCount: IntRange = count,
) {
    val usual = DropRollItem(obj, count)
    val bounty = DropRollItem(obj, bountyCount)
    val boost = denominator.toDouble() / bountyDenominator
    onBuilder {
        addEntry(
            RateBoostChanceRollable<Player, DropRollItem>(
                numerator = 1,
                denominator = denominator,
                rollable =
                    SingleByFun({ _, args ->
                        RollResult.Single(if (args[KillRollContext.activeBounty]) bounty else usual)
                    }),
                multiplier = { _, args ->
                    args[KillRollContext.damageShare] * if (args[KillRollContext.activeBounty]) boost else 1.0
                },
            )
        )
    }
}
