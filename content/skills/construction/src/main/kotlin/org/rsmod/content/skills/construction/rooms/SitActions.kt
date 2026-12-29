package org.rsmod.content.skills.construction.rooms

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.BasType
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
        for ((name, idleSeq) in SEATS) {
            PohLocResolver.requireLocId(name, op = 1, action = "Sit").let { id ->
                onProtectedEvent<LocEvents.Op1>(id) { sit(it.loc, idleSeq.asRSCM(RSCMType.SEQ)) }
            }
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

    private companion object {
        val SEATS =
            listOf(
                "loc.poh_throne_1" to "seq.chair_sit_ready_throne_1",
                "loc.poh_throne_2" to "seq.chair_sit_ready_throne_2",
                "loc.poh_throne_3" to "seq.chair_sit_ready_throne_3",
                "loc.poh_throne_4" to "seq.chair_sit_ready_throne_4",
                "loc.poh_throne_5" to "seq.chair_sit_ready_throne_5",
                "loc.poh_throne_6" to "seq.chair_sit_ready_throne_6",
                "loc.poh_throne_7" to "seq.chair_sit_ready_throne_7",
                "loc.poh_chair1" to "seq.chair_sit_ready_chair1",
                "loc.poh_chair2" to "seq.chair_sit_ready_chair2",
                "loc.poh_chair3" to "seq.chair_sit_ready_chair3",
                "loc.poh_chair4" to "seq.chair_sit_ready_chair4",
                "loc.poh_chair5" to "seq.chair_sit_ready_chair5",
                "loc.poh_chair6" to "seq.chair_sit_ready_chair6",
                "loc.poh_chair7" to "seq.chair_sit_ready_chair7",
                "loc.poh_diningchairs_1" to "seq.chair_sit_ready_diningchairs_1",
                "loc.poh_diningchairs_2" to "seq.chair_sit_ready_diningchairs_2",
                "loc.poh_diningchairs_3" to "seq.chair_sit_ready_diningchairs_3",
                "loc.poh_diningchairs_4" to "seq.chair_sit_ready_diningchairs_4",
                "loc.poh_diningchairs_5" to "seq.chair_sit_ready_diningchairs_5",
                "loc.poh_diningchairs_6" to "seq.chair_sit_ready_diningchairs_6",
                "loc.poh_diningchairs_7" to "seq.chair_sit_ready_diningchairs_7",
                "loc.poh_throneroom_bench_1" to "seq.chair_sit_ready_diningchairs_4",
                "loc.poh_throneroom_bench_2" to "seq.chair_sit_ready_diningchairs_6",
                "loc.poh_throneroom_bench_3" to "seq.chair_sit_ready_diningchairs_7",
                "loc.poh_garden_bench_teak_left" to "seq.chair_sit_ready_garden_bench_teak_left",
                "loc.poh_garden_bench_teak_right" to "seq.chair_sit_ready_garden_bench_teak_right",
                "loc.poh_garden_bench_gnome_left" to "seq.chair_sit_ready_garden_bench_gnome_left",
                "loc.poh_garden_bench_gnome_right" to
                    "seq.chair_sit_ready_garden_bench_gnome_right",
                "loc.poh_garden_bench_marble_left" to
                    "seq.chair_sit_ready_garden_bench_marble_left",
                "loc.poh_garden_bench_marble_right" to
                    "seq.chair_sit_ready_garden_bench_marble_right",
                "loc.poh_garden_bench_obsidian_left" to
                    "seq.chair_sit_ready_garden_bench_obsidian_left",
                "loc.poh_garden_bench_obsidian_right" to
                    "seq.chair_sit_ready_garden_bench_obsidian_right",
            )
    }
}
