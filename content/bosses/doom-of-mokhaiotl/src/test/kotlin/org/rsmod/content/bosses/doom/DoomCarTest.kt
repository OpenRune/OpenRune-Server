package org.rsmod.content.bosses.doom

import kotlin.math.abs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DoomCarTest {
    private val centre = DoomArena.BOSS_SPAWN.translate(2, 2)

    @Test
    fun `rush aims four tiles beyond the player in each compass octant`() {
        val directions = listOf(0 to -1, -1 to -1, -1 to 0, -1 to 1, 0 to 1, 1 to 1, 1 to 0, 1 to -1)
        for ((dx, dz) in directions) {
            val player = centre.translate(dx * 3, dz * 3)
            assertEquals(centre.translate(dx * 7, dz * 7), DoomCar.destination(centre, player, centre))
        }
    }

    @Test
    fun `rush uses nearest octant rather than the signs of both axes`() {
        assertEquals(centre.translate(9, 0), DoomCar.destination(centre, centre.translate(5, 1), centre))
        assertEquals(centre.translate(9, 9), DoomCar.destination(centre, centre.translate(5, 3), centre))
    }

    @Test
    fun `an eye stops where its line leaves the arena instead of sliding along the wall`() {
        val cases =
            listOf(
                Triple(-5 to -10, -7 to -6, -10 to -5),
                Triple(-7 to -3, -10 to -8, -10 to -6),
                Triple(2 to -4, 5 to -9, 8 to -10),
                Triple(8 to 0, -2 to -6, -2 to -10),
                Triple(1 to 8, 6 to 12, 3 to 10),
                Triple(-4 to -10, -8 to -12, -4 to -10),
                Triple(0 to 10, 5 to -1, 10 to 0),
                Triple(0 to 0, 8 to -3, 10 to 0),
            )
        for ((boss, player, eye) in cases) {
            val destination = DoomCar.destination(centre.translate(boss.first, boss.second), centre.translate(player.first, player.second), centre)
            assertEquals(centre.translate(eye.first, eye.second), destination)
        }
    }

    @Test
    fun `destinations stay within the arena after the boss repositions`() {
        for (dx in -10..10) {
            for (dz in -10..10) {
                val boss = centre.translate(dx, dz)
                val destination = DoomCar.destination(boss, centre.translate(-dx, -dz), centre)
                assertTrue(abs(destination.x - centre.x) <= 10)
                assertTrue(abs(destination.z - centre.z) <= 10)
                assertEquals(centre.level, destination.level)
                val sw = destination.translate(-2, -2)
                assertTrue(DoomArena.onFloor(DoomArena.BOSS_SPAWN, sw))
                assertTrue(DoomArena.onFloor(DoomArena.BOSS_SPAWN, sw.translate(4, 4)))
            }
        }
    }

    @Test
    fun `clamped rush paths visit every tile without overshooting or gaps`() {
        for (dx in -20..20) {
            for (dz in -20..20) {
                val destination = centre.translate(dx, dz)
                val path = DoomCar.path(centre, destination)
                assertEquals(centre.chebyshevDistance(destination), path.size)
                assertEquals(destination, path.lastOrNull() ?: centre)
                for ((from, to) in (listOf(centre) + path).zipWithNext()) {
                    assertEquals(1, from.chebyshevDistance(to))
                }
            }
        }
    }

    @Test
    fun `the body sweep includes intermediate tiles and the full boss footprint`() {
        val sw = DoomArena.BOSS_SPAWN
        val swept = DoomCar.sweptTiles(listOf(sw) + DoomCar.path(sw, sw.translate(4, 0)), 5)
        assertTrue(sw.translate(2, 2) in swept)
        assertTrue(sw.translate(8, 4) in swept)
        assertFalse(sw.translate(9, 4) in swept)
        assertFalse(sw.translate(4, 5) in swept)
        assertEquals(45, swept.size)
    }

    private val sw = DoomArena.BOSS_SPAWN
    private val floor = (-20..20).flatMap { dx -> (-20..20).map { dz -> centre.translate(dx, dz) } }

    private fun trampled(dx: Int, dz: Int, speed: Int = 8): Set<org.rsmod.map.CoordGrid> {
        val landing = sw.translate(dx, dz)
        var from = sw
        return DoomCar.path(sw, landing).chunked(speed).flatMap { chunk ->
            DoomCar.trampledTiles(listOf(from) + chunk, 5, sw, landing).also { from = chunk.last() }
        }.toSet()
    }

    @Test
    fun `a zoom straight east or north keeps the rock under the eye and everything past the landing corner`() {
        for (distance in listOf(3, 8, 10, 17)) {
            val east = trampled(distance, 0)
            assertFalse(centre.translate(distance, 0) in east)
            assertFalse(centre.translate(distance - 1, 0) in east)
            assertTrue(centre.translate(distance - 2, 2) in east)
            assertTrue(centre.translate(distance - 2, -2) in east)
            assertFalse(centre.translate(distance - 2, 3) in east)
            val north = trampled(0, distance)
            assertFalse(centre.translate(0, distance) in north)
            assertFalse(centre.translate(2, distance - 1) in north)
            assertTrue(centre.translate(-2, distance - 2) in north)
            assertFalse(centre.translate(-3, distance - 2) in north)
        }
    }

    @Test
    fun `every other zoom tramples the rock under the eye and the whole landing footprint`() {
        for ((dx, dz) in listOf(-10 to 0, 0 to -10, 7 to 7, -7 to 7, 7 to -7, -7 to -7)) {
            val tiles = trampled(dx, dz)
            assertTrue(centre.translate(dx, dz) in tiles)
            for (x in 0..4) for (z in 0..4) assertTrue(sw.translate(dx + x, dz + z) in tiles)
        }
    }

    @Test
    fun `ripples cover the radius-250 circle and the damage reaches past it`() {
        val slammed = DoomCar.slamTiles(centre, emptySet(), floor)
        assertTrue(centre.translate(15, 5) in slammed)
        assertFalse(centre.translate(15, 6) in slammed)
        assertTrue(centre.translate(11, 11) in slammed)
        assertFalse(centre.translate(12, 11) in slammed)
        assertTrue(centre.translate(3, 0) in slammed)
        assertTrue(DoomCar.slamHits(centre, centre.translate(15, 6), emptySet()))
        assertTrue(DoomCar.slamHits(centre, centre.translate(19, 0), emptySet()))
        assertTrue(DoomCar.slamHits(centre, centre.translate(18, 6), setOf(centre.translate(5, 5))))
    }

    @Test
    fun `a rock shadows the tiles behind it but not itself or the tiles in front`() {
        val rock = centre.translate(5, 0)
        val slammed = DoomCar.slamTiles(centre, setOf(rock), floor)
        assertTrue(centre.translate(4, 0) in slammed)
        assertFalse(rock in slammed)
        assertFalse(centre.translate(6, 0) in slammed)
        assertFalse(centre.translate(12, 0) in slammed)
        assertTrue(centre.translate(6, 3) in slammed)
        assertFalse(DoomCar.slamHits(centre, centre.translate(6, 0), setOf(rock)))
        assertFalse(DoomCar.slamHits(centre, centre.translate(19, 0), setOf(rock)))
        assertTrue(DoomCar.slamHits(centre, centre.translate(4, 0), setOf(rock)))
    }

    @Test
    fun `the shadow follows the line of sight, which is wider than a straight line`() {
        val recorded =
            listOf(
                (-8 to 6) to listOf(-8 to 7, -9 to 8, -10 to 9, -11 to 9, -11 to 10, -12 to 10),
                (-4 to 0) to listOf(-6 to 1, -6 to -1, -7 to 1, -7 to -1),
                (-9 to 2) to listOf(-10 to 3),
                (-6 to 3) to listOf(-6 to 4, -8 to 5),
                (-9 to -4) to listOf(-9 to -5, -11 to -6),
            )
        for ((rock, hidden) in recorded) {
            val rocks = setOf(centre.translate(rock.first, rock.second))
            for ((dx, dz) in hidden) {
                assertTrue(DoomCar.sightBlocked(centre, centre.translate(dx, dz), rocks), "$rock should hide $dx,$dz")
                assertFalse(DoomCar.slamHits(centre, centre.translate(dx, dz), rocks))
            }
        }
        assertFalse(DoomCar.sightBlocked(centre, centre.translate(-8, 5), setOf(centre.translate(-8, 6))))
        assertFalse(DoomCar.sightBlocked(centre, centre, setOf(centre.translate(1, 0))))
    }

    @Test
    fun `a rock under the boss off its middle casts a shadow`() {
        val slammed = DoomCar.slamTiles(centre, setOf(centre.translate(1, 0)), floor)
        assertFalse(centre.translate(8, 0) in slammed)
        assertTrue(centre.translate(-8, 0) in slammed)
    }

    @Test
    fun `a rock on the boss centre tile blocks the whole slam and only the rocks under the body are destroyed`() {
        val under = centre.translate(2, -1)
        val rocks = setOf(centre, under, centre.translate(5, 0), centre.translate(0, 8))
        assertTrue(DoomCar.slamTiles(centre, rocks, floor).isEmpty())
        assertFalse(DoomCar.slamHits(centre, centre.translate(0, 3), rocks))
        assertEquals(setOf(centre, under), DoomCar.exposedRocks(centre, sw, 5, rocks).toSet())
    }

    @Test
    fun `only exposed rocks within 15 tiles crumble`() {
        val near = centre.translate(5, 0)
        val behind = centre.translate(8, 0)
        val far = centre.translate(0, 16)
        val edge = centre.translate(0, 15)
        val under = centre.translate(-1, 2)
        val exposed = DoomCar.exposedRocks(centre, sw, 5, setOf(near, behind, far, edge, under))
        assertEquals(setOf(near, edge, under), exposed.toSet())
    }

    private fun fall(player: org.rsmod.map.CoordGrid, clusters: Int, centreFirst: Boolean, seed: Int, taken: Set<org.rsmod.map.CoordGrid> = emptySet()): List<org.rsmod.map.CoordGrid> {
        val random = kotlin.random.Random(seed)
        val free = (-12..12).flatMap { dx -> (-12..12).map { dz -> centre.translate(dx, dz) } } - taken
        return DoomCar.fallingRocks(centre, player, free, clusters, centreFirst) { random.nextInt(it) }
    }

    @Test
    fun `burrow rocks fall in clusters of four with no rock alone`() {
        repeat(300) { seed ->
            val taken = setOf(centre.translate(8, 0), centre.translate(6, 0))
            val rocks = fall(centre.translate(-3, 2), clusters = 4, centreFirst = false, seed = seed, taken = taken)
            assertTrue(rocks.size in 10..16)
            assertEquals(rocks.size, rocks.toSet().size)
            assertTrue(rocks.none { it in taken })
            assertTrue(rocks.all { abs(it.x - centre.x) <= 12 && abs(it.z - centre.z) <= 12 })
            if (rocks.size == 16) for (rock in rocks) assertTrue(rocks.any { it != rock && it.chebyshevDistance(rock) <= 4 })
            for (cluster in rocks.chunked(4).filter { it.size == 4 }.takeIf { rocks.size == 16 }.orEmpty()) {
                assertTrue(cluster.first().chebyshevDistance(centre) >= 5)
                assertTrue(cluster.drop(1).all { it.chebyshevDistance(cluster.first()) in 2..4 })
            }
        }
    }

    @Test
    fun `burrow rocks fall on the player's side of the boss`() {
        var near = 0
        var far = 0
        var total = 0
        repeat(400) { seed ->
            for (rock in fall(centre.translate(-3, 2), clusters = 4, centreFirst = false, seed = seed)) {
                total++
                if (rock.x < centre.x) near++
                if (rock.x > centre.x + 7) far++
            }
        }
        assertTrue(near * 100 / total in 62..82, "west of the middle: $near of $total")
        assertTrue(far * 100 / total <= 8, "far east: $far of $total")
    }

    @Test
    fun `the centre rock leads its own cluster on the delves that have one`() {
        repeat(100) { seed ->
            val rocks = fall(centre.translate(-3, 0), clusters = 6, centreFirst = true, seed = seed)
            assertEquals(centre, rocks.first())
            assertTrue(rocks.size in 15..24)
        }
        assertTrue(fall(centre.translate(-3, 0), clusters = 3, centreFirst = false, seed = 1).size in 7..12)
    }

    @Test
    fun `every falling rock lands while the floor has room under the cap`() {
        val falling = List(23) { centre.translate(it - 11, 6) }
        assertEquals(falling, DoomCar.landingRocks(falling, standing = 2, cap = 25, centreFirst = true) { 0 })
        assertEquals(falling, DoomCar.landingRocks(falling, standing = 40, cap = Int.MAX_VALUE, centreFirst = false) { 0 })
    }

    @Test
    fun `falling rocks only fill the floor up to the cap and keep the centre rock`() {
        val falling = listOf(centre) + List(27) { centre.translate(it - 13, 7) }
        val random = kotlin.random.Random(7)
        repeat(200) {
            val landing = DoomCar.landingRocks(falling, standing = 17, cap = 25, centreFirst = true) { random.nextInt(it) }
            assertEquals(8, landing.size)
            assertEquals(8, landing.toSet().size)
            assertEquals(centre, landing.first())
            assertTrue(falling.containsAll(landing))
        }
        assertTrue(DoomCar.landingRocks(falling, standing = 25, cap = 25, centreFirst = true) { 0 }.isEmpty())
        assertTrue(DoomCar.landingRocks(falling, standing = 30, cap = 25, centreFirst = true) { 0 }.isEmpty())
    }

    @Test
    fun `burrow rock counts and the cap follow the delve level`() {
        assertEquals(26..32, DoomDelve.of(5).burrowRocks)
        assertEquals(20..24, DoomDelve.of(6).burrowRocks)
        assertEquals(20..24, DoomDelve.of(7).burrowRocks)
        assertEquals(15..16, DoomDelve.of(8).burrowRocks)
        assertEquals(11..12, DoomDelve.of(9).burrowRocks)
        for (level in 5..7) assertEquals(25, DoomDelve.of(level).burrowRockCap)
        for (level in 8..9) assertEquals(Int.MAX_VALUE, DoomDelve.of(level).burrowRockCap)
        assertEquals(listOf(8, 6, 6, 4, 3), (5..9).map { DoomDelve.of(it).burrowClusters })
    }
}
