package org.rsmod.content.drops.tables.shared

import dtx.rs.RSWeightedTable
import dtx.rs.rsWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.nothing
import org.rsmod.game.entity.Player

internal val revenantUniqueDropTable: RSWeightedTable<Player, DropRollItem> =
    rsWeightedTable(total = 5) {
        name("Revenant unique drop table")
        2 weight DropRollItem("obj.wild_cave_amulet", 1)
        1 weight DropRollItem("obj.wild_cave_bow_uncharged", 1)
        1 weight DropRollItem("obj.wild_cave_sceptre_uncharged", 1)
        1 weight DropRollItem("obj.wild_cave_chainmace_uncharged", 1)
    }

// UNVERIFIED: the wiki accounts for 39 of 40 rolls here and 21 of 22 below; the last one gives nothing.
internal val revenantArtefactDropTable: RSWeightedTable<Player, DropRollItem> =
    rsWeightedTable(total = 40) {
        name("Revenant artefact drop table")
        13 weight DropRollItem("obj.dragon_med_helm", 1)
        6 weight DropRollItem("obj.wild_cave_artifact_500", 1)
        4 weight DropRollItem("obj.wild_cave_artifact_1000", 1)
        2 weight DropRollItem("obj.wild_cave_artifact_2000", 1)
        3 weight DropRollItem("obj.wild_cave_obelisk_crystal", 1)
        1 weight DropRollItem("obj.wild_cave_artifact_4000", 1)
        1 weight DropRollItem("obj.wild_cave_artifact_8000", 1)
        1 weight DropRollItem("obj.wild_cave_artifact_16000", 1)
        4 weight DropRollItem("obj.yew_seed", 2..6)
        4 weight DropRollItem("obj.magic_tree_seed", 2..6)
        1 weight nothing()
    }

internal val revenantSkulledArtefactDropTable: RSWeightedTable<Player, DropRollItem> =
    rsWeightedTable(total = 22) {
        name("Skulled revenant artefact drop table")
        1 weight DropRollItem("obj.wild_cave_artifact_500", 1)
        4 weight DropRollItem("obj.wild_cave_artifact_1000", 1)
        2 weight DropRollItem("obj.wild_cave_artifact_2000", 1)
        3 weight DropRollItem("obj.wild_cave_obelisk_crystal", 1)
        1 weight DropRollItem("obj.wild_cave_artifact_4000", 1)
        1 weight DropRollItem("obj.wild_cave_artifact_8000", 1)
        1 weight DropRollItem("obj.wild_cave_artifact_16000", 1)
        4 weight DropRollItem("obj.yew_seed", 2..6)
        4 weight DropRollItem("obj.magic_tree_seed", 2..6)
        1 weight nothing()
    }

internal val revenantCommonDropTable: RSWeightedTable<Player, DropRollItem> =
    rsWeightedTable(total = 198) {
        name("Revenant common drop table")
        30 weight DropRollItem("obj.wild_cave_bracelet_uncharged", 1)
        10 weight DropRollItem("obj.battlestaff", 4)
        4 weight DropRollItem("obj.rune_full_helm", 2)
        4 weight DropRollItem("obj.rune_platebody", 2)
        4 weight DropRollItem("obj.rune_platelegs", 2)
        4 weight DropRollItem("obj.rune_kiteshield", 2)
        4 weight DropRollItem("obj.rune_warhammer", 2)
        1 weight DropRollItem("obj.dragon_platelegs", 1..2)
        1 weight DropRollItem("obj.dragon_plateskirt", 1..2)
        2 weight DropRollItem("obj.dragon_dagger", 2)
        2 weight DropRollItem("obj.dragon_longsword", 2)
        6 weight DropRollItem("obj.xbows_bolt_tips_dragonstone", 20..40)
        6 weight DropRollItem("obj.xbows_bolt_tips_onyx", 3..6)
        10 weight DropRollItem("obj.lawrune", 20..45)
        10 weight DropRollItem("obj.deathrune", 30..60)
        10 weight DropRollItem("obj.bloodrune", 50..100)
        12 weight DropRollItem("obj.cert_coal", 30..60)
        12 weight DropRollItem("obj.adamantite_bar", 4..6)
        8 weight DropRollItem("obj.runite_ore", 2..4)
        6 weight DropRollItem("obj.runite_bar", 2..3)
        8 weight DropRollItem("obj.dragonhide_black", 4)
        6 weight DropRollItem("obj.cert_plank_mahogany", 8..16)
        8 weight DropRollItem("obj.cert_yew_logs", 20..40)
        4 weight DropRollItem("obj.cert_magic_logs", 8..16)
        2 weight DropRollItem("obj.uncut_dragonstone", 2..5)
        8 weight DropRollItem("obj.blighted_mantaray", 10..15)
        6 weight DropRollItem("obj.blighted_4dose2restore", 1..3)
        10 weight DropRollItem("obj.teleportscroll_revenants", 1..5)
    }

// UNVERIFIED: the odds between the two, taken from the artefact table above.
internal val maledictusArtefactDropTable: RSWeightedTable<Player, DropRollItem> =
    rsWeightedTable(total = 10) {
        name("Revenant maledictus artefact drop table")
        6 weight DropRollItem("obj.wild_cave_artifact_500", 1)
        4 weight DropRollItem("obj.wild_cave_artifact_1000", 1)
    }

internal val revenantBlightedDropTable: RSWeightedTable<Player, DropRollItem> =
    rsWeightedTable(total = 100) {
        name("Revenant blighted supplies drop table")
        10 weight DropRollItem("obj.blighted_sack_icebarrage", 1..10)
        20 weight DropRollItem("obj.blighted_sack_entangle", 1..10)
        10 weight DropRollItem("obj.blighted_sack_teleblock", 1..10)
        10 weight DropRollItem("obj.blighted_sack_vengeance", 1..10)
        15 weight DropRollItem("obj.blighted_mantaray", 1..2)
        15 weight DropRollItem("obj.blighted_anglerfish", 1..2)
        10 weight DropRollItem("obj.blighted_karambwan", 1..2)
        5 weight DropRollItem("obj.blighted_4dose2restore", 1)
        5 weight DropRollItem("obj.teleportscroll_revenants", 1)
    }
