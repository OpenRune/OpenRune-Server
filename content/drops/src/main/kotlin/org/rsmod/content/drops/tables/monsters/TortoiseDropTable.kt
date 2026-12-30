package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.combined
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.isOnQuest
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val tortoiseDropTableNoRiders: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Tortoise No riders",
    npcs = npcs("npc.battle_tortoise"),
    mainTable = rsPlayerWeightedTable(total = 128) {
        name("Tortoise No riders")
        10 weight "obj.naturerune" count 1..3
        10 weight "obj.steel_arrow" count 12..23
        5 weight "obj.earthrune" count 10..14
        10 weight "obj.cert_cabbage" count 20..59
        10 weight "obj.pineapple" count 1
        8 weight "obj.worm_batta" count 1
        20 weight "obj.swamp_toad" count 1
        10 weight nothing()
        10 weight "obj.battle_tortoise_shell" count 1..3
        2 weight "obj.mahogany_logs" count 1
        2 weight "obj.teak_logs" count 1
        1 weight "obj.teak_logs" count 2

        10 weight "obj.cabbage_seed" count 10..19
        10 weight SharedDropTables.herb.combined(also = listOf(DropRollItem("obj.cert_cabbage", 20..59)))
        10 weight SharedDropTables.seed.combined(also = listOf(DropRollItem("obj.steel_arrow", 12..23)))
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 1 weight "obj.rag3_bone_tortoise" count 1 condition { player ->
            player.isOnQuest("quest_ragandboneman3")
        }
    },
)

@field:RegisterDropTable
@JvmField
public val tortoiseDropTableWithRiders: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Tortoise With riders",
    npcs = npcs("npc.battle_tortoise_war2"),
    mainTable = rsPlayerWeightedTable(total = 128) {
        name("Tortoise With riders")
        1 weight "obj.gnome_boots_pink" count 1
        1 weight "obj.gnome_robebottoms_pink" count 1
        1 weight "obj.gnome_robetop_pink" count 1
        10 weight "obj.earthrune" count 10..14
        10 weight "obj.mithril_arrow" count 6..11
        10 weight "obj.naturerune" count 1..3
        10 weight "obj.steel_arrow" count 12..23
        10 weight "obj.cert_cabbage" count 20..59
        10 weight "obj.pineapple" count 1
        10 weight "obj.toad_crunchies" count 1
        4 weight "obj.worm_batta" count 1
        1 weight "obj.blurberry_special" count 1
        8 weight "obj.battle_tortoise_shell" count 1..3
        5 weight "obj.swamp_toad" count 1
        2 weight "obj.mahogany_logs" count 2
        2 weight "obj.dorgesh_tortoise_shell" count 1..3
        2 weight "obj.teak_logs" count 2
        1 weight "obj.teak_logs" count 4

        10 weight "obj.cabbage_seed" count 10..19
        10 weight SharedDropTables.herb.combined(also = listOf(DropRollItem("obj.cert_cabbage", 20..59)))
        10 weight SharedDropTables.seed.combined(also = listOf(DropRollItem("obj.mithril_arrow", 6..11)))
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 1 weight "obj.rag3_bone_tortoise" count 1 condition { player ->
            player.isOnQuest("quest_ragandboneman3")
        }
    },
)
