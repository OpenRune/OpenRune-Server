package org.rsmod.content.drops.tables.shared

import dtx.rs.RSWeightedTable
import dtx.rs.rsWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.game.entity.Player

public val treeHerbSeedDropTable: RSWeightedTable<Player, DropRollItem> = rsWeightedTable(total = 250) {
    name("Tree-herb seed drop table")
    30 weight DropRollItem("obj.ranarr_seed", 1)
    28 weight DropRollItem("obj.snapdragon_seed", 1)
    22 weight DropRollItem("obj.torstol_seed", 1)
    21 weight DropRollItem("obj.watermelon_seed", 15)
    20 weight DropRollItem("obj.willow_seed", 1)
    18 weight DropRollItem("obj.mahogany_seed", 1)
    18 weight DropRollItem("obj.maple_seed", 1)
    18 weight DropRollItem("obj.teak_seed", 1)
    18 weight DropRollItem("obj.yew_seed", 1)
    14 weight DropRollItem("obj.papaya_tree_seed", 1)
    11 weight DropRollItem("obj.magic_tree_seed", 1)
    10 weight DropRollItem("obj.palm_tree_seed", 1)
    8 weight DropRollItem("obj.spirit_tree_seed", 1)
    6 weight DropRollItem("obj.dragonfruit_tree_seed", 1)
    4 weight DropRollItem("obj.celastrus_tree_seed", 1)
    4 weight DropRollItem("obj.redwood_tree_seed", 1)
}
