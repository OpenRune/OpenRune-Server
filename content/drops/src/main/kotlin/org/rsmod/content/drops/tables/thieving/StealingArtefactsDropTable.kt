package org.rsmod.content.drops.tables.thieving

import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val stealingArtefactsDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Drawers, Stealing Artefacts",
    locs = locs(
        "loc.piscarilius_burglary_drawers_n",
        "loc.piscarilius_burglary_drawers_se",
        "loc.piscarilius_burglary_drawers_s",
        "loc.piscarilius_burglary_drawers_sw",
        "loc.piscarilius_burglary_drawers_w",
        "loc.piscarilius_burglary_drawers_nw",
    ),
    mainTable = rsPlayerWeightedTable(total = 5) {
        name("Drawers, Stealing Artefacts")
        1 weight "obj.piscarilius_stolen_pendant" count 1
        1 weight "obj.piscarilius_stolen_ring" count 1
        1 weight "obj.piscarilius_stolen_circlet" count 1
        1 weight "obj.piscarilius_stolen_heirloom" count 1
        1 weight "obj.piscarilius_stolen_box" count 1
    },
)
