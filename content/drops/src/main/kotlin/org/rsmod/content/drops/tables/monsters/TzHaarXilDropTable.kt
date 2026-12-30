package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.tables.shared.tzhaarGemDropTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val tzHaarXilDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "TzHaar-Xil Drops",
    npcs = npcs("npc.tzhaar_xil1", "npc.tzhaar_xil2", "npc.tzhaar_xil3", "npc.tzhaar_xil4", "npc.tzhaar_xil5", "npc.tzhaar_xil6"),
    mainTable = rsPlayerWeightedTable(total = 2048) {
        name("TzHaar-Xil Drops")
        4 weight "obj.tzhaar_throwingring" count 10..29
        3 weight "obj.tzhaar_splitsword" count 1
        3 weight "obj.tzhaar_knife" count 1
        6 weight "obj.tzhaar_cape_obsidian" count 1
        1152 weight "obj.tzhaar_token" count 1..32
        512 weight tzhaarGemDropTable
        368 weight nothing()
    },
)
