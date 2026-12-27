package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.api.droptable.rsPlayerPrerollTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.brimstoneKeyRoll
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val shellbaneGryphonDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Shellbane gryphon Drops",
    npcs = npcs("npc.gryphon_boss"),
    guaranteed = rsPlayerGuaranteedTable {
        "obj.gryphon_feather" count 7..10
    },
    preRoll = rsPlayerPrerollTable {
        1 outOf 75 weight "obj.belles_folly_tarnished" count 1
    },
    mainRolls = 2,
    mainTable = rsPlayerWeightedTable(total = 128) {
        name("Shellbane gryphon Drops")
        10 weight "obj.rune_claws" count 1
        8 weight "obj.rune_scimitar" count 1
        8 weight "obj.adamant_cannonball" count 35..50
        6 weight "obj.rune_cannonball" count 20..30
        14 weight "obj.raw_swordfish" count 1
        10 weight "obj.sweetcorn" count 1
        10 weight "obj.watermelon" count 1
        4 weight "obj.raw_seaturtle" count 1
        1 weight "obj.coral_elkhorn_frag" count 1
        1 weight "obj.coral_pillar_frag" count 1
        11 weight "obj.gryphon_feather" count 35..50
        10 weight "obj.shark_lure" count 3..5
        3 weight "obj.basket_empty" count 1

        6 weight SharedDropTables.herb
        1 weight SharedDropTables.gem
        5 weight SharedDropTables.combatHerb
        15 weight SharedDropTables.allotmentSeed
        5 weight rsPlayerWeightedTable(total = 16) {
            8 weight "obj.tomato_seed" count 1..2
            4 weight "obj.sweetcorn_seed" count 1..2
            2 weight "obj.strawberry_seed" count 1
            1 weight "obj.watermelon_seed" count 1
            1 weight "obj.snape_grass_seed" count 1
        }
    },
    tertiaries = rsPlayerTertiaryTable {
        onBuilder { brimstoneKeyRoll(konarTaskBonus = true) }
        1 outOf 400 weight "obj.dorgesh_construction_bone" count 1
        1 outOf 2000 weight "obj.jar_of_feathers" count 1
        1 outOf 3000 weight "obj.gryphonbosspet" count 1
        1 outOf 5013 weight "obj.dorgesh_construction_bone_curved" count 1
        1 outOf 190 chance clue(ClueTier.Elite)
    },
)

// Unknown wiki drop rates (text rarity — need data collection):
