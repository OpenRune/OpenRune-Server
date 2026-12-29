package org.rsmod.content.drops.tables.thieving

import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val roguesDenMazeSafeDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Wall safe, Rogues' Den maze (Thieving)",
    locs = locs("loc.roguesden_walldecor_mazesafe"),
    mainTable = rsPlayerWeightedTable(total = 128) {
        name("Wall safe, Rogues' Den maze (Thieving)")
        48 weight "obj.roguesden_kit" count 1
        80 weight "obj.roguesden_crate" count 1
    },
)
