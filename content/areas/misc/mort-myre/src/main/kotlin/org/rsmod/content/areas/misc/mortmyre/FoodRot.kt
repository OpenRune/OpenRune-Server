package org.rsmod.content.areas.misc.mortmyre

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.table.FoodRow

class FoodRot
@Inject
constructor(private val random: GameRandom, private val objRepo: ObjRepository) {
    private val rotten by lazy { checkNotNull(ServerCacheManager.getItem(ROTTEN_FOOD)) }

    /** Everything that can be eaten, with the dish or bowl it leaves behind. */
    private val food: Map<Int, ItemServerType?> by lazy {
        buildMap {
            for (row in FoodRow.all()) {
                val container = row.items.last().takeUnless { it.isEaten() }
                for (item in row.items) {
                    if (item.isEaten() && !item.stackable) {
                        put(item.id, container)
                    }
                }
            }
        }
    }

    /** The dish keeps its slot; the rotten food then goes wherever there is room. */
    fun ProtectedAccess.rotFood(): Boolean {
        val slot = random.pickOrNull(inv.indices.filter { inv[it]?.id in food }) ?: return false
        val container = food[inv[slot]?.id]
        if (!invReplaceSlot(inv, slot, 1, container ?: rotten).success) {
            return false
        }
        if (container != null) {
            // UNVERIFIED: no recording has a dish rot in a full inventory.
            invAddOrDrop(objRepo, ROTTEN_FOOD)
        }
        return true
    }

    private fun ItemServerType.isEaten(): Boolean =
        interfaceOptions.any { it.equals("eat", ignoreCase = true) }

    private companion object {
        const val ROTTEN_FOOD = "obj.rotten_food"
    }
}
