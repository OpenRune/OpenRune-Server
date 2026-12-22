package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.area.checker.isInWildernessBasic
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.droptable.wearingRingOfWealth
import org.rsmod.content.drops.brimstoneKeyRoll
import org.rsmod.content.drops.shouldDropLootingBag
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val hellhoundDropTableRegular: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Hellhound Regular",
    npcs = npcs("npc.hellhound", "npc.hellhound_strongholdcave", "npc.kourend_hellhound"),
    mainTable = rsPlayerWeightedTable(total = 50) {
        name("Hellhound Regular")
        6 weight "obj.deathrune" count 10
        3 weight "obj.deathrune" count 20
        1 weight "obj.deathrune" count 50
        1 outOf 32768 separate "obj.smouldering_stone" count 1
        40 weight nothing()
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 40 weight "obj.arceuus_corpse_hellhound" count 1
        1 outOf 3 weight "obj.looting_bag" count 1 condition { player ->
            player.shouldDropLootingBag()
        }
        onBuilder { brimstoneKeyRoll() }
        1 outOf 60 chance clue(ClueTier.Hard) { player -> !player.wearingRingOfWealth() }
        1 outOf 32 chance clue(ClueTier.Hard) { player -> player.wearingRingOfWealth() && player.coords.isInWildernessBasic() }
    },
)

@field:RegisterDropTable
@JvmField
public val hellhoundDropTableWilderness: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Hellhound Wilderness Slayer Cave",
    npcs = npcs("npc.wild_cave_hell_hound"),
    mainTable = rsPlayerWeightedTable(total = 16384) {
        name("Hellhound Wilderness Slayer Cave")
        1 weight "obj.smouldering_stone" count 1
        16383 weight nothing()
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 40 weight "obj.arceuus_corpse_hellhound" count 1
        1 outOf 3 weight "obj.looting_bag" count 1 condition { player ->
            player.shouldDropLootingBag()
        }
        1 outOf 60 chance clue(ClueTier.Hard) { player -> !player.wearingRingOfWealth() }
        1 outOf 32 chance clue(ClueTier.Hard) { player -> player.wearingRingOfWealth() && player.coords.isInWildernessBasic() }
    },
)
