package org.rsmod.content.raids.toa.raid.loot

import org.rsmod.api.droptable.ClueScrollDrops
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.enums.ToaEnums.toa_keris_jewels
import org.rsmod.content.drops.hasUnlockedEliteCombat
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.raids.toa.raid.ToaKillCount
import org.rsmod.game.entity.Player

internal class ToaTertiaries(private val roller: ToaLootRoller<Player>) {
    fun roll(player: Player, points: Int): List<String> = buildList {
        val earlierRaids = (ToaKillCount.total(player) - 1).coerceAtLeast(0)
        if (roller.rollThread(player, earlierRaids, CollectionLog.hasObtained(player, THREAD))) {
            add(THREAD)
        }
        rollJewel(player, earlierRaids)?.let(::add)
        if (roller.rollEliteClue(player, points, player.hasUnlockedEliteCombat())) {
            ClueScrollDrops.resolve(player, ClueTier.Elite)?.let(::add)
        }
    }

    private fun rollJewel(player: Player, earlierRaids: Int): String? =
        roller.rollJewel(
            player,
            earlierRaids,
            JEWEL_PARTISANS.keys.toList(),
            owned = JEWEL_PARTISANS.filter { (jewel, partisan) -> player.owns(jewel, partisan) }.keys,
            allObtained = JEWEL_PARTISANS.keys.all { CollectionLog.hasObtained(player, it) },
        )

    private fun Player.owns(jewel: String, partisan: String): Boolean =
        listOf(inv, worn, invMap.getOrPut("inv.bank")).any { jewel in it || partisan in it }

    private companion object {
        private const val THREAD = "obj.thread_of_elidinis"

        private val JEWEL_PARTISANS: Map<String, String> =
            toa_keris_jewels.backing.entries
                .mapNotNull { (jewel, partisan) -> partisan?.let { jewel.gameval to it.gameval } }
                .toMap()
    }
}
