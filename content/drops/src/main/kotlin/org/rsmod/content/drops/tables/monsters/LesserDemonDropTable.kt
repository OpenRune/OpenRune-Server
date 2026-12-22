package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.shouldDropLootingBag
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val lesserDemonDropTableRegular: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Lesser demon Regular",
    npcs = npcs(
        "npc.kourend_lesser_demon1",
        "npc.kourend_lesser_demon2",
        "npc.lesser_demon",
        "npc.lesser_demon2",
        "npc.lesser_demon3",
        "npc.lesser_demon4",
        "npc.lesser_demon5",
        "npc.lesser_demon_slayercave_1",
        "npc.lesser_demon_slayercave_2",
        "npc.lesser_demon_slayercave_3",
    ),
    mainTable = rsPlayerWeightedTable(total = 128) {
        name("Lesser demon Regular")
        4 weight "obj.steel_full_helm" count 1
        4 weight "obj.steel_axe" count 1
        3 weight "obj.steel_scimitar" count 1
        1 weight "obj.mithril_sq_shield" count 1
        1 weight "obj.mithril_chainbody" count 1
        1 weight "obj.rune_med_helm" count 1
        8 weight "obj.firerune" count 60
        5 weight "obj.chaosrune" count 12
        3 weight "obj.deathrune" count 3
        1 weight "obj.firerune" count 30
        40 weight "obj.coins" count 120
        29 weight "obj.coins" count 40
        10 weight "obj.coins" count 200
        7 weight "obj.coins" count 10
        1 weight "obj.coins" count 450
        3 weight "obj.jug_wine" count 1
        2 weight "obj.gold_ore" count 1

        1 weight SharedDropTables.herb
        4 weight SharedDropTables.gem
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 3 weight "obj.looting_bag" count 1 condition { player ->
            player.shouldDropLootingBag()
        }
        1 outOf 50 weight "obj.arceuus_corpse_demon_initial" count 1
        1 outOf 5000 weight "obj.champions_challenge_lesserdemon" count 1
    },
)

@field:RegisterDropTable
@JvmField
public val lesserDemonDropTableWilderness: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Lesser demon Wilderness Slayer Cave",
    npcs = npcs(
        "npc.wild_cave_lesser_demon",
        "npc.wild_cave_lesser_demon2",
        "npc.wild_cave_lesser_demon3",
    ),
    mainTable = rsPlayerWeightedTable(total = 39) {
        name("Lesser demon Wilderness Slayer Cave")
        4 weight "obj.black_full_helm" count 1
        4 weight "obj.mithril_axe" count 1
        1 weight "obj.adamant_dagger" count 1
        1 weight "obj.adamant_chainbody" count 1
        1 weight "obj.adamant_platebody" count 1
        1 weight "obj.rune_med_helm" count 1
        5 weight "obj.chaosrune" count 20
        3 weight "obj.deathrune" count 10
        1 weight "obj.deathrune" count 30
        1 weight "obj.bloodrune" count 10
        6 weight "obj.coins" count 100
        3 weight "obj.jug_wine" count 1
        2 weight "obj.cert_gold_ore" count 5

        1 weight SharedDropTables.herb
        5 weight SharedDropTables.gem
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 3 weight "obj.looting_bag" count 1 condition { player ->
            player.shouldDropLootingBag()
        }
        1 outOf 50 weight "obj.arceuus_corpse_demon_initial" count 1
        1 outOf 5000 weight "obj.champions_challenge_lesserdemon" count 1
    },
)
