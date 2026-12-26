package org.rsmod.content.skills.sailing

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/**
 * Angle helpers for boat headings, in 2048 units a full turn. Angle 0 faces south and angles grow
 * clockwise seen from above: 512 is west, 1024 north and 1536 east.
 */
public object BoatHeading {
    public const val ANGLE_UNITS: Int = 2048
    public const val HALF_TURN: Int = 1024

    /** The helm sends 16 headings; each step is 128 angle units. */
    public const val PACKED_HEADING_SCALE: Int = 128

    public const val SOUTH: Int = 0
    public const val WEST: Int = 512
    public const val NORTH: Int = 1024
    public const val EAST: Int = 1536

    private const val QUARTER_TILE: Int = 32

    private const val UNITS_PER_RADIAN: Double = ANGLE_UNITS / (2 * PI)

    public fun normalize(angle: Int): Int = Math.floorMod(angle, ANGLE_UNITS)

    public fun reverse(angle: Int): Int = normalize(angle + HALF_TURN)

    public fun packedToAngle(heading: Int): Int = normalize(heading * PACKED_HEADING_SCALE)

    /** The angle of a tile delta, keeping all 16 helm headings distinct. */
    public fun fromDelta(dx: Int, dz: Int): Int {
        if (dx == 0 && dz == 0) {
            return 0
        }
        val radians = atan2(-dx.toDouble(), -dz.toDouble())
        return (radians * UNITS_PER_RADIAN).roundToInt() and (ANGLE_UNITS - 1)
    }

    /**
     * The signed turn from [from] to [to]. The clockwise arc wins when it is at most half a
     * circle, so reversing course swings a clockwise half turn rather than the long way round.
     */
    public fun turnDelta(from: Int, to: Int): Int {
        val clockwise = normalize(normalize(to) - normalize(from))
        if (clockwise == 0) {
            return 0
        }
        return if (clockwise <= HALF_TURN) clockwise else clockwise - ANGLE_UNITS
    }

    /**
     * The fine-unit (1/128 tile) move for travelling [speed] units along [angle]. Each axis is
     * rounded to a quarter tile, as live boats move: a 1.5 tile step a heading west of north is
     * (-0.5, 1.5), not (-0.57, 1.39).
     */
    public fun toFineDelta(angle: Int, speed: Int): FineDelta {
        if (speed == 0) {
            return FineDelta.ZERO
        }
        val radians = normalize(angle) * PI / HALF_TURN
        val dx = quarterTiles(-sin(radians) * speed)
        val dz = quarterTiles(-cos(radians) * speed)
        return FineDelta(dx, dz)
    }

    private fun quarterTiles(fine: Double): Int =
        (abs(fine) / QUARTER_TILE).roundToInt() * QUARTER_TILE * sign(fine).toInt()

    /** The nearest helm heading (a multiple of 128) to [angle]. */
    public fun snapToHelm(angle: Int): Int {
        val steps = (angle.toDouble() / PACKED_HEADING_SCALE).roundToInt()
        return normalize(steps * PACKED_HEADING_SCALE)
    }
}

public data class FineDelta(val dx: Int, val dz: Int) {
    public companion object {
        public val ZERO: FineDelta = FineDelta(0, 0)
    }
}
