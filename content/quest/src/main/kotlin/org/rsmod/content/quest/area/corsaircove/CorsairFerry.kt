package org.rsmod.content.quest.area.corsaircove

import jakarta.inject.Inject
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The Corsairs' ship between Rimmington and Corsair Cove, and the gangplanks at the cove. */
class CorsairFerry @Inject constructor(private val music: MusicPlayer) {
    suspend fun ProtectedAccess.sail() {
        val leavingPort = isInPort(player)
        fadeOut()
        mesboxNp("The ship sails to ${if (leavingPort) "Corsair Cove" else "Rimmington"}...")
        jingle("jingle.sailing_journey_short")
        delay(3)
        telejump(if (leavingPort) COVE_DECK else RIMMINGTON_DECK)
        delay(1)
        fadeIn()
        delay(2)
        ifCloseSub("interface.messagebox")
        closeFadeOverlayNow()
        music.resume(player)
    }

    companion object {
        private const val COVE_EAST_EDGE = 2700
        private val COVE_DECK = CoordGrid(2578, 2837, 1)
        private val RIMMINGTON_DECK = CoordGrid(2909, 3230, 1)

        fun isInPort(player: Player): Boolean = player.coords.x > COVE_EAST_EDGE
    }
}

/**
 * Both planks at the cove are one loc type, so handling the Corsairs' plank here means handling
 * the charter ship's as well.
 */
class CoveGangplanks : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.ds2_corsair_cove_shipplank") { cross(it.loc.coords) }
    }

    private suspend fun ProtectedAccess.cross(plank: CoordGrid) {
        val gangplank = PLANKS.minBy { it.shore.chebyshevDistance(plank) }
        val (from, to) =
            if (player.coords.level == gangplank.shore.level) {
                gangplank.shore to gangplank.deck
            } else {
                gangplank.deck to gangplank.shore
            }
        arriveDelay()
        telejump(to)
        val onward =
            to.translate(
                (to.x - from.x).coerceIn(-1, 1),
                (to.z - from.z).coerceIn(-1, 1),
            )
        forcedWalk(onward, crossTiles = 1)
    }

    private class Gangplank(val shore: CoordGrid, val deck: CoordGrid)

    private companion object {
        val PLANKS =
            listOf(
                Gangplank(shore = CoordGrid(2578, 2839), deck = CoordGrid(2578, 2838, 1)),
                Gangplank(shore = CoordGrid(2589, 2851), deck = CoordGrid(2591, 2851, 1)),
            )
    }
}
