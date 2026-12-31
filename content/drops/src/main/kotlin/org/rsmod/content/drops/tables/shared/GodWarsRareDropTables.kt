package org.rsmod.content.drops.tables.shared

import dtx.rs.RSWeightedTable
import dtx.rs.rsWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.game.entity.Player

private val godWarsCoins = DropRollItem("obj.coins", 19_500..20_000)

private val godWarsMegaRareDropTable: RSWeightedTable<Player, DropRollItem> =
    rsWeightedTable(total = 128) {
        name("God Wars mega-rare drop table")
        113 weight godWarsCoins
        8 weight DropRollItem("obj.rune_spear", 1)
        4 weight DropRollItem("obj.dragonshield_a", 1)
        3 weight DropRollItem("obj.dragon_spear", 1)
    }

internal val godWarsGemDropTable: RSWeightedTable<Player, DropRollItem> =
    rsWeightedTable(total = 128) {
        name("God Wars gem drop table")
        63 weight godWarsCoins
        32 weight DropRollItem("obj.uncut_sapphire", 1)
        16 weight DropRollItem("obj.uncut_emerald", 1)
        8 weight DropRollItem("obj.uncut_ruby", 1)
        3 weight DropRollItem("obj.chaos_talisman", 1)
        2 weight DropRollItem("obj.uncut_diamond", 1)
        1 weight DropRollItem("obj.rune_javelin", 5)
        1 weight DropRollItem("obj.keyhalf1", 1)
        1 weight DropRollItem("obj.keyhalf2", 1)
        1 weight godWarsMegaRareDropTable
    }

/** Gives coins wherever the ordinary rare drop table gives nothing, and ignores the ring of wealth. */
internal val godWarsRareDropTable: RSWeightedTable<Player, DropRollItem> =
    rsWeightedTable(total = 128) {
        name("God Wars rare drop table")
        20 weight godWarsCoins
        20 weight godWarsGemDropTable
        15 weight godWarsMegaRareDropTable
        21 weight DropRollItem("obj.keyhalf2", 1)
        20 weight DropRollItem("obj.keyhalf1", 1)
        5 weight DropRollItem("obj.rune_sword", 1)
        3 weight DropRollItem("obj.naturerune", 62..67)
        3 weight DropRollItem("obj.rune_2h_sword", 1)
        3 weight DropRollItem("obj.rune_battleaxe", 1)
        2 weight DropRollItem("obj.lawrune", 40..45)
        2 weight DropRollItem("obj.deathrune", 40..45)
        2 weight DropRollItem("obj.steel_arrow", 145..150)
        2 weight DropRollItem("obj.rune_arrow", 38..43)
        2 weight DropRollItem("obj.adamant_javelin", 15..20)
        2 weight DropRollItem("obj.rune_sq_shield", 1)
        2 weight DropRollItem("obj.dragonstone", 1)
        2 weight DropRollItem("obj.cert_silver_ore", 100)
        1 weight DropRollItem("obj.rune_kiteshield", 1)
        1 weight DropRollItem("obj.dragon_med_helm", 1)
    }

internal fun godswordShardTable(coins: IntRange): RSWeightedTable<Player, DropRollItem> =
    rsWeightedTable(total = 6) {
        name("Godsword shard table")
        1 weight DropRollItem("obj.godwars_godsword_blade1", 1)
        1 weight DropRollItem("obj.godwars_godsword_blade2", 1)
        1 weight DropRollItem("obj.godwars_godsword_blade3", 1)
        3 weight DropRollItem("obj.coins", coins)
    }
