package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.area.checker.isInWildernessBasic
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.ringNothing
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.droptable.wearingRingOfWealth
import org.rsmod.content.drops.brimstoneKeyRoll
import org.rsmod.content.drops.isOnQuest
import org.rsmod.content.drops.shouldDropLootingBag
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val ankouDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Ankou",
    npcs = npcs(
        "npc.kourend_ankou",
        "npc.sos_death_ankou_strongholdcave",
        "npc.sos_death_ankou_strongholdcave_2",
        "npc.sos_death_ankou_strongholdcave_3",
    ),
    mainTable = rsPlayerWeightedTable(total = 100) {
        name("Ankou")
        1 weight "obj.black_knife" count 1
        10 weight "obj.deathrune" count 10
        6 weight "obj.bloodrune" count 11
        4 weight "obj.adamant_arrow" count 5..14
        7 weight "obj.lawrune" count 2
        3 weight "obj.bloodrune" count 5
        5 weight "obj.cert_blankrune_high" count 15
        2 weight "obj.cert_mithril_ore" count 3..7
        10 weight "obj.coins" count 5..204
        7 weight ringNothing()
        2 weight "obj.bass" count 1
        2 weight "obj.weapon_poison" count 1
        1 weight "obj.bowl_mushroom_fried" count 1
        1 weight "obj.black_robe" count 1
        33 weight "obj.coins" count 8

        3 weight SharedDropTables.herb
        2 weight SharedDropTables.gem
        1 weight SharedDropTables.uncommonSeed
    },
    tertiaries = rsPlayerTertiaryTable {
        onBuilder { brimstoneKeyRoll() }
        1 outOf 1 weight "obj.rag3_bone_ankou" count 1 condition { player ->
            player.isOnQuest("quest_ragandbonemaniii")
        }
        1 outOf 486 chance clue(ClueTier.Hard) { player -> !player.wearingRingOfWealth() }
        1 outOf 256 chance clue(ClueTier.Hard) { player -> player.wearingRingOfWealth() && player.coords.isInWildernessBasic() }
    },
)

@field:RegisterDropTable
@JvmField
public val ankouStrongholdOfSecurityDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Ankou (Stronghold of Security)",
    npcs = npcs("npc.sos_death_ankou", "npc.sos_death_ankou2", "npc.sos_death_ankou3"),
    mainTable = rsPlayerWeightedTable(total = 100) {
        name("Ankou (Stronghold of Security)")
        1 weight "obj.black_knife" count 1
        10 weight "obj.deathrune" count 10
        6 weight "obj.bloodrune" count 11
        4 weight "obj.adamant_arrow" count 5..14
        4 weight "obj.lawrune" count 2
        3 weight "obj.bloodrune" count 5
        5 weight "obj.cert_blankrune_high" count 15
        2 weight "obj.cert_mithril_ore" count 3..7
        10 weight "obj.coins" count 5..204
        7 weight ringNothing()
        2 weight "obj.bass" count 1
        2 weight "obj.weapon_poison" count 1
        1 weight "obj.bowl_mushroom_fried" count 1
        1 weight "obj.black_robe" count 1
        33 weight "obj.coins" count 8
        3 weight "obj.sos_half_skull2" count 1

        3 weight SharedDropTables.herb
        2 weight SharedDropTables.gem
        1 weight SharedDropTables.uncommonSeed
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 1 weight "obj.rag3_bone_ankou" count 1 condition { player ->
            player.isOnQuest("quest_ragandbonemaniii")
        }
        1 outOf 486 chance clue(ClueTier.Hard) { player -> !player.wearingRingOfWealth() }
        1 outOf 256 chance clue(ClueTier.Hard) { player -> player.wearingRingOfWealth() && player.coords.isInWildernessBasic() }
    },
)

@field:RegisterDropTable
@JvmField
public val ankouForgottenCemeteryDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Ankou (Forgotten Cemetery)",
    npcs = npcs("npc.wilderness_ankou"),
    mainTable = rsPlayerWeightedTable(total = 100) {
        name("Ankou (Forgotten Cemetery)")
        1 weight "obj.black_knife" count 1
        10 weight "obj.deathrune" count 10
        6 weight "obj.bloodrune" count 11
        4 weight "obj.adamant_arrow" count 5..14
        3 weight "obj.lawrune" count 2
        3 weight "obj.bloodrune" count 5
        5 weight "obj.cert_blankrune_high" count 15
        2 weight "obj.cert_mithril_ore" count 3..7
        10 weight "obj.coins" count 5..204
        7 weight ringNothing()
        2 weight "obj.bass" count 1
        2 weight "obj.weapon_poison" count 1
        1 weight "obj.bowl_mushroom_fried" count 1
        38 weight "obj.wilderness_fishing_bait" count 60

        3 weight SharedDropTables.herb
        2 weight SharedDropTables.gem
        1 weight SharedDropTables.uncommonSeed
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 3 weight "obj.looting_bag" count 1 condition { player ->
            player.shouldDropLootingBag()
        }
        1 outOf 1 weight "obj.rag3_bone_ankou" count 1 condition { player ->
            player.isOnQuest("quest_ragandbonemaniii")
        }
        1 outOf 486 chance clue(ClueTier.Hard) { player -> !player.wearingRingOfWealth() }
        1 outOf 256 chance clue(ClueTier.Hard) { player -> player.wearingRingOfWealth() && player.coords.isInWildernessBasic() }
    },
)

@field:RegisterDropTable
@JvmField
public val ankouDropTableWilderness: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Ankou Wilderness Slayer Cave",
    npcs = npcs("npc.wild_cave_ankou"),
    mainTable = rsPlayerWeightedTable(total = 92) {
        name("Ankou Wilderness Slayer Cave")
        1 weight "obj.adamant_platelegs" count 1
        4 weight "obj.rune_arrow" count 5..14
        3 weight "obj.deathrune" count 15
        3 weight "obj.deathrune" count 17
        3 weight "obj.bloodrune" count 11
        2 weight "obj.bloodrune" count 8
        1 weight "obj.bloodrune" count 18
        57 weight "obj.wilderness_fishing_bait" count 60
        2 weight "obj.cert_mithril_ore" count 3..7
        10 weight "obj.coins" count 500..999

        3 weight SharedDropTables.herb
        2 weight SharedDropTables.gem
        1 weight SharedDropTables.uncommonSeed
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 3 weight "obj.looting_bag" count 1 condition { player ->
            player.shouldDropLootingBag()
        }
        1 outOf 1 weight "obj.rag3_bone_ankou" count 1 condition { player ->
            player.isOnQuest("quest_ragandbonemaniii")
        }
        1 outOf 243 chance clue(ClueTier.Hard) { player -> !player.wearingRingOfWealth() }
        1 outOf 128 chance clue(ClueTier.Hard) { player -> player.wearingRingOfWealth() && player.coords.isInWildernessBasic() }
    },
)
