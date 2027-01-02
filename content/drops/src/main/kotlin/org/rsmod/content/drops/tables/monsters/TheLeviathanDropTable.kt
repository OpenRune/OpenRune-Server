package org.rsmod.content.drops.tables.monsters

import dtx.core.Single
import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.brimstoneKeyRoll
import org.rsmod.content.drops.dt2Drop
import org.rsmod.content.drops.dt2Unique
import org.rsmod.content.drops.shouldDropSanguineTorvaKit
import org.rsmod.content.drops.vestigeProgressRoll
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val theLeviathanDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "The Leviathan Drops",
    npcs = npcs("npc.leviathan", "npc.leviathan_cutscene", "npc.leviathan_quest"),
    mainTable = rsPlayerWeightedTable(total = 100) {
        name("The Leviathan Drops")
        1 weight dt2Drop("obj.cosmic_soul_catalyst", 1500, 2250)
        1 weight dt2Drop("obj.cert_iron_ore", 57, 85)
        1 weight dt2Drop("obj.cert_silver_ore", 57, 85)
        8 weight dt2Drop("obj.cert_coal", 195, 292)
        8 weight dt2Drop("obj.cert_gold_ore", 67, 101)
        1 weight dt2Drop("obj.cert_adamantite_ore", 57, 85)
        2 weight dt2Drop("obj.cert_runite_ore", 27, 40)
        1 weight dt2Drop("obj.cert_sapphire", 25, 38)
        1 weight dt2Drop("obj.cert_emerald", 25, 38)
        1 weight dt2Drop("obj.cert_ruby", 25, 38)
        5 weight dt2Drop("obj.cert_uncut_ruby", 37, 56)
        5 weight dt2Drop("obj.cert_uncut_diamond", 37, 56)
        8 weight dt2Drop("obj.dragon_javelin_head", 54, 81)
        2 weight dt2Drop("obj.dragon_bolts_unfeathered", 150, 225)
        1 weight dt2Drop("obj.xbows_bolt_tips_onyx", 90, 135)
        1 weight dt2Drop("obj.cert_raw_mantaray", 180, 270)
        8 weight dt2Drop("obj.anglerfish", 4, 6)
        1 weight dt2Drop("obj.bronze_arrow", 63, 94)
        1 weight dt2Drop("obj.mithril_arrow", 63, 94)
        1 weight dt2Drop("obj.adamant_arrow", 63, 94)
        8 weight dt2Drop("obj.rune_arrow", 54, 81)
        1 weight dt2Drop("obj.bodyrune", 180, 270)
        1 weight dt2Drop("obj.earthrune", 180, 270)
        8 weight dt2Drop("obj.smokerune", 300, 450)
        2 weight dt2Drop("obj.soulrune", 600, 900)
        dt2Unique(1, 768, Single(DropRollItem("obj.soulreaper_axe_lure", 1)))
        dt2Unique(3, 768, vestigeProgressRoll("varp.leviathan_vestige_progress", "obj.venator_vestige"))
        dt2Unique(3, 768, Single(DropRollItem("obj.chromium_ingot", 1)))
        dt2Unique(
            3,
            2304,
            rsPlayerWeightedTable {
                1 weight "obj.virtus_mask" count 1
                1 weight "obj.virtus_top" count 1
                1 weight "obj.virtus_legs" count 1
            },
        )
        1 outOf 26 separate "obj.leviathan_tablet" count 1 condition { player ->
            // Drops Need Manual: The scarred tablet will become more common at an unknown rate as kill count increases until the first drop is received. Afterwards, the item will no longer be dropped.
            !CollectionLog.hasObtained(player, "obj.leviathan_tablet")
        }
        1 outOf 54 separate "obj.dt2_awakeners_orb" count 1
        1 outOf 206 separate "obj.smoke_quartz" count 1
        3 outOf 5 separate rsPlayerWeightedTable {
            1 weight "obj.3doseprayerrestore" count 1
            1 weight "obj.2doserangerspotion" count 1
            1 weight "obj.seaturtle" count 3..4
        }
        22 weight nothing()
    },
    tertiaries = rsPlayerTertiaryTable {
        onBuilder { brimstoneKeyRoll() }
        1 outOf 2500 weight "obj.leviathanpet" count 1
        1 outOf 1 weight "obj.dt2_sanguine_torva_kit" count 1 killCondition { player, npc, _ ->
            player.shouldDropSanguineTorvaKit(npc, "obj.dt2_sanguine_torva_kit")
        }
        1 outOf 152 chance clue(ClueTier.Easy)
        1 outOf 152 chance clue(ClueTier.Medium)
        1 outOf 152 chance clue(ClueTier.Hard)
        1 outOf 152 chance clue(ClueTier.Elite)
    },
)
