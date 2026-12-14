package org.rsmod.api.npc.aggression

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.hook.PlayerPostTickHook
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@Singleton
public class AggressionTolerance @Inject constructor(private val mapClock: MapClock) :
    PlayerPostTickHook {
    private val exemptTypes =
        checkNotNull(ServerCacheManager.getEnum("enum.aggression_tolerance_exempt".asRSCM())).values.keys

    public fun isTolerant(npc: Npc, player: Player): Boolean {
        if (npc.type.id in exemptTypes || npc.visType.id in exemptTypes) {
            return false
        }
        val now = mapClock.cycle
        val start = player.toleranceStart
        if (start == 0) {
            // UNVERIFIED: Initial default region centre (wiki describes no placement rule).
            player.newerCentre = player.coords.packed + 1
            player.toleranceStart = now + 1
            return false
        }
        return now - (start - 1) >= TOLERANCE_TICKS
    }

    override fun onPostTick(player: Player) {
        if (player.toleranceStart == 0) {
            return
        }
        val intermediate = player.lastProcessedCoord
        if (player.pendingStepCount > 1 && intermediate != CoordGrid.NULL) {
            updateCentre(player, intermediate)
        }
        updateCentre(player, player.coords)
    }

    private fun updateCentre(player: Player, coords: CoordGrid) {
        val newer = player.newerCentre
        if (coords.inSquare(newer) || coords.inSquare(player.olderCentre)) {
            return
        }
        player.olderCentre = newer
        player.newerCentre = coords.packed + 1
        player.toleranceStart = mapClock.cycle + 1
    }

    private fun CoordGrid.inSquare(centre: Int): Boolean =
        centre != 0 && chebyshevDistance(CoordGrid(centre - 1)) <= REGION_RADIUS

    public companion object {
        public const val TOLERANCE_TICKS: Int = 1000

        private const val REGION_RADIUS: Int = 10
    }
}

private var Player.toleranceStart: Int by intVarp("varp.aggression_tolerance_start")
private var Player.newerCentre: Int by intVarp("varp.aggression_tolerance_anchor")
private var Player.olderCentre: Int by intVarp("varp.aggression_tolerance_older_centre")
