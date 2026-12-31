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
        1 weight "obj.cosmic_soul_catalyst" count 1500
        1 weight "obj.cert_iron_ore" count 57
        1 weight "obj.cert_silver_ore" count 57
        8 weight "obj.cert_coal" count 195
        8 weight "obj.cert_gold_ore" count 67
        1 weight "obj.cert_adamantite_ore" count 57
        2 weight "obj.cert_runite_ore" count 27
        1 weight "obj.cert_sapphire" count 25
        1 weight "obj.cert_emerald" count 25
        1 weight "obj.cert_ruby" count 25
        5 weight "obj.cert_uncut_ruby" count 37
        5 weight "obj.cert_uncut_diamond" count 37
        8 weight "obj.dragon_javelin_head" count 54
        2 weight "obj.dragon_bolts_unfeathered" count 150
        1 weight "obj.xbows_bolt_tips_onyx" count 90
        1 weight "obj.cert_raw_mantaray" count 180
        8 weight "obj.anglerfish" count 4
        1 weight "obj.bronze_arrow" count 63
        1 weight "obj.mithril_arrow" count 63
        1 weight "obj.adamant_arrow" count 63
        8 weight "obj.rune_arrow" count 54
        1 weight "obj.bodyrune" count 180
        1 weight "obj.earthrune" count 180
        8 weight "obj.smokerune" count 300
        2 weight "obj.soulrune" count 600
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
