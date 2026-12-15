package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val yamaDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Yama Drops",
    npcs = npcs("npc.yama_throne_occupied", "npc.yama_throne_unoccupied"),
    mainTable = rsPlayerWeightedTable(total = 78) {
        name("Yama Drops")
        15 weight rsPlayerGuaranteedTable {
            add(
                rsPlayerWeightedTable {
                    1 weight "obj.pineapple_pizza" count 3..4
                    1 weight "obj.wild_pie" count 3..4
                },
            )
            add(
                rsPlayerWeightedTable {
                    1 weight "obj.3doseprayerrestore" count 2
                    1 weight "obj.brutal_2dose2restore" count 2
                },
            )
            add(
                rsPlayerWeightedTable {
                    1 weight "obj.1dose2combat" count 1
                    1 weight "obj.brutal_2dosepotionofzamorak" count 1
                },
            )
        }
        2 weight "obj.dragon_plateskirt" count 1
        2 weight "obj.dragon_platelegs" count 1
        5 weight "obj.demonic_tallow_barrel_full" count 1
        contributionCount {
            5 weight "obj.cert_rune_chainbody" count 8
            4 weight "obj.cert_battlestaff" count 40
            3 weight "obj.cert_rune_platebody" count 8
            3 weight "obj.bloodrune" count 400
            3 weight "obj.lawrune" count 150
            2 weight "obj.smokerune" count 350
            2 weight "obj.soulrune" count 500
            2 weight "obj.soulrune" count 1000
            1 weight "obj.firerune" count 40000
            1 weight "obj.wrathrune" count 800
            7 weight "obj.cosmic_soul_catalyst" count 850
            7 weight "obj.diabolic_worms" count 90
            4 weight "obj.teleportscroll_chasmoffire" count 6
            3 weight "obj.cert_emerald" count 40
            3 weight "obj.cert_ruby" count 40
            3 weight "obj.cert_diamond" count 40
            1 weight "obj.xbows_bolt_tips_onyx" count 150
        }
        contributionRate {
            boosted {
                1 outOf 120 separate rsPlayerWeightedTable {
                    2 weight "obj.soulflame_horn" count 1
                    1 weight "obj.oathplate_helm" count 1
                    1 weight "obj.oathplate_chest" count 1
                    1 weight "obj.oathplate_legs" count 1
                }
            }
            1 outOf 12 separate "obj.yama_dossier" count 1
        }
        1 outOf 33 separate "obj.forgotten_lockbox" count 1
        contributionCount { 1 outOf 17 separate "obj.oathplate_shards" count 12 }
    },
    tertiaries = rsPlayerTertiaryTable {
        boosted { 1 outOf 2500 weight "obj.yamapet" count 1 }
        1 outOf 30 chance clue(ClueTier.Elite)
    },
)

@JvmField
public val yamaJunkDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Yama Junk Drops",
    mainTable = rsPlayerWeightedTable(total = 11) {
        name("Yama Junk Drops")
        3 weight "obj.cabbage" count 1
        3 weight "obj.black_bead" count 1
        3 weight "obj.spinach_roll" count 1
        2 weight "obj.yama_loot_poo" count 1
    },
)
