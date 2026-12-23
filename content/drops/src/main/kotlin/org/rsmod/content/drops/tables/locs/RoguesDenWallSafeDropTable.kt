package org.rsmod.content.drops.tables.locs

import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val roguesDenWallSafeDropTable: RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = "Wall safe (lobby)",
        locs = locs("loc.roguesden_walldecor_safe"),
        mainTable =
            rsPlayerWeightedTable(total = 128) {
                25 weight "obj.coins" count 10
                56 weight "obj.coins" count 20
                21 weight "obj.coins" count 40
                12 weight "obj.uncut_sapphire" count 1
                9 weight "obj.uncut_emerald" count 1
                4 weight "obj.uncut_ruby" count 1
                1 weight "obj.uncut_diamond" count 1
            },
    )
