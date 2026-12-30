package org.rsmod.content.drops.tables.shared

import dtx.rs.RSWeightedTable
import dtx.rs.rsWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.nothing
import org.rsmod.game.entity.Player

public val freeGemDropTable: RSWeightedTable<Player, DropRollItem> = rsWeightedTable {
    name("Gem drop table (free-to-play)")
    70 weight nothing()
    32 weight DropRollItem("obj.uncut_sapphire", 1)
    16 weight DropRollItem("obj.uncut_emerald", 1)
    8 weight DropRollItem("obj.uncut_ruby", 1)
    2 weight DropRollItem("obj.uncut_diamond", 1)
}
