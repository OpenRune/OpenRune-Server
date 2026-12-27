package org.rsmod.content.drops.tables.shared

import dtx.core.Single
import dtx.impl.chance.RateBoostChanceRollable
import org.rsmod.api.droptable.DropChanceTableScope
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.game.entity.Player

private const val BOUNTY_MULTIPLIER = 2.0

/** A sea creature's unique at 1 in [denominator], twice as common on a bounty that still wants parts. */
public fun DropChanceTableScope.bountyUnique(denominator: Int, obj: String) {
    onBuilder {
        addEntry(
            RateBoostChanceRollable<Player, DropRollItem>(
                numerator = 1,
                denominator = denominator,
                rollable = Single(DropRollItem(obj, 1..1)),
                multiplier = { _, args -> if (args[KillRollContext.activeBounty]) BOUNTY_MULTIPLIER else 1.0 },
            )
        )
    }
}
