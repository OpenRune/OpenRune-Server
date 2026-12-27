package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.RSWeightedTable
import dtx.rs.npcs
import dtx.rs.rsWeightedTable
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.rsPlayerPrerollTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.brimstoneKeyRoll
import org.rsmod.content.drops.isOnTaskFor
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

private val drakeSharkDropTable: RSWeightedTable<Player, DropRollItem> = rsWeightedTable(total = 8) {
    name("Drake sharks")
    3 weight DropRollItem("obj.cert_raw_shark", 4..6)
    3 weight DropRollItem("obj.shark_lure", 8..12, countChoices = listOf(8, 10, 12))
    2 weight DropRollItem("obj.cert_raw_anglerfish", 4..6)
}

private val drakeHerbDropTable: RSWeightedTable<Player, DropRollItem> = rsWeightedTable(total = 32) {
    name("Drake herbs")
    5 weight DropRollItem("obj.unidentified_avantoe", 1..3)
    5 weight DropRollItem("obj.unidentified_kwuarm", 1..3)
    4 weight DropRollItem("obj.unidentified_ranarr", 1..3)
    4 weight DropRollItem("obj.unidentified_snapdragon", 1..3)
    4 weight DropRollItem("obj.unidentified_cadantine", 1..3)
    4 weight DropRollItem("obj.unidentified_dwarf_weed", 1..3)
    3 weight DropRollItem("obj.unidentified_lantadyme", 1..3)
    3 weight DropRollItem("obj.unidentified_torstol", 1..3)
}

@field:RegisterDropTable
@JvmField
public val drakeDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Drake Drops",
    npcs = npcs("npc.drake", "npc.drake_death"),
    preRoll = rsPlayerPrerollTable {
        1 outOf 512 weight "obj.drake_tooth" count 1 killCondition { player, npc, _ ->
            player.isOnTaskFor(npc)
        }
        1 outOf 2560 weight "obj.drake_tooth" count 1 killCondition { player, npc, _ ->
            !player.isOnTaskFor(npc)
        }
        1 outOf 512 weight "obj.drake_claw" count 1 killCondition { player, npc, _ ->
            player.isOnTaskFor(npc)
        }
        1 outOf 2560 weight "obj.drake_claw" count 1 killCondition { player, npc, _ ->
            !player.isOnTaskFor(npc)
        }
        1 outOf 2000 weight "obj.dragon_thrownaxe" count (100..200) killCondition { player, npc, _ ->
            player.isOnTaskFor(npc)
        }
        1 outOf 10000 weight "obj.dragon_thrownaxe" count (100..200) killCondition { player, npc, _ ->
            !player.isOnTaskFor(npc)
        }
        1 outOf 2000 weight "obj.dragon_knife" count (100..200) killCondition { player, npc, _ ->
            player.isOnTaskFor(npc)
        }
        1 outOf 10000 weight "obj.dragon_knife" count (100..200) killCondition { player, npc, _ ->
            !player.isOnTaskFor(npc)
        }
    },
    mainTable = rsPlayerWeightedTable(total = 93) {
        name("Drake Drops")
        3 weight "obj.rune_full_helm" count 1
        2 weight "obj.red_dragonhide_body" count 1
        1 weight "obj.black_dragon_vambraces" count 1
        1 weight "obj.mystic_earth_staff" count 1
        1 weight "obj.dragon_mace" count 1
        10 weight "obj.firerune" count 100..200
        10 weight "obj.naturerune" count 30..60
        10 weight "obj.lawrune" count 25..50
        10 weight "obj.deathrune" count 20..40
        10 weight "obj.rune_arrow" count 35..65
        4 weight drakeSharkDropTable
        4 weight "obj.coins" count 1000..2000
        1 weight "obj.coins" count 5000..7000
        4 weight "obj.cert_diamond" count 3..6
        4 weight "obj.swordfish" count 1..2

        10 weight SharedDropTables.herb
        6 weight drakeHerbDropTable
        1 weight SharedDropTables.gem
        1 weight SharedDropTables.rareSeed
    },
    tertiaries = rsPlayerTertiaryTable {
        onBuilder { brimstoneKeyRoll(konarTaskBonus = true) }
        1 outOf 121 chance clue(ClueTier.Hard)
    },
)
