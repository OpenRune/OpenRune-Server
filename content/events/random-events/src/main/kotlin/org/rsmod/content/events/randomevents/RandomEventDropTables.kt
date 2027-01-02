package org.rsmod.content.events.randomevents

import dtx.core.Rollable
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.rsPlayerPrerollTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

object RandomEventDropTables {
    /** Shared by Rick Turpentine and the Mysterious Old Man. */
    val PRESENTS: Rollable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 150) {
            name("Random event presents")
            10 weight "obj.coins" count 80
            10 weight "obj.coins" count 160
            6 weight "obj.coins" count 240
            10 weight "obj.coins" count 320
            10 weight "obj.coins" count 480
            10 weight "obj.coins" count 640
            16 weight "obj.kebab" count 1
            14 weight "obj.spinach_roll" count 1
            32 weight "obj.uncut_sapphire" count 1
            16 weight "obj.uncut_emerald" count 1
            8 weight "obj.uncut_ruby" count 1
            2 weight "obj.uncut_diamond" count 1
            4 weight "obj.cosmic_talisman" count 1
            1 weight "obj.keyhalf1" count 1
            1 weight "obj.keyhalf2" count 1
        }

    /** Shared by the pillory and a passed exam of somebody who still has the book. */
    val GIFTS: Rollable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 120) {
            name("Random event gifts")
            10 weight "obj.coins" count 20
            10 weight "obj.coins" count 40
            6 weight "obj.coins" count 80
            10 weight "obj.coins" count 160
            10 weight "obj.coins" count 320
            10 weight "obj.coins" count 640
            32 weight "obj.uncut_sapphire" count 1
            16 weight "obj.uncut_emerald" count 1
            8 weight "obj.uncut_ruby" count 1
            2 weight "obj.uncut_diamond" count 1
            4 weight "obj.cosmic_talisman" count 1
            1 weight "obj.keyhalf1" count 1
            1 weight "obj.keyhalf2" count 1
        }

    val MYSTERY_BOX_PREROLL: Rollable<Player, DropRollItem> =
        rsPlayerPrerollTable { 1 outOf 256 weight "obj.stale_baguette" count 1 }

    val MYSTERY_BOX: Rollable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 300) {
            name("Mystery box")
            20 weight "obj.macro_genilamp" count 1
            20 weight "obj.cabbage" count 1
            20 weight "obj.diamond" count 1
            20 weight "obj.bucket_empty" count 1
            20 weight "obj.leaflet_dropper_flyer" count 1
            20 weight "obj.old_boot" count 1
            20 weight "obj.bodyrune" count 1
            20 weight "obj.onion" count 1
            20 weight "obj.mithril_scimitar" count 1
            20 weight "obj.casket" count 1
            20 weight "obj.steel_platebody" count 1
            20 weight "obj.naturerune" count 20
            20 weight clue(ClueTier.Easy)
            12 weight clue(ClueTier.Medium)
            8 weight clue(ClueTier.Hard)
            20 weight SharedDropTables.rareDrop
        }

    val MAZE_CHEST: Rollable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 10) {
            name("Maze chest")
            1 weight "obj.airrune" count 15
            1 weight "obj.waterrune" count 10
            1 weight "obj.earthrune" count 10
            1 weight "obj.firerune" count 10
            1 weight "obj.bronze_arrow" count 20
            1 weight "obj.bolt" count 10
            1 weight "obj.iron_arrow" count 15
            1 weight "obj.2dose1attack" count 1
            1 weight "obj.2dose1strength" count 1
            1 weight "obj.2dose1defense" count 1
        }

    val PRISON_PETE: Rollable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 5656) {
            name("Prison Pete")
            1194 weight "obj.macro_genilamp" count 1
            580 weight "obj.cert_uncut_ruby" count 4
            631 weight "obj.cert_uncut_diamond" count 3
            49 weight "obj.mithril_arrowheads" count 45..50
            65 weight "obj.ugthanki_kebab" count 2
            569 weight "obj.chaosrune" count 19..25
            555 weight "obj.lawrune" count 7..10
            1225 weight "obj.cert_unidentified_toadflax" count 6
            788 weight "obj.cert_unidentified_snapdragon" count 4
        }
}
