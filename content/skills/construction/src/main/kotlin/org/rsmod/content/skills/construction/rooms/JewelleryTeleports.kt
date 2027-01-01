package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import org.rsmod.api.enums.PohJewelleryBoxEnums
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.TeleportJewelleryDestinationsRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.map.CoordGrid

internal fun ProtectedAccess.isUnlocked(destination: TeleportJewelleryDestinationsRow): Boolean {
    val quest = destination.quest
    if (quest != null && !QuestRequirements.hasCompleted(player, quest)) return false
    val varbit = destination.unlockVarbit?.let(ServerCacheManager::getVarbit) ?: return true
    return player.vars[varbit] != 0
}

internal fun ProtectedAccess.landing(destination: TeleportJewelleryDestinationsRow): CoordGrid {
    val stat = destination.boostStat ?: return destination.coords
    val level = destination.boostLevel ?: return destination.coords
    val boosted = destination.boostCoords ?: return destination.coords
    return if (statBase(stat.gameval) >= level) boosted else destination.coords
}

/** The destinations of a jewellery box by their place in its window. */
internal object JewelleryBox {
    private const val BASIC_SLOTS = 9
    private const val FANCY_SLOTS = 19

    private val destinations: List<TeleportJewelleryDestinationsRow> =
        PohJewelleryBoxEnums.poh_jewellery_box_teleports.backing.entries
            .sortedBy { it.key }
            .map { TeleportJewelleryDestinationsRow.getRow(checkNotNull(it.value).id) }

    private val locks = PohJewelleryBoxEnums.poh_jewellery_box_locks.filterValuesNotNull()

    fun destinationsOf(tier: Int): List<TeleportJewelleryDestinationsRow> =
        when (tier) {
            1 -> destinations.take(BASIC_SLOTS)
            2 -> destinations.take(FANCY_SLOTS)
            else -> destinations
        }

    /** The window strikes out every destination whose bit is missing here. */
    fun unlockedBits(isUnlocked: (TeleportJewelleryDestinationsRow) -> Boolean): Int =
        locks
            .groupBy({ it.value }, { destinations[it.key] })
            .filterValues { it.all(isUnlocked) }
            .keys
            .fold(0) { bits, bit -> bits or (1 shl bit) }

    fun lockOf(slot: Int): Int? = locks.firstOrNull { it.key == slot }?.value
}
