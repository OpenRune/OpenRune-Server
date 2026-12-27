package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val chompyBirdDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Chompy bird Drops",
    npcs = npcs("npc.chompybird_dead"),
    guaranteed = rsPlayerGuaranteedTable {
        "obj.bones" count 1
        "obj.raw_chompy" count 1
        "obj.feather" count 10..30
    },
    mainTable = rsPlayerWeightedTable(total = 500) {
        name("Chompy bird Drops")
        1 weight "obj.chompybird_pet" count 1 condition { player ->
            player.vars["varbit.western_elite_reward"] != 0
        }
        499 weight nothing()
    },
)
