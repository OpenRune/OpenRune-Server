package org.rsmod.content.skills.hunter

import dtx.rs.RSWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

internal object CrabTrapDropTables {
    fun crabs(catches: Collection<String>): RSWeightedTable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = catches.size) {
            name("Crab trap")
            // UNVERIFIED: each variety of rainbow crab is as likely (guess)
            for (crab in catches) 1 weight crab count 1
        }
}
