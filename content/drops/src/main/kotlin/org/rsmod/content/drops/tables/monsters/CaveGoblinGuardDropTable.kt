package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.isOnQuest
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val caveGoblinGuardLevel26DropTable: RSDropTable<Player, DropRollItem> =
    caveGoblinGuardTable("Cave goblin guard (level 26) Drops", npcs("npc.cave_goblin_guard1"), "obj.cave_goblin_bone_spear")

@field:RegisterDropTable
@JvmField
public val caveGoblinGuardLevel24DropTable: RSDropTable<Player, DropRollItem> =
    caveGoblinGuardTable("Cave goblin guard (level 24) Drops", npcs("npc.cave_goblin_guard2"), "obj.cave_goblin_bone_club")

private fun caveGoblinGuardTable(
    name: String,
    npcs: List<String>,
    weapon: String,
): RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = name,
    npcs = npcs,
    mainTable = rsPlayerWeightedTable(total = 128) {
        name(name)
        20 weight weapon count 1
        20 weight "obj.iron_chainbody" count 1
        28 weight nothing()
        20 weight "obj.coins" count 12
        20 weight "obj.oil_lantern_unlit" count 1
        20 weight "obj.tinderbox" count 1
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 1 weight "obj.rag_cave_goblin_bone" count 1 condition {
            player -> player.isOnQuest("quest_ragandboneman2")
        }
        1 outOf 5000 weight "obj.champions_challenge_goblin" count 1
    },
)
