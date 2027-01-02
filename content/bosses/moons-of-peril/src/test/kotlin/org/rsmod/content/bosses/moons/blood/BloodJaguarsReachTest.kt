package org.rsmod.content.bosses.moons.blood

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.content.bosses.moons.Moon

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class BloodJaguarsReachTest {
    @Test
    fun `pools take one half of every glyph and the jaguar the other`() {
        val moon = Moon.Blood
        val ring = BloodArena.perimeter(-1, Moon.BOSS_SIZE).map { (dx, dz) -> moon.southWest.translate(dx, dz) }
        for (glyph in Moon.GLYPH_OFFSETS.indices) {
            val corner = moon.glyph(glyph)
            val tiles = (0..1).flatMap { dx -> (0..1).map { dz -> corner.translate(dx, dz) } }
            assertEquals(tiles.toSet() - ring.toSet(), moon.jaguarReach(glyph).toSet(), "glyph $glyph")
        }
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}
