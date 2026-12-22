package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.shouldDropBrimstoneKey
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.content.drops.tables.shared.doubleRollRareSeedDropTable
import org.rsmod.game.entity.Player

private const val IORWERTH_DUNGEON = "area.iorwerth_dungeon"

@field:RegisterDropTable
@JvmField
public val nechryarchDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Nechryarch Drops",
    npcs = npcs("npc.superior_nechryael"),
    areas = listOf("area.slayer_tower", IORWERTH_DUNGEON),
    guaranteed = rsPlayerGuaranteedTable {
        "obj.konar_key" count 1 killCondition { player, npc, areaChecker ->
            player.shouldDropBrimstoneKey(npc, areaChecker)
        }
        "obj.prif_crystal_shard" count 6..10 killCondition { _, npc, areaChecker ->
            areaChecker.inArea(IORWERTH_DUNGEON, npc.coords)
        }
    },
    mainTable = rsPlayerWeightedTable(total = 232) {
        name("Nechryarch Drops")
        8 weight "obj.adamant_platelegs" count 1
        8 weight "obj.rune_2h_sword" count 1
        6 weight "obj.rune_full_helm" count 1
        4 weight "obj.adamant_kiteshield" count 1
        2 weight "obj.rune_armoured_boots" count 1
        16 weight "obj.chaosrune" count 37
        12 weight "obj.deathrune" count 5
        12 weight "obj.deathrune" count 10
        10 weight "obj.lawrune" count 25..35
        8 weight "obj.bloodrune" count 15..20
        26 weight "obj.coins" count 1000..1499
        21 weight "obj.coins" count 1500..2000
        12 weight "obj.coins" count 2500..2999
        6 weight "obj.coins" count 3000..3500
        5 weight "obj.coins" count 500..999
        2 weight "obj.coins" count 5000
        8 weight "obj.cert_softclay" count 25
        6 weight "obj.tuna" count 1
        12 weight "obj.limpwurt_seed" count 1

        36 weight doubleRollRareSeedDropTable
        10 weight SharedDropTables.gem
        2 weight SharedDropTables.rareDrop
    },
    tertiaries = rsPlayerTertiaryTable {
        10 outOf 121 chance clue(ClueTier.Hard)
    },
)

@field:RegisterDropTable
@JvmField
public val greaterNechryarchDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Nechryarch (greater) Drops",
    npcs = npcs("npc.superior_nechryael"),
    guaranteed = rsPlayerGuaranteedTable {
        "obj.konar_key" count 1 killCondition { player, npc, areaChecker ->
            player.shouldDropBrimstoneKey(npc, areaChecker)
        }
    },
    mainTable = rsPlayerWeightedTable(total = 128) {
        name("Nechryarch (greater) Drops")
        7 weight "obj.adamant_kiteshield" count 1
        7 weight "obj.rune_axe" count 1
        7 weight "obj.rune_sq_shield" count 1
        5 weight "obj.adamant_battleaxe" count 1
        4 weight "obj.rune_med_helm" count 1
        3 weight "obj.rune_full_helm" count 1
        2 weight "obj.mystic_air_staff" count 1
        1 weight "obj.rune_armoured_boots" count 1
        1 weight "obj.rune_chainbody" count 1
        12 weight "obj.deathrune" count 23
        10 weight "obj.bloodrune" count 20
        10 weight "obj.chaosrune" count 50
        6 weight "obj.airrune" count 150
        5 weight "obj.soulrune" count 25
        10 weight "obj.lobster" count 1
        8 weight "obj.coins" count 2000..2500
        7 weight "obj.cert_gold_bar" count 5
        6 weight "obj.tuna" count 2
        2 weight "obj.cert_wine_of_zamorak" count 3

        7 weight SharedDropTables.herb
        3 weight SharedDropTables.gem
        5 weight doubleRollRareSeedDropTable
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 121 chance clue(ClueTier.Hard)
    },
)
