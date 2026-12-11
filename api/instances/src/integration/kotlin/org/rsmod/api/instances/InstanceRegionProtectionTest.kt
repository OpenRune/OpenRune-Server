package org.rsmod.api.instances

import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.entity.Player
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid

class InstanceRegionProtectionTest {
    @Test
    fun GameTestState.`instance survives another being created before its owner enters`() =
        runInjectedGameTest(Deps::class) { deps ->
            val first = deps.create(player)
            val second = deps.create(registerPlayer())

            assertTrue(deps.isValid(first)) { "First instance region was deleted." }
            assertTrue(deps.isValid(second)) { "Second instance region was deleted." }
        }

    @Test
    fun GameTestState.`instance survives the inactive region sweep while its owner is outside`() =
        runInjectedGameTest(Deps::class) { deps ->
            val session = deps.create(player)

            advance(ticks = 1)
            removeInactiveRegions()

            assertTrue(deps.isValid(session)) { "Instance region was swept before entry." }
            val joined = deps.manager.join(player, session, mapClock.cycle, forceAccess = true)
            assertTrue(joined is InstanceManager.Result.Joined) { "Join failed: $joined" }
        }

    @Test
    fun GameTestState.`destroyed instance releases its region to the sweep`() =
        runInjectedGameTest(Deps::class) { deps ->
            val session = deps.create(player)
            val region = checkNotNull(deps.manager.regionOf(session))

            deps.manager.cancelPendingEntry(player, mapClock.cycle)
            removeInactiveRegions()

            assertEquals(Region.INVALID_SLOT, region.slot)
        }

    class Deps
    @Inject
    constructor(val manager: InstanceManager, private val regionRepo: RegionRepository) {
        fun create(owner: Player): InstanceSession {
            val result = manager.create(owner, KEY, SPEC, InstanceAccess.Private, currentTick = 0)
            check(result is InstanceManager.Result.Created) { "Create failed: $result" }
            return result.session
        }

        fun isValid(session: InstanceSession): Boolean {
            val region = manager.regionOf(session) ?: return false
            return regionRepo.isValid(region)
        }
    }

    private companion object {
        private const val KEY = "region_protection_test"

        private val TEMPLATE =
            RegionTemplate.create {
                copy(225, 562, 0) {
                    zoneWidth = 4
                    zoneLength = 4
                }
            }

        private val SPEC =
            InstanceSpec(
                fee = 0,
                maxPlayers = 1,
                reclaimTicks = 0,
                graceTicks = 0,
                destroyWhenEmpty = true,
                area =
                    InstanceArea.template(
                        template = TEMPLATE,
                        enterCoord = RegionLocal(0, 28, 70, 9, 17),
                        exitCoord = CoordGrid(0, 50, 50, 0, 0),
                    ),
                settingsRowId = 0,
            )
    }
}
