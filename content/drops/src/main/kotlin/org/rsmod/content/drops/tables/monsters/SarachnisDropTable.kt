package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.brimstoneKeyRoll
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.content.drops.tatteredPageRoll
import org.rsmod.game.entity.Player

private val STANDARD_LOOT = rsPlayerWeightedTable(total = 800) {
    name("Sarachnis standard drops")
    16 weight "obj.cert_battlestaff" count 8..10
    16 weight "obj.rune_platebody" count 1
    16 weight "obj.rune_med_helm" count 1
    16 weight "obj.rune_2h_sword" count 1
    40 weight "obj.bloodrune" count 80..100
    40 weight "obj.chaosrune" count 175..200
    40 weight "obj.cosmicrune" count 125..150
    40 weight "obj.deathrune" count 80..100
    40 weight "obj.soulrune" count 80..100
    16 weight "obj.mithril_arrow" count 450..600
    16 weight "obj.xbows_crossbow_bolts_mithril" count 175..225
    48 weight "obj.cert_mithril_ore" count 60..90
    40 weight "obj.cert_dragonhide_red" count 15..25
    32 weight "obj.cert_uncut_sapphire" count 20..30
    24 weight "obj.cert_adamantite_ore" count 30..40
    24 weight "obj.cert_uncut_emerald" count 20..30
    16 weight "obj.xbows_bolt_tips_onyx" count 8..10
    16 weight "obj.cert_uncut_ruby" count 20..30
    8 weight "obj.cert_runite_ore" count 4..6
    8 weight "obj.cert_uncut_diamond" count 20..30
    48 weight "obj.coins" count 17000..25000
    40 weight "obj.cert_dragon_bones" count 10..15
    40 weight "obj.potato_egg+tomato" count 5..8
    16 weight "obj.cert_weapon_poison++" count 4..6
    8 weight "obj.crystal_key" count 1
    8 weight "obj.cert_village_spider_carcass" count 10
    15 weight "obj.cert_unidentified_kwuarm" count 10..15
    12 weight "obj.cert_unidentified_dwarf_weed" count 10..15
    12 weight "obj.cert_unidentified_cadantine" count 10..15
    10 weight "obj.cert_unidentified_avantoe" count 5..10
    9 weight "obj.cert_unidentified_lantadyme" count 10..15
    8 weight "obj.cert_unidentified_snapdragon" count 5..10
    8 weight "obj.cert_unidentified_ranarr" count 5..10
    6 weight "obj.cert_unidentified_torstol" count 5..10
    8 weight SharedDropTables.gem
    8 weight "obj.maple_seed" count 2
    8 weight "obj.papaya_tree_seed" count 2
    8 weight "obj.yew_seed" count 1
    16 weight SharedDropTables.rareSeed
}

@field:RegisterDropTable
@JvmField
public val sarachnisDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Sarachnis Drops",
    npcs = npcs("npc.sarachnis"),
    mainTable = rsPlayerWeightedTable(total = 384) {
        name("Sarachnis Drops")
        2 weight "obj.dragon_med_helm" count 1
        boosted { 1 weight "obj.sarachnis_cudgel" count 1 }
        381 weight STANDARD_LOOT
    },
    tertiaries = rsPlayerTertiaryTable {
        onBuilder { tatteredPageRoll(5) }
        1 outOf 20 weight "obj.hosdun_egg_sac_full" count 1
        1 outOf 15 weight "obj.hosdun_grubby_key" count 1
        onBuilder { brimstoneKeyRoll() }
        1 outOf 50 weight "obj.slayer_spider_silk" count 1
        1 outOf 2000 weight "obj.jar_of_eyes" count 1
        1 outOf 3000 weight "obj.sarachnispet" count 1
        1 outOf 38 chance clue(ClueTier.Hard)
        1 outOf 57 chance clue(ClueTier.Elite)
    },
)
