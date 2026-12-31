package org.rsmod.content.raids.toa.raid.loot

import org.rsmod.api.droptable.ClueScrollDrops
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.enums.ToaEnums.toa_keris_jewels
import org.rsmod.content.drops.hasUnlockedEliteCombat
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.raids.toa.raid.ToaKillCount
import org.rsmod.game.entity.Player

internal class ToaTertiaries(private val roller: ToaLootRoller<Player>) {
    /** [replacesUnique] guarantees the thread or a jewel, in place of a unique out of level. */
    fun roll(player: Player, points: Int, replacesUnique: Boolean): List<String> = buildList {
        val earlierRaids = (ToaKillCount.total(player) - 1).coerceAtLeast(0)
        val allObtained = JEWEL_PARTISANS.keys.all { CollectionLog.hasObtained(player, it) }
        val jewels = jewelPool(player, allObtained)
        // UNVERIFIED: which of the untradeables it is.
        val replacement = if (replacesUnique) roller.pickUntradeable(jewels + THREAD) else null

        val threadObtained = CollectionLog.hasObtained(player, THREAD)
        if (replacement == THREAD || roller.rollThread(player, earlierRaids, threadObtained)) {
            add(THREAD)
        }
        val jewel =
            replacement?.takeIf { it != THREAD }
                ?: roller.rollJewel(player, earlierRaids, jewels, allObtained)
        jewel?.let(::add)
        if (roller.rollEliteClue(player, points, player.hasUnlockedEliteCombat())) {
            ClueScrollDrops.resolve(player, ClueTier.Elite)?.let(::add)
        }
    }

    private fun jewelPool(player: Player, allObtained: Boolean): List<String> {
        val jewels = JEWEL_PARTISANS.keys.toList()
        if (allObtained) return jewels
        val missing = jewels.filterNot { player.owns(it, JEWEL_PARTISANS.getValue(it)) }
        return missing.ifEmpty { jewels }
    }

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
