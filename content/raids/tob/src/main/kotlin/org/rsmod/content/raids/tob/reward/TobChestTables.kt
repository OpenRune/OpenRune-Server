package org.rsmod.content.raids.tob.reward

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import dtx.rs.RSWeightedTable
import dtx.rs.rsWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Player

/** Wiki (Monumental chest): the common rolls out of 30 and the uniques out of 19. */
internal object TobChestTables {
    val commons: RSWeightedTable<Player, DropRollItem> = rsWeightedTable {
        name("Theatre of Blood chest commons")
        2 weight DropRollItem("obj.cert_vial_blood", 45, 60)
        1 weight DropRollItem("obj.deathrune", 500, 600)
        1 weight DropRollItem("obj.bloodrune", 500, 600)
        1 weight DropRollItem("obj.swamp_tar", 500, 600)
        1 weight DropRollItem("obj.cert_coal", 500, 600)
        1 weight DropRollItem("obj.cert_gold_ore", 300, 360)
        1 weight DropRollItem("obj.cert_molten_glass", 200, 240)
        1 weight DropRollItem("obj.cert_adamantite_ore", 130, 156)
        1 weight DropRollItem("obj.cert_runite_ore", 60, 72)
        1 weight DropRollItem("obj.cert_wine_of_zamorak", 50, 60)
        1 weight DropRollItem("obj.cert_cactus_potato", 50, 60)
        1 weight DropRollItem("obj.cert_unidentified_cadantine", 50, 60)
        1 weight DropRollItem("obj.cert_unidentified_avantoe", 40, 48)
        1 weight DropRollItem("obj.cert_unidentified_toadflax", 37, 44)
        1 weight DropRollItem("obj.cert_unidentified_kwuarm", 36, 43)
        1 weight DropRollItem("obj.cert_unidentified_irit", 34, 40)
        1 weight DropRollItem("obj.cert_unidentified_ranarr", 30, 36)
        1 weight DropRollItem("obj.cert_unidentified_snapdragon", 27, 32)
        1 weight DropRollItem("obj.cert_unidentified_lantadyme", 26, 31)
        1 weight DropRollItem("obj.cert_unidentified_dwarf_weed", 24, 28)
        1 weight DropRollItem("obj.cert_unidentified_torstol", 18, 24)
        1 weight DropRollItem("obj.cert_battlestaff", 15, 18)
        1 weight DropRollItem("obj.cert_rune_battleaxe", 4)
        1 weight DropRollItem("obj.cert_rune_platebody", 4)
        1 weight DropRollItem("obj.cert_rune_chainbody", 4)
        1 weight DropRollItem("obj.palm_tree_seed", 3)
        1 weight DropRollItem("obj.yew_seed", 3)
        1 weight DropRollItem("obj.magic_tree_seed", 3)
        1 weight DropRollItem("obj.mahogany_seed", 10, 12)
    }

    val uniques: RSWeightedTable<Player, DropRollItem> = rsWeightedTable {
        name("Theatre of Blood chest uniques")
        8 weight DropRollItem("obj.infernal_defender_hilt", 1)
        2 weight DropRollItem("obj.ghrazi_rapier", 1)
        2 weight DropRollItem("obj.sanguinesti_staff_uncharged", 1)
        2 weight DropRollItem("obj.justiciar_faceguard", 1)
        2 weight DropRollItem("obj.justiciar_chestguard", 1)
        2 weight DropRollItem("obj.justiciar_leg_guards", 1)
        1 weight DropRollItem("obj.scythe_of_vitur_uncharged", 1)
    }

    fun rollCommon(player: Player, random: GameRandom): TobLootItem {
        val drop = player.roll(commons)
        return TobLootItem(drop.obj, drop.rollCount(random))
    }

    fun rollUnique(player: Player): String = player.roll(uniques).obj

    private fun Player.roll(table: RSWeightedTable<Player, DropRollItem>): DropRollItem =
        when (val result = table.roll(this, ArgMap()).flatten()) {
            is RollResult.Single<DropRollItem> -> result.result
            else -> error("Weighted table '${table.tableIdentifier}' returned no single drop")
        }
}
