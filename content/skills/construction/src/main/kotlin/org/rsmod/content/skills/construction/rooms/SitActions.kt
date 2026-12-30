package org.rsmod.content.skills.construction.rooms

import dev.openrune.types.BasType
import org.rsmod.api.enums.PohEnums
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onPlayerCoordsChanged
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SitActions : PluginScript() {

    private val seatedCoords = HashMap<PlayerUid, CoordGrid>()

    override fun ScriptContext.startup() {
        for ((seat, idle) in PohEnums.poh_seats.filterValuesNotNull()) {
            val id = PohLocResolver.requireLocId(seat, op = 1, action = "Sit")
            onProtectedEvent<LocEvents.Op1>(id) { sit(it.loc, idle.id) }
        }

        onPlayerCoordsChanged {
            val seat = seatedCoords[player.uid] ?: return@onPlayerCoordsChanged
            if (player.coords != seat) standUp(player)
        }
        onPlayerLogout { seatedCoords.remove(player.uid) }
    }

    private suspend fun ProtectedAccess.sit(loc: BoundLocInfo, idleSeq: Int) {
        val seat = loc.coords
        if (player.uid in seatedCoords) return
        if (seatedCoords.containsValue(seat)) {
            mes("Someone is already sitting there.")
            return
        }
        telejump(seat)
        val (dx, dz) = when (loc.angleId) {
            0 -> 0 to -1
            1 -> -1 to 0
            2 -> 0 to 1
            else -> 1 to 0
        }
        faceSquare(CoordGrid(seat.x + dx, seat.z + dz, seat.level))
        anim("seq.chair_sit_diagonal_right")
        player.bas = BasType(readyAnim = idleSeq)
        player.rebuildAppearance()
        seatedCoords[player.uid] = seat
    }

    private fun standUp(player: Player) {
        if (seatedCoords.remove(player.uid) == null) return
        player.bas = null
        player.rebuildAppearance()
    }
}
