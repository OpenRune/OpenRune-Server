package org.rsmod.content.drops.tables.monsters

import dtx.core.singleRollable
import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val oborDropTable: RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = "Obor Drops",
        npcs = npcs("npc.hillgiant_boss"),
        guaranteed =
            rsPlayerGuaranteedTable {
                "obj.giant_bones" count 1 condition { player -> player.members }
                "obj.big_bones" count 1 condition { player -> !player.members }
                add(
                    singleRollable<Player, DropRollItem> {
                        selectResult { player, args ->
                            (if (player.members) MEMBERS_ROLL else FREE_ROLL).roll(player, args)
                        }
                    }
                )
            },
        tertiaries =
            rsPlayerTertiaryTable {
                1 outOf 25 weight "obj.arceuus_corpse_giant" count 1 condition { it.members }
                1 outOf 400 weight "obj.dorgesh_construction_bone" count 1 condition { it.members }
                1 outOf 5000 weight "obj.champions_challenge_giant" count 1 condition { it.members }
                2 outOf 10025 weight "obj.dorgesh_construction_bone_curved" count 1 condition {
                    it.members
                }
                1 outOf 50 chance clue(ClueTier.Beginner)
            },
    )

private val MEMBERS_MAIN =
    rsPlayerWeightedTable(total = 127) {
        name("Obor Drops (Members)")
        5 weight "obj.iron_full_helm" count 1
        4 weight "obj.iron_dagger" count 1
        3 weight "obj.iron_kiteshield" count 1
        2 weight "obj.steel_longsword" count 1
        6 weight "obj.iron_arrow" count 3
        3 weight "obj.firerune" count 15
        3 weight "obj.waterrune" count 7
        3 weight "obj.lawrune" count 2
        2 weight "obj.steel_arrow" count 10
        2 weight "obj.mindrune" count 3
        2 weight "obj.cosmicrune" count 2
        2 weight "obj.naturerune" count 6
        1 weight "obj.chaosrune" count 2
        1 weight "obj.deathrune" count 2
        14 weight "obj.coins" count 38
        10 weight "obj.coins" count 52
        8 weight "obj.coins" count 15
        6 weight "obj.coins" count 8
        2 weight "obj.coins" count 88
        11 weight "obj.limpwurt_root" count 1
        6 weight "obj.beer" count 1
        2 weight "obj.body_talisman" count 1
        1 weight nothing()
        7 weight SharedDropTables.herb
        18 weight SharedDropTables.seed
        3 weight SharedDropTables.gem
    }

private val FREE_MAIN =
    rsPlayerWeightedTable(total = 127) {
        name("Obor Drops (Free)")
        5 weight "obj.iron_full_helm" count 1
        4 weight "obj.iron_dagger" count 1
        3 weight "obj.iron_kiteshield" count 1
        2 weight "obj.steel_longsword" count 1
        6 weight "obj.iron_arrow" count 3
        3 weight "obj.firerune" count 15
        3 weight "obj.waterrune" count 7
        3 weight "obj.lawrune" count 2
        2 weight "obj.steel_arrow" count 10
        2 weight "obj.mindrune" count 3
        2 weight "obj.cosmicrune" count 2
        2 weight "obj.naturerune" count 6
        1 weight "obj.chaosrune" count 2
        1 weight "obj.deathrune" count 2
        14 weight "obj.coins" count 38
        10 weight "obj.coins" count 52
        8 weight "obj.coins" count 15
        6 weight "obj.coins" count 8
        2 weight "obj.coins" count 88
        11 weight "obj.limpwurt_root" count 1
        6 weight "obj.beer" count 1
        2 weight "obj.body_talisman" count 1
        1 weight nothing()
        7 weight "obj.coins" count 10
        18 weight "obj.coins" count 5
        3 weight SharedDropTables.freeGem
    }

// UNVERIFIED: that the key replaces the main drop, as it does for Hill Giants.
private val MEMBERS_ROLL =
    rsPlayerWeightedTable(total = 16) {
        name("Obor Key or Drops (Members)")
        1 weight "obj.hillgiant_boss_key" count 1
        15 weight MEMBERS_MAIN
    }

private val FREE_ROLL =
    rsPlayerWeightedTable(total = 16) {
        name("Obor Key or Drops (Free)")
        1 weight "obj.hillgiant_boss_key" count 1
        15 weight FREE_MAIN
    }
