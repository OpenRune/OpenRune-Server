package org.rsmod.content.bosses.giantmole

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.rsmod.api.table.GiantMoleBurrowPointsRow
import org.rsmod.game.hit.HitType
import org.rsmod.game.map.collision.add
import org.rsmod.game.map.collision.set
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

class GiantMoleRulesTest {
    @Test
    fun `burrow window matches the ten hitpoint cutoff`() {
        assertFalse(GiantMoleRules.canBurrow(10, 200))
        assertTrue(GiantMoleRules.canBurrow(11, 200))
        assertTrue(GiantMoleRules.canBurrow(100, 200))
        assertFalse(GiantMoleRules.canBurrow(101, 200))
    }

    @Test
    fun `magic splashes cannot force a burrow`() {
        assertTrue(GiantMoleRules.isMagicSplash(HitType.Magic, 0))
        assertFalse(GiantMoleRules.isMagicSplash(HitType.Magic, 1))
        assertFalse(GiantMoleRules.isMagicSplash(HitType.Melee, 0))
    }

    @Test
    fun `size three melee range accounts for the footprint`() {
        val mole = CoordGrid(1759, 5189)
        assertTrue(GiantMoleRules.withinMeleeRange(mole, CoordGrid(1762, 5190)))
        assertFalse(GiantMoleRules.withinMeleeRange(mole, CoordGrid(1763, 5190)))
        assertEquals(0, GiantMoleRules.distance(mole, 3, CoordGrid(1761, 5191)))
    }

    @Test
    fun `only open light sources are extinguished`() {
        assertEquals("obj.unlit_candle", GiantMoleRules.openLightTarget("obj.lit_candle"))
        assertEquals(
            "obj.unlit_black_candle",
            GiantMoleRules.openLightTarget("obj.lit_black_candle"),
        )
        assertEquals("obj.torch_unlit", GiantMoleRules.openLightTarget("obj.torch_lit"))
        assertEquals("obj.oil_lamp_unlit", GiantMoleRules.openLightTarget("obj.oil_lamp_lit"))
        assertNull(GiantMoleRules.openLightTarget("obj.bullseye_lantern_lit"))
        assertNull(GiantMoleRules.openLightTarget("obj.candle_lantern_lit"))
        assertNull(GiantMoleRules.openLightTarget("obj.oil_lantern_lit"))
    }

    @Test
    fun `burrow points are inside the lair`() {
        val burrowPoints = burrowPoints()
        assertTrue(burrowPoints.size >= 10)
        assertTrue(burrowPoints.all(GiantMoleRules::inMoleLair))
        assertTrue(GiantMoleRules.inMoleLair(GiantMoleRules.SPAWN))
    }

    @Test
    fun `burrow candidates require a clear size three footprint`() {
        val burrowPoints = burrowPoints()
        val collision = walkableBurrowPoints(burrowPoints)
        val current = burrowPoints.first()

        assertEquals(
            burrowPoints.size - 1,
            GiantMoleRules.burrowCandidates(collision, current).size,
        )

        collision.add(burrowPoints[1], CollisionFlag.LOC)
        assertTrue(
            GiantMoleRules.burrowCandidates(collision, current).none {
                it == burrowPoints[1]
            }
        )
    }

    @Test
    fun `burrow candidates avoid players nearby`() {
        val burrowPoints = burrowPoints()
        val collision = walkableBurrowPoints(burrowPoints)
        val current = burrowPoints.first()
        val blocked = listOf(burrowPoints[2])

        assertTrue(
            GiantMoleRules.burrowCandidates(collision, current, blocked).none {
                it == burrowPoints[2]
            }
        )
    }

    @Test
    fun `burrow roll deduplicates one attacker on a tick but not separate attackers`() {
        assertFalse(GiantMoleRules.shouldRollBurrow(10, 100, 10, 100))
        assertTrue(GiantMoleRules.shouldRollBurrow(10, 100, 10, 200))
        assertTrue(GiantMoleRules.shouldRollBurrow(10, 100, 11, 100))
        assertTrue(GiantMoleRules.shouldRollBurrow(-1, -1, 0, 100))
    }

    @Test
    fun `entry warning count is clamped to the varbit maximum`() {
        assertEquals(1, nextWarningCount(0))
        assertEquals(7, nextWarningCount(6))
        assertEquals(7, nextWarningCount(7))
        assertEquals(7, nextWarningCount(100))
    }

    @Test
    fun `mole hill digs claim the hill and its adjacent tiles`() {
        assertTrue(GiantMoleRules.onMoleHill(CoordGrid(2987, 3387)))
        assertTrue(GiantMoleRules.onMoleHill(CoordGrid(2986, 3387)))
        assertFalse(GiantMoleRules.onMoleHill(CoordGrid(2987, 3390)))
    }

    private fun burrowPoints(): List<CoordGrid> = GiantMoleBurrowPointsRow.all().map { it.coords }

    private fun walkableBurrowPoints(points: List<CoordGrid>): CollisionFlagMap {
        val collision = CollisionFlagMap()
        for (point in points) {
            for (dx in 0 until GiantMoleRules.NPC_SIZE) {
                for (dz in 0 until GiantMoleRules.NPC_SIZE) {
                    collision[point.translate(dx, dz)] = 0
                }
            }
        }
        return collision
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            GiantMoleTestCache.load()
        }
    }
}
