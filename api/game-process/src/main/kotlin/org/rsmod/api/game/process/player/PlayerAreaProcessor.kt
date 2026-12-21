package org.rsmod.api.game.process.player

import dev.openrune.map.MapSingletons
import jakarta.inject.Inject
import kotlin.collections.iterator
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.map.square.MapSquareKey

public class PlayerAreaProcessor
@Inject
constructor(
    private val regions: RegionRegistry,
    private val musicPlayer: MusicPlayer,
) {
    public fun process(player: Player) {
        player.processAreaChange()
    }

    private fun Player.processAreaChange() {
        // Area exit queues must be sent on the same cycle the player is queued to log out -
        // either via manual logout or forced disconnect.
        val forceExitAreas = pendingLogout || forceDisconnect

        val processAreas = forceExitAreas || coords != lastProcessedAreaCoord
        if (!processAreas) {
            return
        }
        val previousCoords = lastProcessedAreaCoord
        lastProcessedAreaCoord = coords

        val normalizedCoords = normalizedCoords()
        pendingAreas.clear()
        if (!forceExitAreas) {
            MapSingletons.areaIndex.putAreasIncludingParents(normalizedCoords, pendingAreas)
        }

        var areasChanged = false
        for (area in activeAreas.iterator()) {
            if (area in pendingAreas) {
                continue
            }
            engineQueueAreaExit(area)
            areasChanged = true
        }

        for (area in pendingAreas.iterator()) {
            if (area in activeAreas) {
                continue
            }
            engineQueueArea(area)
            areasChanged = true
        }

        activeAreas.clear()
        activeAreas.addAll(pendingAreas)

        if (
            !forceExitAreas &&
                !areasChanged &&
                previousCoords != CoordGrid.NULL &&
                MapSquareKey.from(previousCoords) != MapSquareKey.from(coords)
        ) {
            musicPlayer.onMapSquareChange(this)
        }
    }

    private fun Player.normalizedCoords(): CoordGrid =
        if (RegionRegistry.inWorkingArea(coords)) {
            regions.normalizeCoords(coords)
        } else {
            coords
        }
}
