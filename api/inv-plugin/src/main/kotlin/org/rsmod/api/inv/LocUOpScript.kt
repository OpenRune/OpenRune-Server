package org.rsmod.api.inv

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocTDefaultEvents
import org.rsmod.api.player.interact.LocUInteractions
import org.rsmod.api.player.output.UpdateInventory.resendSlot
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onApLocT
import org.rsmod.api.script.onOpLocT
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class LocUOpScript @Inject private constructor(private val interactions: LocUInteractions) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpLocT("component.inventory:items") { opLocU(it) }
        onApLocT("component.inventory:items") { apLocU(it) }
    }

    private suspend fun ProtectedAccess.opLocU(op: LocTDefaultEvents.Op) {
        val objType =
            op.objType?.let { id ->
                ServerCacheManager.getItems().values.firstOrNull { it.id == id.id }
            } ?: return resendSlot(inv, 0)

        val baseType = checkNotNull(ServerCacheManager.getObject(op.loc.id))
        interactions.interactOp(this, op.loc, op.loc, baseType, objType, inv, op.comsub)
    }

    private suspend fun ProtectedAccess.apLocU(ap: LocTDefaultEvents.Ap) {
        val objType = ap.objType ?: return resendSlot(inv, 0)
        val baseType = checkNotNull(ServerCacheManager.getObject(ap.loc.id))
        interactions.interactAp(this, ap.loc, ap.loc, baseType, objType, inv, ap.comsub)
    }
}
