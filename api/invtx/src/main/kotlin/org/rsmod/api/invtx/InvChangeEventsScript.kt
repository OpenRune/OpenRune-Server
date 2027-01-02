package org.rsmod.api.invtx

import jakarta.inject.Inject
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.InventoryMutationObserver
import org.rsmod.game.inv.InventoryMutationObserverHolder
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class InvChangeEventsScript @Inject constructor(private val eventBus: EventBus) :
    PluginScript() {
    override fun ScriptContext.startup() {
        cachedEventBus = eventBus
        InventoryMutationObserverHolder.instance =
            object : InventoryMutationObserver {
                override fun onCleared(player: Player, inventory: Inventory, removed: List<InvObj>) {
                    player.publishInventoryCleared(inventory, removed)
                }

                override fun onVarsChanged(
                    player: Player,
                    inventory: Inventory,
                    obj: InvObj,
                    previousVars: Int,
                ) {
                    player.publishInventoryVarsChanged(inventory, obj, previousVars)
                }
            }
    }
}
