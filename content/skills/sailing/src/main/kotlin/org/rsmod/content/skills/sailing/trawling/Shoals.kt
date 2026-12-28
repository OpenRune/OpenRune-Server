package org.rsmod.content.skills.sailing.trawling

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MoveRestrict
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * One shoal out at sea: the ripples npc that shows it and the clickbox loc its Rod-fish is on,
 * both [SIZE] tiles across, and the fish that wander inside them, swimming its [route] round and
 * round.
 */
public class Shoal(public val route: ShoalRoute, public val path: List<CoordGrid>, public val stopsAt: IntArray) {
    /** The kind it is now: its route's, or a mixed shoal for a couple of stops. */
    public var kind: ShoalKind = route.kind
    public var npc: Npc? = null
    public val fish: MutableList<Npc> = ArrayList()
    public var loc: LocInfo? = null

    /** Its place on [path]: the tile its centre is on. */
    public var index: Int = 0

    /** The stop it's at (an index into the route's stops), or -1 while it swims. */
    public var stoppedAt: Int = 0

    /** Counts the stops it has made, so bait spread at one stop isn't used at the next. */
    public var visits: Int = 0
    public var stopTicksLeft: Int = route.kind.stopTicks
    public var depth: Depth = Depth.Shallow
    public var mixedStopsLeft: Int = 0

    /** How far along its next step it is, in steps: it swims at the pace its lap takes. */
    public var progress: Double = 0.0
    public var nextDepthAnim: Int = 0

    /** Ticks it has stayed off its path's tile (something in the water it won't cross). */
    public var stuckTicks: Int = 0

    public val centre: CoordGrid
        get() = path[index]

    public val southWest: CoordGrid
        get() = centre.translate(-HALF, -HALF)

    public val stopped: Boolean
        get() = stoppedAt >= 0

    /** Steps a tick: its path's length over the ticks it isn't stopped, a step a tick at most. */
    public val pace: Double =
        run {
            val swimming = route.lapTicks - route.stops.size * route.kind.stopTicks
            if (swimming <= 0) 1.0 else (path.size.toDouble() / swimming).coerceIn(0.05, 1.0)
        }

    /** Chebyshev tiles from [coords] to the nearest of its tiles. */
    public fun distanceTo(coords: CoordGrid): Int {
        val sw = southWest
        val dx = max(max(sw.x - coords.x, coords.x - (sw.x + SIZE - 1)), 0)
        val dz = max(max(sw.z - coords.z, coords.z - (sw.z + SIZE - 1)), 0)
        return max(dx, dz)
    }

    public companion object {
        public const val SIZE: Int = 6
        public const val HALF: Int = SIZE / 2
    }
}

/**
 * The world's shoals (deep sea trawling, from the OSRS Wiki's shoal pages): each swims its route
 * at the pace its lap takes and stops at each of the route's stops for its kind's stop timer.
 * Stopped, a shoal of more than one depth goes shallow (or, for one of three depths, shallow or
 * deep), then back to moderate halfway through the timer, and swims at moderate depth; a one-depth
 * shoal is always shallow. Leaving a stop, a shoal has [Trawling.MIXED_CHANCE] in 100 of becoming
 * its mixed shoal for [Trawling.MIXED_STOPS] stops.
 *
 * Paths between stops go over open water (a breadth-first search over the tiles a boat can sail),
 * or straight when there is none to search.
 */
