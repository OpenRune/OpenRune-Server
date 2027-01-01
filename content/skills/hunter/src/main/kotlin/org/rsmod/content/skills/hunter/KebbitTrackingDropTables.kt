package org.rsmod.content.skills.hunter

import dtx.rs.RSWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

internal object KebbitTrackingDropTables {
    // UNVERIFIED: 1 in 128 (guess; the wiki calls it rare)
    val noose: RSWeightedTable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 128) {
            name("Kebbit tracking old boot")
            1 weight "obj.old_boot" count 1
            127 weight nothing()
        }
}
