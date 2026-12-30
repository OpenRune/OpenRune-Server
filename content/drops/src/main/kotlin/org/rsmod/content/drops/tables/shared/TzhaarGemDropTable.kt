package org.rsmod.content.drops.tables.shared

import dtx.rs.RSWeightedTable
import dtx.rs.rsWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.ringNothing
import org.rsmod.game.entity.Player

public val tzhaarGemDropTable: RSWeightedTable<Player, DropRollItem> = rsWeightedTable(total = 128) {
    name("TzHaar gem drop table")
    16 weight DropRollItem("obj.uncut_sapphire", 1)
    8 weight DropRollItem("obj.uncut_emerald", 1)
    4 weight DropRollItem("obj.uncut_ruby", 1)
    1 weight DropRollItem("obj.uncut_diamond", 1)
    32 weight ringNothing()
    67 weight nothing()
}
