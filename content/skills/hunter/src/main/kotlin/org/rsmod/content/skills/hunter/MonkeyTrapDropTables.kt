package org.rsmod.content.skills.hunter

import dtx.rs.RSWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

internal object MonkeyTrapDropTables {
    val tail: RSWeightedTable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 5000) {
            name("Maniacal monkey")
            4999 weight MonkeyTrapScript.DAMAGED count 1
            1 weight MonkeyTrapScript.PERFECT count 1
        }
}
