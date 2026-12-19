package org.rsmod.content.bosses.bryophyta

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.singleRollable
import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

internal const val BRYOPHYTA_CHEST_CLOSED = "loc.mossykey_chest_closed"

@field:RegisterDropTable
@JvmField
val bryophytaChestDropTable: RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = "Bryophyta Chest",
        locs = locs(BRYOPHYTA_CHEST_CLOSED),
        guaranteed =
            rsPlayerGuaranteedTable {
                add(clue(ClueTier.Beginner))
                add(
                    singleRollable<Player, DropRollItem> {
                        selectResult { player, args -> rollChestMain(player, args) }
                    }
                )
            },
        tertiaries =
            rsPlayerTertiaryTable {
                1 outOf 16 weight "obj.mossy_key" count 1
            },
    )

private fun rollChestMain(player: Player, args: ArgMap): RollResult<DropRollItem> =
    (if (player.members) MEMBERS_CHEST else FREE_CHEST).roll(player, args)

private val MEMBERS_HERBS =
    rsPlayerWeightedTable {
        32 weight "obj.unidentified_guam" count 1
        24 weight "obj.unidentified_marentill" count 1
        18 weight "obj.unidentified_tarromin" count 1
        14 weight "obj.unidentified_harralander" count 1
        11 weight "obj.unidentified_ranarr" count 1
        8 weight "obj.unidentified_irit" count 1
        6 weight "obj.unidentified_avantoe" count 1
        5 weight "obj.unidentified_kwuarm" count 1
        4 weight "obj.unidentified_cadantine" count 1
        3 weight "obj.unidentified_lantadyme" count 1
        3 weight "obj.unidentified_dwarf_weed" count 1
    }

private val MEMBERS_SEEDS =
    rsPlayerWeightedTable {
        137 weight "obj.limpwurt_seed" count 1
        131 weight "obj.strawberry_seed" count 1
        125 weight "obj.marrentill_seed" count 1
        92 weight "obj.jangerberry_bush_seed" count 1
        85 weight "obj.tarromin_seed" count 1
        83 weight "obj.wildblood_hop_seed" count 1
        63 weight "obj.watermelon_seed" count 1
        56 weight "obj.harralander_seed" count 1
        40 weight "obj.snape_grass_seed" count 1
        39 weight "obj.ranarr_seed" count 1
        34 weight "obj.whiteberry_bush_seed" count 1
        29 weight "obj.mushroom_seed" count 1
        27 weight "obj.toadflax_seed" count 1
        18 weight "obj.belladonna_seed" count 1
        18 weight "obj.irit_seed" count 1
        13 weight "obj.poisonivy_bush_seed" count 1
        12 weight "obj.avantoe_seed" count 1
        12 weight "obj.cactus_seed" count 1
        9 weight "obj.kwuarm_seed" count 1
        8 weight "obj.potato_cactus_seed" count 1
        5 weight "obj.snapdragon_seed" count 1
        4 weight "obj.cadantine_seed" count 1
        3 weight "obj.lantadyme_seed" count 1
        2 weight "obj.dwarf_weed_seed" count 1
        1 weight "obj.torstol_seed" count 1
    }

private val MEMBERS_CHEST =
    rsPlayerWeightedTable(total = 118) {
        name("Bryophyta Chest (Members)")
        6 weight "obj.rune_longsword" count 1
        6 weight "obj.rune_med_helm" count 2
        6 weight "obj.rune_chainbody" count 1
        6 weight "obj.rune_plateskirt" count 1
        6 weight "obj.rune_platelegs" count 1
        6 weight "obj.rune_sq_shield" count 1
        5 weight "obj.rune_sword" count 2
        3 weight "obj.cert_adamant_platebody" count 5
        3 weight "obj.cert_battlestaff" count 3
        1 weight "obj.adamant_kiteshield" count 3
        8 weight "obj.naturerune" count 100
        6 weight "obj.cosmicrune" count 100
        6 weight "obj.lawrune" count 100
        5 weight "obj.deathrune" count 100
        6 weight "obj.chaosrune" count 200
        5 weight "obj.chaosrune" count 100
        1 weight "obj.bloodrune" count 100
        1 weight "obj.adamant_arrow" count 100
        5 weight MEMBERS_HERBS
        6 weight MEMBERS_SEEDS
        6 weight "obj.runite_bar" count 2
        4 weight
            DropRollItem(
                "obj.cert_uncut_ruby",
                5,
                bonusDrops = listOf(DropRollItem("obj.cert_uncut_diamond", 5)),
            )
        3 weight "obj.cert_steel_bar" count 25
        5 weight "obj.coins" count 10_000
        2 weight "obj.coins" count 8_000
        boosted { 1 weight "obj.gb_moss_essence" count 1 }
    }

private val FREE_CHEST =
    rsPlayerWeightedTable(total = 118) {
        name("Bryophyta Chest (Free)")
        12 weight "obj.rune_platelegs" count 1
        6 weight "obj.rune_longsword" count 1
        5 weight "obj.rune_sword" count 2
        6 weight "obj.rune_med_helm" count 2
        3 weight "obj.rune_med_helm" count 1
        6 weight "obj.rune_chainbody" count 1
        6 weight "obj.rune_plateskirt" count 1
        6 weight "obj.rune_sq_shield" count 1
        1 weight "obj.adamant_kiteshield" count 3
        3 weight "obj.cert_adamant_platebody" count 5
        6 weight "obj.cosmicrune" count 100
        6 weight "obj.lawrune" count 100
        8 weight "obj.naturerune" count 100
        6 weight "obj.deathrune" count 100
        6 weight "obj.chaosrune" count 200
        5 weight "obj.chaosrune" count 100
        1 weight "obj.adamant_arrow" count 100
        6 weight "obj.runite_bar" count 2
        4 weight
            DropRollItem(
                "obj.cert_uncut_ruby",
                5,
                bonusDrops = listOf(DropRollItem("obj.cert_uncut_diamond", 5)),
            )
        3 weight "obj.cert_steel_bar" count 25
        5 weight "obj.coins" count 10_000
        2 weight "obj.coins" count 8_000
        5 weight "obj.cert_strength4" count 15
        boosted { 1 weight "obj.gb_moss_essence" count 1 }
    }
