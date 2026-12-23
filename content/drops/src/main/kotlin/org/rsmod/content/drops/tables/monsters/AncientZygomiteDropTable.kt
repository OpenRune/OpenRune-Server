package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropWeightedTableScope
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.dropRollable
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.brimstoneKeyRoll
import org.rsmod.content.drops.fossilRoll
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.content.drops.tables.shared.doubleRollCombatHerbDropTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val ancientZygomiteFossilIslandDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Ancient Zygomite Drops (Fossil Island)",
    npcs = npcs("npc.fossil_zygomite"),
    areas = listOf("area.fossil_island"),
    guaranteed = rsPlayerGuaranteedTable { "obj.mortmyremushroom" count 1 },
    mainTable = rsPlayerWeightedTable(total = 118) {
        name("Ancient Zygomite Drops (Fossil Island)")
        ancientZygomiteDrops()
        18 weight dropRollable(DropRollItem("obj.fossil_pyrophosphite", 1, bonusDrops = listOf(
            DropRollItem("obj.fossil_calcite", 1),
        )))
        16 weight rsPlayerWeightedTable {
            4 weight "obj.cert_bucket_supercompost" count 2
            1 weight "obj.fossil_volcanic_ash" count 2
        }
        13 weight nothing()
    },
    tertiaries = rsPlayerTertiaryTable {
        onBuilder { fossilRoll(chance = 7, numulites = 15) }
        onBuilder { brimstoneKeyRoll(konarTaskBonus = true) }
        1 outOf 121 chance clue(ClueTier.Medium)
    },
)

@field:RegisterDropTable
@JvmField
public val ancientZygomiteDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Ancient Zygomite Drops",
    npcs = npcs("npc.fossil_zygomite"),
    guaranteed = rsPlayerGuaranteedTable { "obj.mortmyremushroom" count 1 },
    mainTable = rsPlayerWeightedTable(total = 118) {
        name("Ancient Zygomite Drops")
        ancientZygomiteDrops()
        12 weight doubleRollCombatHerbDropTable
        16 weight rsPlayerWeightedTable {
            4 weight "obj.cert_bucket_supercompost" count 2
            1 weight nothing()
        }
        19 weight nothing()
    },
    tertiaries = rsPlayerTertiaryTable {
        onBuilder { brimstoneKeyRoll(konarTaskBonus = true) }
        1 outOf 121 chance clue(ClueTier.Medium)
    },
)

private fun DropWeightedTableScope.ancientZygomiteDrops() {
    3 weight "obj.rune_axe" count 1
    18 weight "obj.earthrune" count 100
    6 weight "obj.lawrune" count 15
    6 weight "obj.cosmicrune" count 15
    6 weight "obj.naturerune" count 15
    6 weight "obj.unidentified_torstol" count 1
    10 weight "obj.mushroom_seed" count 1
    10 weight "obj.cert_mortmyremushroom" count 5

    6 weight SharedDropTables.gem
}

// Unresolved from the wiki: the tree-herb seed drop table, 1/118 in both places.
