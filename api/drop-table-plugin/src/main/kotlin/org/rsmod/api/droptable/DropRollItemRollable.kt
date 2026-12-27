package org.rsmod.api.droptable

import dtx.core.Rollable
import dtx.core.singleRollable
import org.rsmod.game.entity.Player

/** Leaves the drop out of the roll while its conditions do not hold. */
public fun dropRollable(drop: DropRollItem): Rollable<Player, DropRollItem> =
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

public fun nothing(): Rollable<Player, DropRollItem> = dropRollable(nothingDrop(includeWhen = { true }))

public fun ringNothing(): Rollable<Player, DropRollItem> = dropRollable(nothingDrop())
