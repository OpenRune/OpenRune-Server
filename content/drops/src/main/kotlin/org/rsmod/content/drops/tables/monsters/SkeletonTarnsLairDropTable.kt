package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val skeletonTarnsLairDropTableLowLevel: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Skeleton (Tarn's Lair) Low level",
    npcs = npcs(
        "npc.lotr_skeleton_lvl_21",
        "npc.lotr_skeleton_lvl_22",
        "npc.lotr_skeleton_lvl_25",
    ),
    mainTable = rsPlayerWeightedTable(total = 128) {
        name("Skeleton (Tarn's Lair) Low level")
        8 weight "obj.steel_full_helm" count 1
        5 weight "obj.bronze_axe" count 1
        5 weight "obj.bronze_knife_p" count 1
        5 weight "obj.steel_mace" count 1
        3 weight "obj.oak_longbow" count 1
        3 weight "obj.iron_dart" count 5
        3 weight "obj.steel_2h_sword" count 1
        2 weight "obj.bronze_scimitar" count 1
        2 weight "obj.iron_warhammer" count 1
        2 weight "obj.steel_kiteshield" count 1
        2 weight "obj.mithril_mace" count 1
        1 weight "obj.black_warhammer" count 1
        1 weight "obj.black_kiteshield" count 1
        1 weight "obj.mithril_chainbody" count 1
        5 weight "obj.waterrune" count 4
        3 weight "obj.astralrune" count 2
        3 weight "obj.steel_arrow" count 9
        3 weight "obj.mcannonball" count 6
        5 weight "obj.coins" count 39
        5 weight "obj.coins" count 89
        5 weight "obj.coins" count 100
        3 weight "obj.coins" count 12
        3 weight "obj.coins" count 53
        2 weight "obj.coins" count 12
        2 weight "obj.coins" count 84
        1 weight "obj.coins" count 181
        5 weight "obj.nails_bronze" count 17
        5 weight "obj.bullseye_lantern_nolens" count 1
        5 weight "obj.3dosecombat" count 1
        5 weight "obj.1dosefisherspotion" count 1
        5 weight "obj.vial_water" count 1
        3 weight "obj.stringstar" count 1
        3 weight "obj.stafforb" count 1
        2 weight "obj.gold_bar" count 1
        2 weight "obj.iron_ore" count 2
        2 weight "obj.ring_of_dueling_3" count 1
        2 weight "obj.nostringstar" count 1

        2 weight SharedDropTables.herb
        2 weight SharedDropTables.gem
        2 weight nothing()
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 5000 weight "obj.champions_challenge_skeleton" count 1
        1 outOf 121 chance clue(ClueTier.Easy)
    },
)
