package org.rsmod.content.drops.tables.thieving

import dtx.rs.RSDropTable
import dtx.rs.pickpockets
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val paladinPickpocketDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Paladin (Pickpocket)",
    pickpockets = pickpockets("paladin"),
    guaranteed = rsPlayerGuaranteedTable {
        "obj.pickpocket_coin_pouch_paladin" count 1
        "obj.chaosrune" count 2
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 500 chance clue(ClueTier.Hard)
    },
)
