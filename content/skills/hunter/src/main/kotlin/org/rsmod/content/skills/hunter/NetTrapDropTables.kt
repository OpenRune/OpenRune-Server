package org.rsmod.content.skills.hunter

import dtx.rs.RSWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

internal object NetTrapDropTables {
    fun salamander(tree: String, loot: List<Pair<String, Int>>): RSWeightedTable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = loot.sumOf { it.second }) {
            name("Net trap: $tree")
            for ((obj, weight) in loot) weight weight obj count 1
        }
}
