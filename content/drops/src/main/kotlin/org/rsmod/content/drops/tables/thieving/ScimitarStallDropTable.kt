package org.rsmod.content.drops.tables.thieving

import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val scimitarStallDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Scimitar Stall (Thieving)",
    locs = locs("loc.mm_stall_scimitar"),
    mainTable = rsPlayerWeightedTable(total = 40) {
        name("Scimitar Stall (Thieving)")
        23 weight "obj.iron_scimitar" count 1
        13 weight "obj.steel_scimitar" count 1
        3 weight "obj.mithril_scimitar" count 1
        1 weight "obj.adamant_scimitar" count 1
    },
)
