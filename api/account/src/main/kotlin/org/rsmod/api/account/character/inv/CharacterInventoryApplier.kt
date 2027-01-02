package org.rsmod.api.account.character.inv

import dev.openrune.types.util.UncheckedType
import kotlin.collections.iterator
import org.rsmod.api.account.character.CharacterDataStage
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InventoryBackingAccess
import org.rsmod.game.inv.InventoryMutationObserverHolder

@OptIn(UncheckedType::class, InventoryBackingAccess::class)
public class CharacterInventoryApplier : CharacterDataStage.Applier<CharacterInventoryData> {
    override fun apply(player: Player, data: CharacterInventoryData) {
        InventoryMutationObserverHolder.withoutObservation {
            for (loaded in data.inventories) {
                val inventory = player.invMap.getOrPut(loaded.invKey)

                for ((slot, obj) in loaded.objs) {
                    inventory.restoreSlot(slot, InvObj(obj.objKey, count = obj.count, vars = obj.vars))
                }
            }
        }
    }
}
