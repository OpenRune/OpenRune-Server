package org.rsmod.content.drops.tables.shared

import dtx.rs.RSWeightedTable
import dtx.rs.rsWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.game.entity.Player

public val allotmentSeedDropTable: RSWeightedTable<Player, DropRollItem> =
    rsWeightedTable(total = 128) {
        name("Allotment seed drop table")
        64 weight DropRollItem("obj.potato_seed", 1..4)
        32 weight DropRollItem("obj.onion_seed", 1..3)
        16 weight DropRollItem("obj.cabbage_seed", 1..3)
        8 weight DropRollItem("obj.tomato_seed", 1..2)
        4 weight DropRollItem("obj.sweetcorn_seed", 1..2)
        2 weight DropRollItem("obj.strawberry_seed", 1)
        1 weight DropRollItem("obj.watermelon_seed", 1)
        1 weight DropRollItem("obj.snape_grass_seed", 1)
    }
