package org.rsmod.api.droptable

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.Rollable
import dtx.core.RollableHooks
import dtx.core.Single
import dtx.core.flattenToList
import dtx.core.rollableHooks
import dtx.core.singleRollable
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
    if (drop.killCondition == null && drop.bonusDrops.isEmpty()) {
        return Single(drop)
    }
    return conditionalDropRollable(drop)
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
        result(drop)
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
        result(drop)
    }

/** Rolls this [rolls] times with every amount times [multiplier], and gives [also] alongside. */
public fun Rollable<Player, DropRollItem>.combined(
    rolls: Int = 1,
    multiplier: Int = 1,
    also: List<DropRollItem> = emptyList(),
): Rollable<Player, DropRollItem> = CombinedDrop(this, rolls, multiplier, also.map(::dropRollable))

private class CombinedDrop(
    private val base: Rollable<Player, DropRollItem>,
    private val rolls: Int,
    private val multiplier: Int,
    private val also: List<Rollable<Player, DropRollItem>>,
) : Rollable<Player, DropRollItem>, RollableHooks<Player, DropRollItem> by RollableHooks.Default() {
    init {
        require(rolls > 0) { "rolls must be positive." }
        require(multiplier > 0) { "multiplier must be positive." }
    }

    override fun includeInRoll(onTarget: Player, otherArgs: ArgMap): Boolean =
        base.includeInRoll(onTarget, otherArgs)

    override fun selectResult(target: Player, otherArgs: ArgMap): RollResult<DropRollItem> {
        val rolled = List(rolls) { base.roll(target, otherArgs) }.flattenToList().results
        val extras =
            also.filter { it.includeInRoll(target, otherArgs) }.map { it.roll(target, otherArgs) }
        return RollResult.ListOf(rolled.map(::multiply) + extras.flattenToList().results)
    }

    private fun multiply(drop: DropRollItem): DropRollItem =
        if (multiplier == 1) {
            drop
        } else {
            drop.copy(
                count = drop.count.first * multiplier..drop.count.last * multiplier,
                countChoices = drop.countChoices?.map { it * multiplier },
            )
        }
}

public fun nothing(): Rollable<Player, DropRollItem> = dropRollable(nothingDrop(includeWhen = { true }))

public fun ringNothing(): Rollable<Player, DropRollItem> = dropRollable(nothingDrop())
