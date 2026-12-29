package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.dropRollableWithPlayerCondition
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.hasCompletedQuest
import org.rsmod.content.drops.hasWildernessClueBoost
import org.rsmod.content.drops.shouldDropLootingBag
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

private const val MONKEY_MADNESS_2 = "quest_monkeymadness2"

@field:RegisterDropTable
@JvmField
public val blackDragonWildernessDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Black dragon Wilderness Slayer Cave",
    npcs = npcs("npc.wild_cave_black_dragon", "npc.wild_cave_black_dragon2", "npc.wild_cave_black_dragon3"),
    guaranteed = rsPlayerGuaranteedTable { "obj.dragonhide_black" count 1 },
    mainTable = rsPlayerWeightedTable {
        name("Black dragon Wilderness Slayer Cave")
        20 weight "obj.adamant_platebody" count 1
        4 weight "obj.adamant_2h_sword" count 1
        3 weight "obj.adamant_battleaxe" count 1
        3 weight "obj.rune_axe" count 1
        1 weight "obj.rune_med_helm" count 1
        1 weight "obj.rune_kiteshield" count 1
        1 weight "obj.rune_longsword" count 1
        7 weight "obj.rune_knife" count 15
        3 weight "obj.rune_knife" count 5
        8 weight "obj.deathrune" count 10
        5 weight "obj.lawrune" count 10
        3 weight "obj.bloodrune" count 10
        1 weight "obj.chaosrune" count 25
        40 weight "obj.coins" count 500..999
        10 weight "obj.coins" count 1000..1999
        1 weight "obj.coins" count 690
        3 weight "obj.cert_adamantite_bar" count 1
        3 weight "obj.monkfish" count 2
        6 weight dropRollableWithPlayerCondition(
            DropRollItem("obj.dragon_javelin_head", 25, condition = { player ->
                player.hasCompletedQuest(MONKEY_MADNESS_2)
            }),
        )
        6 weight dropRollableWithPlayerCondition(
            DropRollItem("obj.rune_knife", 10, condition = { player ->
                !player.hasCompletedQuest(MONKEY_MADNESS_2)
            }),
        )

        2 weight SharedDropTables.rareDrop
        3 weight SharedDropTables.gem
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 3 weight "obj.looting_bag" count 1 condition {
            player -> player.shouldDropLootingBag()
        }
        1 outOf 35 weight "obj.arceuus_corpse_dragon_initial" count 1
        1 outOf 5000 weight "obj.dragonfire_visage" count 1
        1 outOf 121 chance clue(ClueTier.Hard) { player -> !player.hasWildernessClueBoost() }
        1 outOf 64 chance clue(ClueTier.Hard) { player -> player.hasWildernessClueBoost() }
        1 outOf 475 chance clue(ClueTier.Elite) { player -> !player.hasWildernessClueBoost() }
        1 outOf 250 chance clue(ClueTier.Elite) { player -> player.hasWildernessClueBoost() }
    },
)
