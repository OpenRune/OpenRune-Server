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
import org.rsmod.content.drops.dt2Drop
import org.rsmod.content.drops.dt2MainTable
import org.rsmod.content.drops.shouldDropSanguineTorvaKit
import org.rsmod.content.drops.vestigeProgressRoll
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val vardorvisDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Vardorvis Drops",
    npcs = npcs("npc.vardorvis", "npc.vardorvis_base_postquest", "npc.vardorvis_base_quest", "npc.vardorvis_cutscene", "npc.vardorvis_quest"),
    mainTable = dt2MainTable(
        uniqueOneIn = 136,
        unique = rsPlayerWeightedTable {
            1 weight "obj.soulreaper_axe_head" count 1
            3 weight vestigeProgressRoll("varp.vardorvis_vestige_progress", "obj.ultor_vestige")
            3 weight "obj.chromium_ingot" count 1
            1 weight rsPlayerWeightedTable {
                1 weight "obj.virtus_mask" count 1
                1 weight "obj.virtus_top" count 1
                1 weight "obj.virtus_legs" count 1
            }
        },
        orbOneIn = 80,
        tablet = "obj.vardorvis_tablet",
        quartz = "obj.blood_quartz",
        supplies = dropRollable(
            DropRollItem(
                "obj.potato_tuna+sweetcorn",
                3..4,
                bonusDrops = listOf(
                    DropRollItem("obj.3doseprayerrestore", 1),
                    DropRollItem("obj.2dose2combat", 1),
                ),
            ),
        ),
        standard = rsPlayerWeightedTable {
            1 weight dt2Drop("obj.cert_blankrune_high", 120, 180)
            1 weight dt2Drop("obj.cert_iron_ore", 38, 57)
            1 weight dt2Drop("obj.cert_silver_ore", 38, 57)
            8 weight dt2Drop("obj.cert_coal", 130, 195)
            1 weight dt2Drop("obj.cert_mithril_ore", 38, 57)
            8 weight dt2Drop("obj.cert_adamantite_ore", 45, 67)
            2 weight dt2Drop("obj.cert_runite_ore", 18, 27)
            1 weight dt2Drop("obj.cert_sapphire", 17, 25)
            1 weight dt2Drop("obj.cert_emerald", 17, 25)
            1 weight dt2Drop("obj.cert_ruby", 17, 25)
            5 weight dt2Drop("obj.cert_uncut_ruby", 25, 37)
            5 weight dt2Drop("obj.cert_uncut_diamond", 25, 37)
            8 weight dt2Drop("obj.rune_javelin_head", 36, 54)
            8 weight dt2Drop("obj.dragon_javelin_head", 36, 54)
            2 weight dt2Drop("obj.dragon_dart_tip", 100, 150)
            1 weight dt2Drop("obj.cert_raw_shark", 200, 300)
            1 weight dt2Drop("obj.bronze_javelin", 42, 63)
            1 weight dt2Drop("obj.mithril_javelin", 42, 63)
            1 weight dt2Drop("obj.adamant_javelin", 42, 63)
            1 weight dt2Drop("obj.xbows_crossbow_bolts_runite_tipped_onyx_enchanted", 60, 90)
            1 weight dt2Drop("obj.mindrune", 120, 180)
            1 weight dt2Drop("obj.firerune", 120, 180)
            8 weight dt2Drop("obj.lavarune", 200, 300)
            8 weight dt2Drop("obj.bloodrune", 200, 300)
            2 weight dt2Drop("obj.soulrune", 400, 600)
        },
    ),
    tertiaries = rsPlayerTertiaryTable {
        onBuilder { brimstoneKeyRoll() }
        1 outOf 1 weight "obj.dt2_sanguine_torva_kit" count 1 killCondition { player, npc, _ ->
            player.shouldDropSanguineTorvaKit(npc, "obj.dt2_sanguine_torva_kit")
        }
        1 outOf 3000 weight "obj.vardorvispet" count 1
        1 outOf 160 chance clue(ClueTier.Easy)
        1 outOf 160 chance clue(ClueTier.Medium)
        1 outOf 160 chance clue(ClueTier.Hard)
        1 outOf 160 chance clue(ClueTier.Elite)
    },
)
