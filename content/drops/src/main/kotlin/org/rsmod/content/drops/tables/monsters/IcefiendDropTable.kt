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
import org.rsmod.content.drops.hasWildernessClueBoost
import org.rsmod.content.drops.shouldDropLootingBag
import org.rsmod.content.drops.standsIn
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val icefiendDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Icefiend Drops",
    npcs = npcs("npc.godwars_icefiend_1", "npc.slayer_icefiend_1"),
    mainTable = rsPlayerWeightedTable(total = 128) {
        name("Icefiend Drops")
        1 weight "obj.airrune" count 1..5
        4 weight "obj.waterrune" count 1..5
        112 weight nothing()
        4 weight "obj.coins" count 1..30
        4 weight "obj.coins" count 1..20

        3 weight SharedDropTables.gem
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 8 weight "obj.looting_bag" count 1 condition {
            player -> player.shouldDropLootingBag()
        }
        1 outOf 1373 weight "obj.varlamore_key_half_1" count 1 killCondition standsIn("area.tapoyauik")
        1 outOf 150 weight "obj.frozen_tear" count 5 killCondition standsIn("area.tapoyauik")
        1 outOf 121 chance clue(ClueTier.Easy) { player -> !player.hasWildernessClueBoost() }
        1 outOf 64 chance clue(ClueTier.Easy) { player -> player.hasWildernessClueBoost() }
    },
)
