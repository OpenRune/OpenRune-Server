package org.rsmod.content.bosses.cerberus

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid

internal enum class CerberusHead {
    Left,
    Front,
    Right,
}

private const val CENTRE = 2

/** Clockwise from north. */
private val COMPASS =
    listOf(0 to 1, 1 to 1, 1 to 0, 1 to -1, 0 to -1, -1 to -1, -1 to 0, -1 to 1)

internal val Npc.cerberusCentre: CoordGrid
    get() = coords.translate(CENTRE, CENTRE)

/**
 * The tile a head breathes from while she faces [target]. Her facing snaps to one of eight
 * directions; the side heads sit on her edge an eighth of a turn to either side of it, and the front
 * head only reaches her edge when she faces a cardinal direction.
 */
internal fun CerberusHead.tile(centre: CoordGrid, target: CoordGrid): CoordGrid {
    val bearing = atan2((target.x - centre.x).toDouble(), (target.z - centre.z).toDouble())
    val facing = (bearing / (PI / 4)).roundToInt()
    val (dx, dz) =
        when (this) {
            CerberusHead.Left -> COMPASS[(facing - 1).mod(COMPASS.size)]
            CerberusHead.Front -> COMPASS[facing.mod(COMPASS.size)]
            CerberusHead.Right -> COMPASS[(facing + 1).mod(COMPASS.size)]
        }
    val reach = if (this == CerberusHead.Front && dx != 0 && dz != 0) 1 else CENTRE
    return centre.translate(dx * reach, dz * reach)
}