@Singleton
public class Shoals
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val collision: CollisionFlagMap,
    private val boats: SailingBoats,
    private val random: GameRandom,
) {
    public val all: MutableList<Shoal> = ArrayList()

    /** Spawns every route's shoal at its first stop. */
    public fun start() {
        if (all.isNotEmpty()) {
            return
        }
        for (route in Trawling.ROUTES) {
            all += spawn(route)
        }
    }

    public fun spawn(route: ShoalRoute): Shoal {
        val (path, stops) = buildPath(route.stops)
        val shoal = Shoal(route, path, stops)
        shoal.index = stops.first()
        settleDepth(shoal)
        val npc = Npc(RIPPLES, shoal.southWest)
        npc.moveRestrict = MoveRestrict.BlockedNormal
        npc.mode = NpcMode.None
        npcRepo.add(npc, Int.MAX_VALUE)
        shoal.npc = npc
        repeat(FISH_COUNT) { shoal.fish += spawnFish(shoal) }
        placeLoc(shoal)
        return shoal
    }

    private fun spawnFish(shoal: Shoal): Npc {
        val fish = Npc(WANDERING_FISH, randomSpot(shoal))
        fish.moveRestrict = MoveRestrict.BlockedNormal
        fish.mode = NpcMode.None
        npcRepo.add(fish, Int.MAX_VALUE)
        return fish
    }

    /** Somewhere for a fish inside the shoal's tiles. */
    private fun randomSpot(shoal: Shoal): CoordGrid = shoal.southWest.translate(random.of(0, FISH_ROOM), random.of(0, FISH_ROOM))

    /** The shoal within [range] tiles of [coords] (on level 0), the nearest first. */
    public fun near(coords: CoordGrid, range: Int): Shoal? =
        all.filter { coords.level == 0 && it.distanceTo(coords) <= range }.minByOrNull { it.distanceTo(coords) }

    /** The shoal whose clickbox loc is at [coords]. */
    public fun atLoc(coords: CoordGrid): Shoal? = all.firstOrNull { it.loc?.coords == coords }

    public fun tick() {
        for (shoal in all) {
            tick(shoal)
        }
    }

    private fun tick(shoal: Shoal) {
        val npc = shoal.npc ?: return
        npc.mode = NpcMode.None
        if (shoal.stopped) {
            if (--shoal.stopTicksLeft <= 0) {
                leaveStop(shoal)
            } else if (shoal.kind.depths.size > 1 && shoal.stopTicksLeft == shoal.route.kind.stopTicks / 2) {
                setDepth(shoal, Depth.Moderate)
            }
        } else {
            swim(shoal, npc)
        }
        wander(shoal)
        if (shoal.nextDepthAnim-- <= 0) {
            playDepth(shoal)
        }
    }

    private fun swim(shoal: Shoal, npc: Npc) {
        shoal.progress += shoal.pace
        if (shoal.progress >= 1.0) {
            shoal.progress -= 1.0
            shoal.index = (shoal.index + 1) % shoal.path.size
            move(npc, shoal.southWest, reach = 2)
            placeLoc(shoal)
            val stop = shoal.stopsAt.indexOf(shoal.index)
            if (stop >= 0) {
                arrive(shoal, stop)
            }
        }
    }

    /** Each fish swims to a new spot in the shoal now and then, and whenever the shoal leaves it behind. */
    private fun wander(shoal: Shoal) {
        val sw = shoal.southWest
        for (fish in shoal.fish) {
            fish.mode = NpcMode.None
            val inside = fish.coords.x - sw.x in 0..FISH_ROOM && fish.coords.z - sw.z in 0..FISH_ROOM
            if (!inside || random.of(FISH_WANDER_TICKS) == 0) {
                move(fish, randomSpot(shoal), reach = Shoal.SIZE)
            }
        }
    }

    private fun move(npc: Npc, to: CoordGrid, reach: Int) {
        if (abs(npc.coords.x - to.x) > reach || abs(npc.coords.z - to.z) > reach) {
            // Something it won't swim over: on to its path's tile.
            npc.telejump(collision, to)
        } else {
            npc.walk(to)
        }
    }

    private fun arrive(shoal: Shoal, stop: Int) {
        shoal.stoppedAt = stop
        shoal.visits++
        shoal.stopTicksLeft = shoal.route.kind.stopTicks
        shoal.progress = 0.0
        settleDepth(shoal)
    }

    private fun leaveStop(shoal: Shoal) {
        shoal.stoppedAt = -1
        if (shoal.mixedStopsLeft > 0 && --shoal.mixedStopsLeft == 0) {
            setKind(shoal, shoal.route.kind)
        } else if (shoal.mixedStopsLeft == 0 && random.of(1, 100) <= Trawling.MIXED_CHANCE) {
            setKind(shoal, Trawling.mixedFor(shoal.route.kind))
            shoal.mixedStopsLeft = Trawling.MIXED_STOPS
        }
        setDepth(shoal, if (shoal.kind.depths.size > 1) Depth.Moderate else Depth.Shallow)
    }

    private fun settleDepth(shoal: Shoal) {
        val depth =
            when {
                !shoal.stopped -> if (shoal.kind.depths.size > 1) Depth.Moderate else Depth.Shallow
                shoal.kind.depths.size == 3 -> if (random.of(0, 1) == 0) Depth.Shallow else Depth.Deep
                else -> Depth.Shallow
            }
        setDepth(shoal, depth)
    }

    /** Turns [shoal] into [kind] (a mixed shoal and back): its clickbox changes with it. */
    public fun setKind(shoal: Shoal, kind: ShoalKind) {
        if (shoal.kind === kind) {
            return
        }
        shoal.kind = kind
        placeLoc(shoal)
    }

    public fun setDepth(shoal: Shoal, depth: Depth) {
        if (shoal.depth == depth && shoal.nextDepthAnim > 0) {
            return
        }
        shoal.depth = depth
        playDepth(shoal)
    }

    private fun playDepth(shoal: Shoal) {
        val seq = DEPTH_SEQS.getValue(shoal.depth)
        shoal.npc?.anim(seq)
        shoal.fish.forEach { it.anim(seq) }
        val ticks = ServerCacheManager.getAnim(seq.asRSCM(RSCMType.SEQ))?.tickDuration ?: 0
        shoal.nextDepthAnim = if (ticks > 0) ticks else DEPTH_REPLAY_TICKS
    }

    private fun placeLoc(shoal: Shoal) {
        shoal.loc?.let { locRepo.del(it, Int.MAX_VALUE) }
        shoal.loc = locRepo.add(shoal.southWest, shoal.kind.loc, Int.MAX_VALUE, LocAngle.West, LocShape.CentrepieceStraight)
    }

    /** Removes every shoal (tests). */
    public fun clear() {
        for (shoal in all) {
            shoal.loc?.let { locRepo.del(it, Int.MAX_VALUE) }
            shoal.npc?.let { npcRepo.del(it, Int.MAX_VALUE) }
            shoal.fish.forEach { npcRepo.del(it, Int.MAX_VALUE) }
        }
        all.clear()
    }

    /* Paths */

    private fun sailable(x: Int, z: Int): Boolean = boats.sailable.isSailable(x, z, 0)

    /**
     * The route's loop as one list of tiles, and the index each stop is at: open water between
     * stops where there is any (each stop moved onto the nearest open water within [SNAP_RANGE]).
     */
    public fun buildPath(stops: List<CoordGrid>): Pair<List<CoordGrid>, IntArray> {
        val snapped = stops.map { snap(it) }
        val path = ArrayList<CoordGrid>()
        val indexes = IntArray(snapped.size)
        for (i in snapped.indices) {
            indexes[i] = path.size
            val from = snapped[i]
            val to = snapped[(i + 1) % snapped.size]
            val leg = search(from, to) ?: straight(from, to)
            path += from
            path += leg.dropLast(1)
        }
        if (path.isEmpty()) {
            path += stops.first()
        }
        return path to indexes
    }

    private fun snap(coords: CoordGrid): CoordGrid {
        if (sailable(coords.x, coords.z)) {
            return coords
        }
        for (r in 1..SNAP_RANGE) {
            for (dx in -r..r) {
                for (dz in -r..r) {
                    if (max(abs(dx), abs(dz)) == r && sailable(coords.x + dx, coords.z + dz)) {
                        return coords.translate(dx, dz)
                    }
                }
            }
        }
        return coords
    }

    /** The steps from [from] to [to] (not [from], ending on [to]) in a straight line. */
    private fun straight(from: CoordGrid, to: CoordGrid): List<CoordGrid> {
        val steps = ArrayList<CoordGrid>()
        var x = from.x
        var z = from.z
        while (x != to.x || z != to.z) {
            x += (to.x - x).sign
            z += (to.z - z).sign
            steps += CoordGrid(x, z, 0)
        }
        return steps
    }

    /** A shortest path over open water, in eight directions, inside the two tiles' box and a margin. */
    private fun search(from: CoordGrid, to: CoordGrid): List<CoordGrid>? {
        if (!sailable(from.x, from.z) || !sailable(to.x, to.z) || from == to) {
            return null
        }
        val minX = minOf(from.x, to.x) - SEARCH_MARGIN
        val minZ = minOf(from.z, to.z) - SEARCH_MARGIN
        val width = abs(from.x - to.x) + SEARCH_MARGIN * 2 + 1
        val height = abs(from.z - to.z) + SEARCH_MARGIN * 2 + 1
        val came = IntArray(width * height) { -1 }
        val start = (from.x - minX) + (from.z - minZ) * width
        val goal = (to.x - minX) + (to.z - minZ) * width
        val queue = IntArray(width * height)
        var head = 0
        var tail = 0
        queue[tail++] = start
        came[start] = start
        while (head < tail) {
            val at = queue[head++]
            if (at == goal) {
                break
            }
            val ax = at % width
            val az = at / width
            for ((dx, dz) in DIRECTIONS) {
                val nx = ax + dx
                val nz = az + dz
                if (nx !in 0 until width || nz !in 0 until height) continue
                val next = nx + nz * width
                if (came[next] != -1) continue
                if (!sailable(minX + nx, minZ + nz)) continue
                // No cutting a corner of land on a diagonal.
                if (dx != 0 && dz != 0 && (!sailable(minX + ax + dx, minZ + az) || !sailable(minX + ax, minZ + az + dz))) continue
                came[next] = at
                queue[tail++] = next
            }
        }
        if (came[goal] == -1) {
            return null
        }
        val steps = ArrayList<CoordGrid>()
        var at = goal
        while (at != start) {
            steps += CoordGrid(minX + at % width, minZ + at / width, 0)
            at = came[at]
        }
        steps.reverse()
        return steps
    }

    public companion object {
        public const val RIPPLES: String = "npc.sailing_shoal_ripples"
        public const val WANDERING_FISH: String = "npc.sailing_shoal_wandering_fish"

        /** The fish in a shoal, as counted in a live capture of a krill shoal. */
        public const val FISH_COUNT: Int = 10

        /** A fish is 2 tiles across, so this far from the shoal's corner it is still inside. */
        private const val FISH_ROOM = Shoal.SIZE - 2

        /** UNVERIFIED: a fish swims on once in this many ticks. */
        private const val FISH_WANDER_TICKS = 5
        private const val SNAP_RANGE = 12
        private const val SEARCH_MARGIN = 48
        private const val DEPTH_REPLAY_TICKS = 8

        private val DIRECTIONS =
            listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, 1 to -1, -1 to 1, -1 to -1)

        public val DEPTH_SEQS: Map<Depth, String> =
            mapOf(
                Depth.Shallow to "seq.deep_sea_trawling_shoal_shallow",
                Depth.Moderate to "seq.deep_sea_trawling_shoal_mid",
                Depth.Deep to "seq.deep_sea_trawling_shoal_deep",
            )
    }
}
