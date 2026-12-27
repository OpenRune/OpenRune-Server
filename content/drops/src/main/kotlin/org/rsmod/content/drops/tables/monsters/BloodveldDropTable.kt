package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.dropRollable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.brimstoneKeyRoll
import org.rsmod.content.drops.hasWildernessClueBoost
import org.rsmod.content.drops.shouldDropLootingBag
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val bloodveldDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Bloodveld Drops",
    npcs = npcs("npc.godwars_bloodveld", "npc.slayer_bloodveld", "npc.slayer_bloodveld_baby", "npc.slayer_bloodveld_baby_strongholdcave", "npc.slayer_bloodveld_strongholdcave"),
    mainTable = rsPlayerWeightedTable(total = 128) {
        name("Bloodveld Drops")
        4 weight "obj.steel_axe" count 1
        4 weight "obj.steel_full_helm" count 1
        2 weight "obj.steel_scimitar" count 1
        1 weight "obj.black_armoured_boots" count 1
        1 weight "obj.mithril_sq_shield" count 1
        1 weight "obj.mithril_chainbody" count 1
        1 weight "obj.rune_med_helm" count 1
        8 weight "obj.firerune" count 60
        3 weight "obj.bloodrune" count 3
        5 weight "obj.bloodrune" count 10
        1 weight "obj.bloodrune" count 30
        7 weight "obj.coins" count 10
        29 weight "obj.coins" count 40
        30 weight "obj.coins" count 120
        10 weight "obj.coins" count 200
        1 weight "obj.coins" count 450
        7 weight dropRollable(
            DropRollItem("obj.big_bones", 1, bonusDrops = listOf(DropRollItem("obj.bones", 1)))
        )
        3 weight dropRollable(
            DropRollItem("obj.big_bones", 3, bonusDrops = listOf(DropRollItem("obj.bones", 1)))
        )
        2 weight "obj.gold_ore" count 1
        3 weight "obj.meat_pizza" count 1

        1 weight SharedDropTables.herb
        4 weight SharedDropTables.gem
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 3 weight "obj.looting_bag" count 1 condition {
            player -> player.shouldDropLootingBag()
        }
        1 outOf 35 weight "obj.arceuus_corpse_bloodveld_initial" count 1
        onBuilder { brimstoneKeyRoll(konarTaskBonus = true) }
        1 outOf 243 chance clue(ClueTier.Hard) { player -> !player.hasWildernessClueBoost() }
        1 outOf 128 chance clue(ClueTier.Hard) { player -> player.hasWildernessClueBoost() }
    },
)
