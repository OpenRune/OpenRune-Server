package org.rsmod.content.events.leaguetasks.regions

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.area.AreaIndex
import org.rsmod.map.CoordGrid

class LeagueRevenantCavesTest {
    @Test
    fun GameTestState.`the revenant caves entrance needs the wilderness unlock`() =
        runInjectedGameTest(Dependencies::class) { dependencies ->
            val caves = "area.revenant_caves".asRSCM(RSCMType.AREA).toShort()
            dependencies.areas.registerAll(ENTRANCE, listOf(caves).iterator())
            val regions = dependencies.regions

            assertEquals(WILDERNESS, regions.lockedRegion(player, ENTRANCE)?.regionId)
            regions.select(player, slot = 0, region = WILDERNESS)
            assertNull(regions.lockedRegion(player, ENTRANCE))
        }

    class Dependencies @Inject constructor(val areas: AreaIndex, val regions: LeagueRegions)

    private companion object {
        const val WILDERNESS = 11
        val ENTRANCE = CoordGrid(3197, 10056, 0)
    }
}
