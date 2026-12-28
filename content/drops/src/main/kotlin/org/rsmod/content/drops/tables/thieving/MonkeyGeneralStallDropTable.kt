package org.rsmod.content.drops.tables.thieving

import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val monkeyGeneralStallDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Monkey General Stall (Thieving)",
    locs = locs("loc.mm_stall_general"),
    mainTable = rsPlayerWeightedTable(total = 3) {
        name("Monkey General Stall (Thieving)")
        1 weight "obj.pot_empty" count 1
        1 weight "obj.hammer" count 1
        1 weight "obj.tinderbox" count 1
    },
)
