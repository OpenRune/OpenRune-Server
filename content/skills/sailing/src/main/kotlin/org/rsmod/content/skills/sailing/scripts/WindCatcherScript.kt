package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpLoc5
import org.rsmod.content.skills.sailing.BoatFacilities
import org.rsmod.content.skills.sailing.DeckTile
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.WindCatcher
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The wind and gale catchers' ops at sea (see [WindCatcher]): Activate and Deactivate take effect
 * a tick later, Release-mote at once.
 */
class WindCatcherScript @Inject constructor(private val boats: SailingBoats) : PluginScript() {
    override fun ScriptContext.startup() {
        for (kind in WindCatcher.KINDS) {
            onOp(kind.off, ACTIVATE) { switch(on = true) }
            onOp(kind.on, RELEASE) { release() }
            onOp(kind.on, DEACTIVATE) { switch(on = false) }
        }
    }

    private fun ScriptContext.onOp(loc: String, op: String, action: suspend ProtectedAccess.() -> Unit) {
        val type = checkNotNull(ServerCacheManager.getObject(loc.asRSCM(RSCMType.LOC)))
        val index = (0 until OP_COUNT).first { type.actions.getOpOrNull(it).equals(op, ignoreCase = true) } + 1
        when (index) {
            1 -> onOpLoc1(loc) { action() }
            2 -> onOpLoc2(loc) { action() }
            3 -> onOpLoc3(loc) { action() }
            4 -> onOpLoc4(loc) { action() }
            else -> onOpLoc5(loc) { action() }
        }
    }

    private suspend fun ProtectedAccess.switch(on: Boolean) {
        val boat = boats.boatAboard(player) ?: return
        delay(SWITCH_TICKS)
        if (boats.boatAboard(player) !== boat || !WindCatcher.setEnabled(player, boat, on)) {
            return
        }
        val (_, loc) = WindCatcher.catcherOf(boat) ?: return
        val hotspot = BoatFacilities.hotspotAt(boat.type, DeckTile(loc.x, loc.z)) ?: return
        val spec = BoatFacilities.hotspotLoc(boat.owner, boat.slot, boat.type, hotspot.id, shipyard = false)
        boats.setDeckLoc(boat, loc.x, loc.z, boat.type.deckLevel, spec)
    }

    private fun ProtectedAccess.release() {
        val boat = boats.boatAboard(player) ?: return
        WindCatcher.release(player, boat)
    }

    companion object {
        const val ACTIVATE = "Activate"
        const val RELEASE = "Release-mote"
        const val DEACTIVATE = "Deactivate"
        const val OP_COUNT = 5
        const val SWITCH_TICKS = 1
    }
}
