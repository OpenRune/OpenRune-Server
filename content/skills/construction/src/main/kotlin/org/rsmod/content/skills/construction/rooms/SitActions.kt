package org.rsmod.content.skills.construction.rooms

import dev.openrune.types.BasType
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onPlayerCoordsChanged
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SitActions : PluginScript() {

    private val seatedCoords = HashMap<Int, CoordGrid>()
    private val occupied = HashSet<CoordGrid>()

    override fun ScriptContext.startup() {
        for ((name, idleSeq) in SEATS) {
            PohLocResolver.requireLocId(name, op = 1, action = "Sit").let { id ->
                onProtectedEvent<LocEvents.Op1>(id) { sit(it.loc, idleSeq) }
            }
        }

        onPlayerCoordsChanged {
            val seat = seatedCoords[player.slotId] ?: return@onPlayerCoordsChanged
            if (player.coords != seat) standUp(player)
        }
    }

    private suspend fun ProtectedAccess.sit(loc: BoundLocInfo, idleSeq: Int) {
        val seat = loc.coords
        if (player.slotId in seatedCoords) return
        if (seat in occupied) {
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
        seatedCoords[player.slotId] = seat
        occupied += seat
    }

    private fun standUp(player: Player) {
        val seat = seatedCoords.remove(player.slotId) ?: return
        occupied -= seat
        player.bas = null
        player.rebuildAppearance()
    }

    private companion object {
        private val THRONES = (1..7).map { "loc.poh_throne_$it" to (4110 + it) }

        private val CHAIRS = listOf(
            "loc.poh_chair1" to 4073, "loc.poh_chair2" to 4075, "loc.poh_chair3" to 4077,
            "loc.poh_chair4" to 4081, "loc.poh_chair5" to 4083, "loc.poh_chair6" to 4085, "loc.poh_chair7" to 4087,
        )

        private val DINING = (1..7).map { "loc.poh_diningchairs_$it" to (4087 + it * 2) }

        private val THRONEROOM_BENCHES = listOf(
            "loc.poh_throneroom_bench_1" to 4095,
            "loc.poh_throneroom_bench_2" to 4099,
            "loc.poh_throneroom_bench_3" to 4101,
        )

        private val GARDEN_BENCHES = listOf(
            "loc.poh_garden_bench_teak_left" to 7285,
            "loc.poh_garden_bench_teak_right" to 7287,
            "loc.poh_garden_bench_gnome_left" to 7289,
            "loc.poh_garden_bench_gnome_right" to 7291,
            "loc.poh_garden_bench_marble_left" to 7293,
            "loc.poh_garden_bench_marble_right" to 7295,
            "loc.poh_garden_bench_obsidian_left" to 7297,
            "loc.poh_garden_bench_obsidian_right" to 7299,
        )

        val SEATS = THRONES + CHAIRS + DINING + THRONEROOM_BENCHES + GARDEN_BENCHES
    }
}
