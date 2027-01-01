package org.rsmod.content.skills.hunter

import dtx.rs.RSWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

internal object GoatPitDropTables {
    val goat: RSWeightedTable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 4) {
            name("Wyrmscraig Goat")
            3 weight GoatPitScript.HORN count 1
            1 weight GoatPitScript.FUR count 1
        }
}
