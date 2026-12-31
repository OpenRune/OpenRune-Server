package org.rsmod.content.skills.sailing

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Answers whether a boat's hull may cover a root world tile. */
public fun interface SailableCheck {
    public fun isSailable(x: Int, z: Int, level: Int): Boolean
}

public enum class BoatMoveMode(public val varValue: Int) {
    Stopped(0),
    Half(1),
    Full(2),
    Reverse(3),
}

/** Where a boat is and how it's moving, as one tick of [BoatMovement] sees it. */
public class BoatMotion(
    public val hull: BoatHull,
    public var fineX: Int,
    public var fineZ: Int,
    public var level: Int,
    public var angle: Int,
    public val baseSpeed: Int = BoatType.WOODEN_HULL_SPEED,
    public val acceleration: Int = BoatType.BASE_ACCELERATION,
    /** The hull's speed cap: the most the sails and the waters' bonuses together give. */
    public val speedCap: Int = NO_CAP,
) {
    /** Heading the helm steers toward. */
    public var heading: Int = angle

    public var moveMode: BoatMoveMode = BoatMoveMode.Stopped

    /** Speed along the bow in fine units a tick, negative when backing up. */
    public var velocity: Int = 0

    /** Extra speed with the sails set, in fine units a tick: a trimmed gust's burst. */
    public var boost: Int = 0

    /**
     * Bursts the waters give past the sails, by source, in fine units a tick (a Gwenith Glide
     * portal's, a crystal mote's): the strongest counts, like a trimmed gust's [boost].
     */
    public val bursts: MutableMap<String, Int> = HashMap()

    /**
     * Speed the waters add to (or take from) the sails, by source, up to [speedCap]: a Barracuda
     * course's rapids, a lightning strike.
     */
    public val speedBonuses: MutableMap<String, Int> = HashMap()

    /** The most the boat may go, by source, whatever else gives it speed. */
    public val speedLimits: MutableMap<String, Int> = HashMap()

    /** Held still by its anchor: it doesn't move, whatever the sails, though it still turns. */
    public var anchored: Boolean = false

    public val tileX: Int
        get() = Math.floorDiv(fineX, FINE_PER_TILE)

    public val tileZ: Int
        get() = Math.floorDiv(fineZ, FINE_PER_TILE)

    public companion object {
        public const val FINE_PER_TILE: Int = 128

        /** No cap: a hull whose cache stats give none. */
        public const val NO_CAP: Int = Int.MAX_VALUE / 4
    }
}

public data class BoatStep(
    val moved: Boolean,
    val turned: Boolean,
    /** No part of the move fitted, and the boat lost all way. */
    val blocked: Boolean,
    /** The full move was blocked, so the boat slid along one axis and kept its speed. */
    val slid: Boolean,
)

/**
 * How a boat moves each tick, matched to live recordings. The turn rate and hull sampling come
 * from rsmod's `BoatMovement.kt` and `BoatCollision.kt` (ISC):
 * - speed eases toward the sails' target by the acceleration each tick, up and down, so a boat
 *   coasts to a stop when its sails come down;
 * - the boat turns 128 angle units a tick toward its heading, at no cost to speed;
 * - each tick's step is rounded to quarter tiles on each axis (see [BoatHeading.toFineDelta]);
 * - a move that would put the hull on unsailable tiles is replaced by its north-south part, else
 *   its east-west part, so the boat slides along a coast; when neither fits it creeps up to the
 *   obstacle in half-tile steps and runs aground.
 */
public object BoatMovement {
    public const val TURN_RATE: Int = 128

    /** Reverse is half a tile a tick, whatever the hull. */
    public const val REVERSE_SPEED: Int = 64

    /** Moves are checked in half-tile steps, so a fast boat can't hop over land. */
    private const val MOVE_STEP: Int = 64

    /** A trim's burst: half a tile a tick more. */
    public const val BURST_STEP: Int = 64

    /** Hull sample spacing: half a tile, so thin hulls still cover every tile. */
    private const val SAMPLE_STEP: Int = 64

    /** What the sails give: the hull's speed under full sail, half under half sail. */
    public fun sailSpeed(boat: BoatMotion): Int =
        when (boat.moveMode) {
            BoatMoveMode.Full -> boat.baseSpeed
            BoatMoveMode.Half -> boat.baseSpeed / 2
            BoatMoveMode.Reverse -> REVERSE_SPEED
            BoatMoveMode.Stopped -> 0
        }

    /**
     * The speed the boat eases toward: the sails and the waters' bonuses,
     * up to the hull's cap; a burst on top, up to half a tile past the cap; then any limits.
     * Backing up is only ever limited.
     */
    public fun targetSpeed(boat: BoatMotion): Int {
        val sails = sailSpeed(boat)
        if (sails <= 0) {
            return 0
        }
        val limit = boat.speedLimits.values.minOrNull() ?: Int.MAX_VALUE
        if (boat.moveMode == BoatMoveMode.Reverse) {
            return minOf(sails, limit).coerceAtLeast(0)
        }
        var target = (sails + boat.speedBonuses.values.sum()).coerceIn(0, boat.speedCap)
        val burst = maxOf(boat.boost, boat.bursts.values.maxOrNull() ?: 0)
        if (burst > 0) {
            target = minOf(target + burst, boat.speedCap + BURST_STEP)
        }
        return minOf(target, limit).coerceAtLeast(0)
    }

    public fun sailVelocity(boat: BoatMotion): Int {
        val target = targetSpeed(boat)
        return if (boat.moveMode == BoatMoveMode.Reverse) -target else target
    }

