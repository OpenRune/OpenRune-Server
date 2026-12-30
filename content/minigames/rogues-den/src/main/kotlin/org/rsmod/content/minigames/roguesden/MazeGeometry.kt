package org.rsmod.content.minigames.roguesden

import org.rsmod.api.config.constants
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.map.CoordGrid

/** The tile that lies [distance] tiles away on the side that locs with this [angle] face. */
internal fun CoordGrid.step(angle: LocAngle, distance: Int = 1): CoordGrid =
    when (angle) {
        LocAngle.West -> translateX(-distance)
        LocAngle.North -> translateZ(distance)
        LocAngle.East -> translateX(distance)
        LocAngle.South -> translateZ(-distance)
    }

internal fun CoordGrid.directionTo(neighbour: CoordGrid): LocAngle? =
    LocAngle.entries.firstOrNull { step(it) == neighbour }

internal val LocAngle.opposite: LocAngle
    get() = turn(rotations = 2)

/** The direction that `exactMove` has a player face. */
internal val LocAngle.heading: Int
    get() =
        when (this) {
            LocAngle.West -> constants.em_face_west
            LocAngle.North -> constants.em_face_north
            LocAngle.East -> constants.em_face_east
            LocAngle.South -> constants.em_face_south
        }

internal operator fun BoundLocInfo.contains(tile: CoordGrid): Boolean =
    tile.level == level &&
        tile.x - x in 0 until adjustedWidth &&
        tile.z - z in 0 until adjustedLength

/** Whether [tile] is on the far side of the wall that this door is in. */
internal fun BoundLocInfo.isBefore(tile: CoordGrid): Boolean =
    when (angle) {
        LocAngle.West -> tile.x < x
        LocAngle.North -> tile.z > z
        LocAngle.East -> tile.x > x
        LocAngle.South -> tile.z < z
    }
