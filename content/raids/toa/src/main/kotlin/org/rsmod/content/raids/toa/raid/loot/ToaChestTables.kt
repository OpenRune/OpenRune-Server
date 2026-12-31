package org.rsmod.content.raids.toa.raid.loot

import dev.openrune.ServerCacheManager
import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import dtx.rs.RSWeightedTable
import dtx.rs.rsWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.enums.ToaEnums.toa_reward_raid_levels
import org.rsmod.game.entity.Player

private const val FIXED_QUANTITY = 0

internal object ToaChestTables {
    val commons: RSWeightedTable<Player, DropRollItem> = rsWeightedTable {
        name("Tombs of Amascut chest commons")
        1 weight perPoints("obj.coins", 1)
        1 weight perPoints("obj.deathrune", 20)
        1 weight perPoints("obj.soulrune", 40)
        1 weight perPoints("obj.cert_gold_ore", 90)
        1 weight perPoints("obj.dragon_dart_tip", 100)
        1 weight perPoints("obj.cert_mahogany_logs", 180)
        1 weight perPoints("obj.cert_sapphire", 200)
        1 weight perPoints("obj.cert_emerald", 250)
        1 weight perPoints("obj.cert_gold_bar", 250)
        1 weight perPoints("obj.cert_cactus_potato", 250)
        1 weight perPoints("obj.cert_raw_shark", 250)
        1 weight perPoints("obj.cert_ruby", 300)
        1 weight perPoints("obj.cert_diamond", 400)
        1 weight perPoints("obj.cert_raw_mantaray", 450)
        1 weight perPoints("obj.cert_cactus_spine", 600)
        1 weight perPoints("obj.cert_dragonstone", 600)
        1 weight perPoints("obj.cert_battlestaff", 1100)
        1 weight perPoints("obj.vial_coconut_milk", 1100)
        1 weight perPoints("obj.cert_lily_of_the_sands", 1100)
        1 weight perPoints("obj.toadflax_seed", 2000)
        1 weight perPoints("obj.ranarr_seed", 2500)
        1 weight perPoints("obj.torstol_seed", 3200)
        1 weight perPoints("obj.snapdragon_seed", 3200)
        1 weight perPoints("obj.cert_dragon_med_helm", 4000)
        1 weight perPoints("obj.magic_tree_seed", 6500)
        1 weight perPoints("obj.blood_essence_inactive", 7500)
        1 weight fixed("obj.toa_rune_cache")
    }

    private val uniqueTables = HashMap<Pair<Int, Int>, RSWeightedTable<Player, DropRollItem>>()

    fun rollCommon(player: Player): CommonDrop {
        val drop = player.roll(commons)
        return CommonDrop(drop.obj, drop.count.first)
    }

    fun rollUnique(player: Player, raidLevel: Int): String {
        val fang = ToaLootMath.fangWeight(raidLevel)
        val lightbearer = ToaLootMath.lightbearerWeight(raidLevel)
        val table = uniqueTables.getOrPut(fang to lightbearer) { uniques(fang, lightbearer) }
        return player.roll(table).obj
    }

    fun minRaidLevel(obj: String): Int =
        toa_reward_raid_levels[checkNotNull(ServerCacheManager.getItem(obj))] ?: 0

    private fun uniques(
        fang: Int,
        lightbearer: Int,
    ): RSWeightedTable<Player, DropRollItem> = rsWeightedTable {
        name("Tombs of Amascut chest uniques")
        fang weight DropRollItem("obj.osmumtens_fang", 1)
        lightbearer weight DropRollItem("obj.lightbearer", 1)
        30 weight DropRollItem("obj.elidinis_ward", 1)
        20 weight DropRollItem("obj.masori_mask", 1)
        20 weight DropRollItem("obj.masori_body", 1)
        20 weight DropRollItem("obj.masori_chaps", 1)
        10 weight DropRollItem("obj.tumekens_shadow_uncharged", 1)
    }

    private fun perPoints(obj: String, divisor: Int) = DropRollItem(obj, divisor)

    private fun fixed(obj: String) = DropRollItem(obj, FIXED_QUANTITY)

    private fun Player.roll(table: RSWeightedTable<Player, DropRollItem>): DropRollItem =
        when (val result = table.roll(this, ArgMap()).flatten()) {
            is RollResult.Single<DropRollItem> -> result.result
            else -> error("Weighted table '${table.tableIdentifier}' returned no single drop")
        }
}

internal class CommonDrop(val obj: String, val pointsPerUnit: Int)
