package org.rsmod.api.player.scene

import org.rsmod.game.entity.Player
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid

/**
 * Shows a player one [SceneWindow] of [region] at a time. Coordinates looked up through a session
 * are map tiles, resolved against the window that is currently shown.
 */
public class SceneSession(private val player: Player, public val region: Region) {
    private var active: SceneWindow? = null

    public operator fun get(source: CoordGrid): CoordGrid {
        val window = checkNotNull(active) { "No scene window is shown: region=$region" }
        return window.toRegion(region, source)
    }

    /** The client only reloads its map on the first call; later ones move between loaded zones. */
    public fun show(window: SceneWindow, view: SceneView) {
        val area = window.buildArea(region, view, reload = active == null)
        player.sceneBuildArea = area
        player.buildArea = area.base
        player.regionRebuildPending = true
        active = window
    }

    public fun close() {
        player.sceneBuildArea = null
        active = null
    }
}
