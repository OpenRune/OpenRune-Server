package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.dropRollable
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val jungleHorrorDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Jungle horror Drops",
    npcs = npcs("npc.harmless_island_jungle_horror_guard", "npc.harmless_island_jungle_horror_warrior", "npc.harmless_island_jungle_horror_worker", "npc.harmless_island_jungle_horror_young_warrior", "npc.harmless_island_jungle_horror_young_worker"),
    mainTable = rsPlayerWeightedTable(total = 129) {
        name("Jungle horror Drops")
        18 weight "obj.iron_warhammer" count 1
        5 weight "obj.iron_kiteshield" count 1
        4 weight "obj.iron_spear" count 1
        2 weight "obj.iron_javelin" count 5
        7 weight "obj.naturerune" count 2
        2 weight "obj.naturerune" count 3
        10 weight "obj.naturerune" count 4
        5 weight "obj.deathrune" count 1
        27 weight "obj.iron_ore" count 1
        9 weight "obj.cert_teak_logs" count 3
        3 weight "obj.mahogany_logs" count 1
        8 weight "obj.pineapple" count 2
        3 weight dropRollable(DropRollItem("obj.big_bones", 1, bonusDrops = listOf(
            DropRollItem("obj.bones", 1),
        )))
        2 weight dropRollable(DropRollItem("obj.big_bones", 3, bonusDrops = listOf(
            DropRollItem("obj.bones", 1),
        )))
        2 weight nothing()

        6 weight SharedDropTables.herb
        1 weight SharedDropTables.gem
        15 weight SharedDropTables.allotmentSeed
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 40 weight "obj.arceuus_corpse_horror_initial" count 1
        1 outOf 121 chance clue(ClueTier.Medium)
    },
)
