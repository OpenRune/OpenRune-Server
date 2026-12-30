package org.rsmod.content.drops.tables.shared

import dtx.rs.RSWeightedTable
import dtx.rs.rsWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.game.entity.Player

public val talismanDropTable: RSWeightedTable<Player, DropRollItem> = rsWeightedTable(total = 70) {
    name("Talisman drop table")
    10 weight DropRollItem("obj.air_talisman", 1)
    10 weight DropRollItem("obj.body_talisman", 1)
    10 weight DropRollItem("obj.earth_talisman", 1)
    10 weight DropRollItem("obj.fire_talisman", 1)
    10 weight DropRollItem("obj.mind_talisman", 1)
    10 weight DropRollItem("obj.water_talisman", 1)
    4 weight DropRollItem("obj.cosmic_talisman", 1)
    3 weight DropRollItem("obj.chaos_talisman", 1)
    3 weight DropRollItem("obj.nature_talisman", 1)
}
