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
import org.rsmod.content.drops.isOnQuest
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val redGoblinVillageDropTable: RSDropTable<Player, DropRollItem> = goblinVillageTable(
    name = "Goblin (Goblin Village, red) Drops",
    npcs = npcs(
        "npc.goblin_red_soldier_2",
        "npc.goblin_red_soldier_3",
        "npc.goblin_red_soldier_4",
        "npc.goblin_red_soldier_5",
        "npc.goblin_red_soldier_6",
        "npc.goblin_red_soldier_7",
        "npc.goblin_red_soldier_8",
    ),
    mail = "obj.goblin_armour_red",
)

@field:RegisterDropTable
@JvmField
public val greenGoblinVillageDropTable: RSDropTable<Player, DropRollItem> = goblinVillageTable(
    name = "Goblin (Goblin Village, green) Drops",
    npcs = npcs(
        "npc.goblin_green_soldier_2",
        "npc.goblin_green_soldier_3",
        "npc.goblin_green_soldier_4",
        "npc.goblin_green_soldier_5",
        "npc.goblin_green_soldier_6",
        "npc.goblin_green_soldier_7",
        "npc.goblin_green_soldier_8",
    ),
    mail = "obj.goblin_armour_green",
)

private fun goblinVillageTable(
    name: String,
    npcs: List<String>,
    mail: String,
): RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = name,
    npcs = npcs,
    mainTable = rsPlayerWeightedTable(total = 128) {
        name(name)
        3 weight "obj.bronze_axe" count 1
        1 weight "obj.bronze_scimitar" count 1
        9 weight "obj.bronze_spear" count 1
        3 weight "obj.bronze_arrow" count 7
        3 weight "obj.mindrune" count 2
        3 weight "obj.earthrune" count 4
        3 weight "obj.bodyrune" count 2
        2 weight "obj.bronze_javelin" count 5
        1 weight "obj.chaosrune" count 1
        1 weight "obj.naturerune" count 1
        34 weight "obj.coins" count 8
        13 weight "obj.2dose1energy" count 1
        8 weight "obj.coins" count 5
        7 weight "obj.coins" count 16
        3 weight "obj.coins" count 24
        9 weight "obj.hammer" count 1
        2 weight "obj.slice_goblin_history_book" count 1
        10 weight mail count 1
        8 weight nothing()
        1 weight "obj.grapes" count 1
        1 weight "obj.red_cape" count 1
        1 weight "obj.tin_ore" count 1

        2 weight SharedDropTables.herb
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 1 weight "obj.rag_goblin_bone" count 1 condition {
            player -> player.isOnQuest("quest_ragandboneman1")
        }
        1 outOf 30 weight "obj.arceuus_corpse_goblin_initial" count 1
        1 outOf 5000 weight "obj.champions_challenge_goblin" count 1
        1 outOf 80 chance clue(ClueTier.Beginner)
    },
)
