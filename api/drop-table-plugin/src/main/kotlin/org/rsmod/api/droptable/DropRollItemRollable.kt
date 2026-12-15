package org.rsmod.api.droptable

import dtx.core.RollResult
import dtx.core.Rollable
import dtx.core.SingleRollableBuilder
import dtx.core.Single
import dtx.core.rollableHooks
import dtx.core.singleRollable
import dtx.rs.RollContribution
import org.rsmod.game.entity.Player

public fun dropRollable(drop: DropRollItem): Rollable<Player, DropRollItem> {
    if (drop.isNothing) {
        return Single(
            drop,
            rollableHooks {
                shouldInclude { player, _ -> drop.condition(player) }
            },
        )
    }
    if (drop.killCondition == null && drop.bonusDrops.isEmpty() && !drop.contributionCount) {
        return Single(drop)
    }
    return conditionalDropRollable(drop)
}

private fun SingleRollableBuilder<Player, DropRollItem>.scaledResult(drop: DropRollItem) {
    if (!drop.contributionCount) {
        result(drop)
        return
    }
    selectResult { _, otherArgs ->
        RollResult.Single(drop.scaledByContribution(RollContribution.shareOf(otherArgs)))
    }
}

public fun dropRollableWithPlayerCondition(drop: DropRollItem): Rollable<Player, DropRollItem> {
    if (drop.isNothing) {
        return dropRollable(drop)
    }
    return singleRollable {
        shouldInclude { player, otherArgs ->
            if (!drop.condition(player)) {
                return@shouldInclude false
            }
            val killCondition = drop.killCondition ?: return@shouldInclude true
            val npc = otherArgs[KillRollContext.npc] ?: return@shouldInclude false
            val areaChecker = otherArgs[KillRollContext.areaChecker] ?: return@shouldInclude false
            killCondition(player, npc, areaChecker)
        }
        scaledResult(drop)
    }
}

private fun conditionalDropRollable(drop: DropRollItem): Rollable<Player, DropRollItem> =
    singleRollable {
        shouldInclude { player, otherArgs ->
            if (!drop.condition(player)) {
                return@shouldInclude false
            }
            val killCondition = drop.killCondition ?: return@shouldInclude true
            val npc = otherArgs[KillRollContext.npc] ?: return@shouldInclude false
            val areaChecker = otherArgs[KillRollContext.areaChecker] ?: return@shouldInclude false
            killCondition(player, npc, areaChecker)
        }
        scaledResult(drop)
    }

public fun nothing(): Rollable<Player, DropRollItem> = dropRollable(nothingDrop(includeWhen = { true }))

public fun ringNothing(): Rollable<Player, DropRollItem> = dropRollable(nothingDrop())
