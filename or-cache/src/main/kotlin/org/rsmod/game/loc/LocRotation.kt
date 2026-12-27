package org.rsmod.game.loc

import org.rsmod.map.CoordGrid
import org.rsmod.map.util.Translation

/**
 * Turns an offset measured on an unrotated model into the world offset it becomes once the loc is
 * placed facing [this]. [LocAngle.West] is the modelled facing and so is the identity; every step
 * past it turns the offset another quarter.
 */
public fun LocAngle.rotate(dx: Int, dz: Int, dLevel: Int = 0): Translation =
    when (this) {
        LocAngle.West -> Translation(dx, dz, dLevel)
        LocAngle.North -> Translation(dz, -dx, dLevel)
        LocAngle.East -> Translation(-dx, -dz, dLevel)
        LocAngle.South -> Translation(-dz, dx, dLevel)
    }

/** The inverse of [rotate]: takes a world offset back onto the unrotated model. */
public fun LocAngle.unrotate(dx: Int, dz: Int, dLevel: Int = 0): Translation =
    when (this) {
        LocAngle.West -> Translation(dx, dz, dLevel)
        LocAngle.North -> Translation(-dz, dx, dLevel)
        LocAngle.East -> Translation(-dx, -dz, dLevel)
        LocAngle.South -> Translation(dz, -dx, dLevel)
    }

/**
 * Turns a tile measured inside an unrotated instance of this loc's model into the world tile it
 * lands on at the loc's [BoundLocInfo.angle]. Locs anchor at their south-west corner, so the
 * [BoundLocInfo.width] and [BoundLocInfo.length] terms walk that anchor round to whichever corner
 * the rotation puts there; for a 1x1 loc they vanish and this is [rotate] applied to [coords].
 */
public fun BoundLocInfo.rotatePoint(dx: Int, dz: Int): CoordGrid =
    when (angle) {
        LocAngle.West -> coords.translate(dx, dz)
        LocAngle.North -> coords.translate(dz, width - 1 - dx)
        LocAngle.East -> coords.translate(width - 1 - dx, length - 1 - dz)
        LocAngle.South -> coords.translate(length - 1 - dz, dx)
    }
