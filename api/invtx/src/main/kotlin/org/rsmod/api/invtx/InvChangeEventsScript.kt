package org.rsmod.api.invtx

import jakarta.inject.Inject
import org.rsmod.events.EventBus
import org.rsmod.game.inv.InventoryMutationObserver
import org.rsmod.game.inv.InventoryMutationObserverHolder
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class InvChangeEventsScript @Inject constructor(private val eventBus: EventBus) :
    PluginScript() {
    override fun ScriptContext.startup() {
        cachedEventBus = eventBus
        InventoryMutationObserverHolder.instance =
            InventoryMutationObserver { player, inventory, removed ->
                player.publishInventoryCleared(inventory, removed)
            }
    }
}
