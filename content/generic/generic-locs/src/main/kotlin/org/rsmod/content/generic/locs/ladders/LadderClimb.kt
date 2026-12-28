package org.rsmod.content.generic.locs.ladders

import dev.openrune.types.ObjectServerType
import org.rsmod.api.config.refs.params
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.rotatePoint
import org.rsmod.map.CoordGrid

/**
 * The tile a climb lands on, before the level change. An upright ladder stores nothing and leaves
 * the player where they already stood, which is all a tile-for-tile climb needs.
 *
 * A ladder that leans comes out past its own tile instead, so it stores how many tiles in
 * `climb_step_off`, counted along the direction the ladder faces - north on an unrotated model,
 * turned to the placement's [BoundLocInfo.angle] so one measurement serves all four facings.
 * Only the far end moves, so a [descending] climb steps the other way by the same amount.
 */
internal fun ObjectServerType.climbDest(
    loc: BoundLocInfo,
    from: CoordGrid,
    descending: Boolean,
): CoordGrid {
    val step = paramOrNull(params.climb_step_off) ?: 0
    if (step == 0) {
        return from
    }
    return loc.rotatePoint(0, if (descending) -step else step)
}
