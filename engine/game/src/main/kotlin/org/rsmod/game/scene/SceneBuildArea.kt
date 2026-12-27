package org.rsmod.game.scene

import org.rsmod.game.region.zone.RegionZoneCopy
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

/**
 * A build area fixed by a cutscene instead of following the player. The client is sent only
 * [zones], so other parts of the same region never show up at the edge of the view.
 */
public data class SceneBuildArea(
    public val base: CoordGrid,
    public val center: ZoneKey,
    public val reload: Boolean,
    public val zones: Map<ZoneKey, RegionZoneCopy>,
)
