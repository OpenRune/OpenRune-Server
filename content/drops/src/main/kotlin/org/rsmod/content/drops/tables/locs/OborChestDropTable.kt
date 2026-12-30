package org.rsmod.content.drops.tables.locs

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

@field:RegisterDropTable
@JvmField
public val oborChestDropTable: RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = "Obor Chest",
        locs = locs("loc.giantkey_chest_closed"),
        guaranteed =
            rsPlayerGuaranteedTable {
                add(clue(ClueTier.Beginner))
                "obj.arceuus_corpse_giant" count 1 condition { player -> player.members }
            },
        mainTable =
            rsPlayerWeightedTable(total = 118) {
                name("Obor Chest")
                5 weight "obj.rune_longsword" count 1
                5 weight "obj.rune_full_helm" count 1
                6 weight "obj.rune_med_helm" count 1
                4 weight "obj.rune_battleaxe" count 1
                3 weight "obj.rune_kiteshield" count 1
                3 weight "obj.rune_chainbody" count 1
                3 weight "obj.rune_platelegs" count 1
                3 weight "obj.rune_plateskirt" count 1
                3 weight "obj.rune_2h_sword" count 1
                12 weight "obj.lawrune" count 50..99
                12 weight "obj.cosmicrune" count 60..119
                10 weight "obj.chaosrune" count 100..199
                10 weight "obj.deathrune" count 40..79
                7 weight "obj.naturerune" count 40..79
                6 weight "obj.coins" count 10_000..15_000
                4 weight "obj.coins" count 12_000..20_000
                8 weight "obj.cert_limpwurt_root" count 20
                8 weight "obj.cert_big_bones" count 50
                5 weight
                    DropRollItem(
                        "obj.cert_uncut_ruby",
                        5,
                        bonusDrops = listOf(DropRollItem("obj.cert_uncut_diamond", 5)),
                    )
                boosted { 1 weight "obj.hillgiant_boss_club" count 1 }
            },
        tertiaries =
            rsPlayerTertiaryTable { 1 outOf 16 weight "obj.hillgiant_boss_key" count 1 },
    )
