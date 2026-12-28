package org.rsmod.content.drops.tables.thieving

import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val rockCakeCounterDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Counter (Thieving)",
    locs = locs("loc.rockcounter_withcakes"),
    guaranteed = rsPlayerGuaranteedTable {
        "obj.rockcake" count 1
    },
)
