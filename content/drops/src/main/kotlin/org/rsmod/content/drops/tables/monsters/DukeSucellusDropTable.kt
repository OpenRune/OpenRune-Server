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
public val dukeSucellusDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Duke Sucellus Drops",
    npcs = npcs("npc.duke_sucellus_asleep", "npc.duke_sucellus_asleep_quest", "npc.duke_sucellus_awake", "npc.duke_sucellus_awake_quest", "npc.duke_sucellus_dead", "npc.duke_sucellus_dead_quest", "npc.duke_sucellus_inactive", "npc.duke_sucellus_inactive_quest"),
    mainTable = dt2MainTable(
        uniqueOneIn = 90,
        unique = rsPlayerWeightedTable {
            1 weight "obj.soulreaper_axe_eye" count 1
            3 weight vestigeProgressRoll("varp.duke_sucellus_vestige_progress", "obj.magus_vestige")
            3 weight "obj.chromium_ingot" count 1
            1 weight rsPlayerWeightedTable {
                1 weight "obj.virtus_mask" count 1
                1 weight "obj.virtus_top" count 1
                1 weight "obj.virtus_legs" count 1
            }
        },
        orbOneIn = 48,
        tablet = "obj.duke_sucellus_tablet",
        quartz = "obj.ice_quartz",
        supplies = dropRollable(
            DropRollItem(
                "obj.pineapple_pizza",
                3..4,
                bonusDrops = listOf(
                    DropRollItem("obj.3doseprayerrestore", 1),
                    DropRollItem("obj.2dose2combat", 1),
                ),
            ),
        ),
        standard = rsPlayerWeightedTable {
            1 weight dt2Drop("obj.cert_bronze_chainbody", 11, 17)
            1 weight dt2Drop("obj.cert_mithril_chainbody", 5, 7)
            1 weight dt2Drop("obj.cert_adamant_chainbody", 6, 10)
            1 weight dt2Drop("obj.dragon_platelegs", 5, 7)
            1 weight dt2Drop("obj.cert_blankrune_high", 200, 300)
            1 weight dt2Drop("obj.cert_iron_ore", 63, 95)
            8 weight dt2Drop("obj.cert_coal", 216, 325)
            1 weight dt2Drop("obj.cert_mithril_ore", 33, 50)
            8 weight dt2Drop("obj.cert_adamantite_ore", 75, 112)
            2 weight dt2Drop("obj.cert_runite_ore", 30, 45)
            1 weight dt2Drop("obj.cert_sapphire", 28, 42)
            1 weight dt2Drop("obj.cert_emerald", 28, 42)
            1 weight dt2Drop("obj.cert_ruby", 28, 42)
            5 weight dt2Drop("obj.cert_uncut_ruby", 41, 62)
            5 weight dt2Drop("obj.cert_uncut_diamond", 41, 62)
            1 weight dt2Drop("obj.cert_bronze_bar", 63, 95)
            2 weight dt2Drop("obj.dragon_arrowheads", 166, 250)
            8 weight dt2Drop("obj.rune_javelin_head", 60, 90)
            8 weight dt2Drop("obj.dragon_javelin_head", 60, 90)
            1 weight dt2Drop("obj.cert_raw_seaturtle", 200, 300)
            1 weight dt2Drop("obj.airrune", 200, 300)
            8 weight dt2Drop("obj.mistrune", 100, 150)
            9 weight dt2Drop("obj.chaosrune", 100, 150)
            2 weight dt2Drop("obj.soulrune", 666, 1000)
        },
    ),
    tertiaries = rsPlayerTertiaryTable {
        onBuilder { brimstoneKeyRoll() }
        1 outOf 2500 weight "obj.dukesucelluspet" count 1
        1 outOf 1 weight "obj.dt2_sanguine_torva_kit" count 1 killCondition { player, npc, _ ->
            player.shouldDropSanguineTorvaKit(npc, "obj.dt2_sanguine_torva_kit")
        }
        1 outOf 160 chance clue(ClueTier.Easy)
        1 outOf 160 chance clue(ClueTier.Medium)
        1 outOf 160 chance clue(ClueTier.Hard)
        1 outOf 160 chance clue(ClueTier.Elite)
    },
)
