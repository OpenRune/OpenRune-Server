package org.rsmod.content.drops.tables.thieving

import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val magicStallDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Magic Stall (Thieving)",
    locs = locs("loc.mm_stall_magic"),
    mainTable = rsPlayerWeightedTable(total = 20) {
        name("Magic Stall (Thieving)")
        6 weight "obj.airrune" count 1
        6 weight "obj.earthrune" count 1
        6 weight "obj.firerune" count 1
        1 weight "obj.naturerune" count 1
        1 weight "obj.lawrune" count 1
    },
)