    public fun tick(boat: BoatMotion, check: SailableCheck): BoatStep {
        var moved = false
        var turned = false
        var blocked = false
        var slid = false

        if (boat.anchored) {
            boat.velocity = 0
        }
        val target = if (boat.anchored) 0 else sailVelocity(boat)
        val change = (target - boat.velocity).coerceIn(-boat.acceleration, boat.acceleration)
        boat.velocity += change

        // A stopped boat turns on the spot at the same rate.
        val delta = BoatHeading.turnDelta(boat.angle, boat.heading)
        if (delta != 0) {
            val turn = delta.coerceIn(-TURN_RATE, TURN_RATE)
            val angle = BoatHeading.normalize(boat.angle + turn)
            if (canOccupy(boat, boat.fineX, boat.fineZ, angle, check)) {
                boat.angle = angle
                turned = true
            }
        }
        if (boat.velocity == 0) {
            return BoatStep(moved = false, turned = turned, blocked = false, slid = false)
        }

        val distance = abs(boat.velocity)
        val travel = if (boat.velocity < 0) BoatHeading.reverse(boat.angle) else boat.angle
        val move = BoatHeading.toFineDelta(travel, distance)
        if (pathClear(boat, move.dx, move.dz, check)) {
            moved = apply(boat, boat.fineX + move.dx, boat.fineZ + move.dz)
            return BoatStep(moved, turned, blocked = false, slid = false)
        }
        // Slide: the north-south part first, then the east-west part.
        for ((dx, dz) in listOf(0 to move.dz, move.dx to 0)) {
            if ((dx != 0 || dz != 0) && pathClear(boat, dx, dz, check)) {
                moved = apply(boat, boat.fineX + dx, boat.fineZ + dz)
                slid = true
                return BoatStep(moved, turned, blocked = false, slid = slid)
            }
        }
        val startX = boat.fineX
        val startZ = boat.fineZ
        var travelled = 0
        while (travelled < distance) {
            travelled = minOf(distance, travelled + MOVE_STEP)
            val partial = BoatHeading.toFineDelta(travel, travelled)
            val x = startX + partial.dx
            val z = startZ + partial.dz
            if (!canOccupy(boat, x, z, boat.angle, check)) {
                blocked = true
                boat.velocity = 0
                break
            }
            moved = apply(boat, x, z) || moved
        }
        return BoatStep(moved, turned, blocked, slid)
    }

    private fun pathClear(boat: BoatMotion, dx: Int, dz: Int, check: SailableCheck): Boolean {
        val steps = maxOf(1, ceil(hypot(dx.toDouble(), dz.toDouble()) / MOVE_STEP).toInt())
        var fromX = boat.fineX
        var fromZ = boat.fineZ
        for (i in 1..steps) {
            val x = boat.fineX + (dx.toDouble() * i / steps).roundToInt()
            val z = boat.fineZ + (dz.toDouble() * i / steps).roundToInt()
            if (!canOccupy(boat, x, z, boat.angle, check, fromX, fromZ)) {
                return false
            }
            fromX = x
            fromZ = z
        }
        return true
    }

    private fun apply(boat: BoatMotion, x: Int, z: Int): Boolean {
        if (x == boat.fineX && z == boat.fineZ) {
            return false
        }
        boat.fineX = x
        boat.fineZ = z
        return true
    }

    /**
     * Root tiles covered by the hull at a position and facing: the hull rectangle sampled every
     * half tile and rotated about the boat's centre. Tiles are packed as `x shl 16 or z`.
     */
    public fun hullTiles(hull: BoatHull, fineX: Int, fineZ: Int, angle: Int): Set<Int> {
        val radians = angle * PI / BoatHeading.HALF_TURN
        val cos = cos(radians)
        val sin = sin(radians)
        val tiles = HashSet<Int>()
        var lx = -hull.width / 2.0 + SAMPLE_STEP / 2
        while (lx < hull.width / 2.0) {
            var lz = -hull.length / 2.0 + SAMPLE_STEP / 2
            while (lz < hull.length / 2.0) {
                val x = lx + hull.offsetX
                val z = lz + hull.offsetZ
                // Local "forward" (0, -1) maps to the facing, as in BoatHeading.toFineDelta.
                val wx = fineX + x * cos + z * sin
                val wz = fineZ + z * cos - x * sin
                val tileX = floor(wx / BoatMotion.FINE_PER_TILE).toInt()
                val tileZ = floor(wz / BoatMotion.FINE_PER_TILE).toInt()
                tiles += pack(tileX, tileZ)
                lz += SAMPLE_STEP
            }
            lx += SAMPLE_STEP
        }
        return tiles
    }

    /**
     * Whether the boat may move to a position and facing. Only tiles the hull newly covers are
     * checked, so a boat that ends up overlapping land can still sail off it.
     */
    public fun canOccupy(
        boat: BoatMotion,
        fineX: Int,
        fineZ: Int,
        angle: Int,
        check: SailableCheck,
        fromX: Int = boat.fineX,
        fromZ: Int = boat.fineZ,
    ): Boolean {
        val before = hullTiles(boat.hull, fromX, fromZ, boat.angle)
        for (tile in hullTiles(boat.hull, fineX, fineZ, angle)) {
            if (tile in before) {
                continue
            }
            if (!check.isSailable(unpackX(tile), unpackZ(tile), boat.level)) {
                return false
            }
        }
        return true
    }

    public fun pack(x: Int, z: Int): Int = (x shl 16) or (z and 0xFFFF)

    public fun unpackX(packed: Int): Int = packed ushr 16

    public fun unpackZ(packed: Int): Int = packed and 0xFFFF
}
