package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import dev.openrune.types.enums.enum
import dev.openrune.util.Wearpos
import org.rsmod.api.enums.CostumeEnums
import org.rsmod.api.table.construction.ConstructionCostumeUnitRow
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

/** A line of the costume window, with every obj that can be stored as a piece of it. */
internal class CostumeSet(val pieces: List<ItemServerType>) {
    /** Capes of accomplishment are the only capes that come with a hood. */
    val isHooded: Boolean = pieces.any { it.wearpos1 == Wearpos.Hat.slot }

    fun storedIn(storage: Inventory): List<ItemServerType> =
        pieces.filter { it.internalName in storage }
}

internal object CostumeSets {
    /** The costumes of a list in the cache, in the order of the lines in the window. */
    fun of(costumes: Int): List<CostumeSet> =
        enum<Int, ItemServerType>(costumes).values.filterNotNull().map { CostumeSet(piecesOf(it)) }

    private fun piecesOf(shown: ItemServerType): List<ItemServerType> =
        (CostumeEnums.costume_sets[shown]?.values ?: listOf(shown))
            .filterNotNull()
            .flatMap { piece ->
                val variants = CostumeEnums.costume_variants[piece]?.values.orEmpty()
                listOf(piece) + variants + CostumeEnums.costume_skirts[piece]
            }
            .filterNotNull()
            .distinctBy { it.id }
}

/** Why the costume furniture [closed] can't be taken down, or null when nothing is in it. */
internal fun Player.storedCostumesRefusal(closed: String): String? {
    val row = ConstructionCostumeUnitRow.all().firstOrNull { closed in it.unitsGamevals }
    if (row == null || !hasStored(row)) return null
    return "You must remove all the ${row.contents} from the ${row.container} before removing it."
}

internal fun Player.hasStoredCostumes(): Boolean = ConstructionCostumeUnitRow.all().any(::hasStored)

private fun Player.hasStored(row: ConstructionCostumeUnitRow): Boolean =
    costumeStorage(row).any { it != null }

internal fun Player.costumeStorage(row: ConstructionCostumeUnitRow): Inventory =
    invMap.getOrPut(checkNotNull(ServerCacheManager.getInventory(row.storage)).gameval)
