package org.rsmod.content.drops.tables.thieving

import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val monkeyFoodStallDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Monkey Food Stall (Thieving)",
    locs = locs("loc.mm_stall_food"),
    guaranteed = rsPlayerGuaranteedTable {
        "obj.banana" count 1
    },
)
