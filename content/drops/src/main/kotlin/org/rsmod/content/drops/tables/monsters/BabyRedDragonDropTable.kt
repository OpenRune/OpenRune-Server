package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.content.drops.brimstoneKeyRoll
import org.rsmod.content.drops.standsIn
import org.rsmod.content.drops.tatteredPageRoll
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val babyRedDragonDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Baby red dragon Drops",
    npcs = npcs("npc.babyreddragon", "npc.babyreddragon2", "npc.babyreddragon3"),
    tertiaries = rsPlayerTertiaryTable {
        onBuilder { tatteredPageRoll(25, "area.forthos_dungeon") }
        1 outOf 80 weight "obj.hosdun_grubby_key" count 1 killCondition standsIn("area.forthos_dungeon")
        onBuilder { brimstoneKeyRoll() }
    },
)
