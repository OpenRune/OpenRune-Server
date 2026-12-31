package org.rsmod.api.repo

import org.junit.jupiter.api.Test
import org.rsmod.api.testing.GameTestState
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

class GameTestCollisionIsolationTest {
    @Test
    fun GameTestState.`collision writes do not leak into the next scope`() {
        val original = collision[X, Z, 0]
        check(original != CollisionFlagMap.DEFAULT_COLLISION_FLAG) { "Expected a loaded zone." }
        check(original and CollisionFlag.LOC == 0) { "Expected a tile without a loc flag." }

        runInjectedGameTest(CollisionFlagMap::class) { scoped ->
            scoped.add(X, Z, 0, CollisionFlag.LOC)
            assertEquals(original or CollisionFlag.LOC, scoped[X, Z, 0])
        }

        runInjectedGameTest(CollisionFlagMap::class) { scoped ->
            assertEquals(original, scoped[X, Z, 0])
        }
    }

    private companion object {
        private const val X = 3200
        private const val Z = 3204
    }
}
