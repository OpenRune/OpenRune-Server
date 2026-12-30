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
    fun GameTestState.`logout before entry releases the region without setting a login exit`() =
        runInjectedGameTest(Deps::class) { deps ->
            val session = deps.create(player)
            val region = checkNotNull(deps.manager.regionOf(session))

            deps.manager.handleLogout(player, mapClock.cycle)
            removeInactiveRegions()

            assertEquals(Region.INVALID_SLOT, region.slot)
            assertNull(player.attr[InstanceAttributes.LOGIN_EXIT_COORD])
        }

    @Test
    fun GameTestState.`guest can leave after owner exits and logs out`() =
        runInjectedGameTest(Deps::class) { deps ->
            val manager = deps.manager
            val tick = mapClock.cycle
            val created = manager.create(
                player, KEY, SPEC.copy(maxPlayers = 2), InstanceAccess.Friends, tick
            )
            check(created is InstanceManager.Result.Created) { "Create failed: $created" }
            val session = created.session
            val region = checkNotNull(manager.regionOf(session))
            player.coords = created.enter
            manager.finalizeEntry(player, session, tick)

            val guest = registerPlayer()
            val joined = manager.join(guest, session, tick)
            check(joined is InstanceManager.Result.Joined) { "Join failed: $joined" }
            guest.coords = joined.enter
            manager.finalizeEntry(guest, session, tick)

            player.coords = manager.leave(player, session, tick)
            manager.handleLogout(player, tick)
            removeInactiveRegions()

            assertEquals(session, manager.sessionForId(session.id))
            assertEquals(region, manager.regionOf(session))
            assertTrue(deps.isValid(session)) { "Occupied region was released." }
            assertEquals(session, manager.sessionForPlayer(guest))
            assertNull(guest.attr[InstanceAttributes.LOGIN_EXIT_COORD])
            guest.coords = manager.leave(guest, session, tick)
            assertEquals(EXIT_COORD, guest.coords)
            assertNull(manager.sessionForPlayer(guest))
            assertNull(manager.sessionForId(session.id))
            removeInactiveRegions()
            assertEquals(Region.INVALID_SLOT, region.slot)
        }

    @Test
    fun GameTestState.`guest keeps the room when its owner joins another`() =
        runInjectedGameTest(Deps::class) { deps ->
            val manager = deps.manager
            val tick = mapClock.cycle
            val spec = SPEC.copy(maxPlayers = 2)

            fun createAndEnter(owner: Player): InstanceSession {
                val created = manager.create(owner, KEY, spec, InstanceAccess.Friends, tick)
                check(created is InstanceManager.Result.Created) { "Create failed: $created" }
                owner.coords = created.enter
                manager.finalizeEntry(owner, created.session, tick)
                return created.session
            }

            fun joinAndEnter(visitor: Player, session: InstanceSession) {
                val joined = manager.join(visitor, session, tick)
                check(joined is InstanceManager.Result.Joined) { "Join failed: $joined" }
                visitor.coords = joined.enter
                manager.finalizeEntry(visitor, session, tick)
            }

            val session = createAndEnter(player)
            val guest = registerPlayer()
            joinAndEnter(guest, session)
            player.coords = manager.leave(player, session, tick)

            val other = createAndEnter(registerPlayer())
            joinAndEnter(player, other)
            removeInactiveRegions()

            assertEquals(other, manager.sessionForPlayer(player))
            assertEquals(session, manager.sessionForPlayer(guest))
            assertTrue(deps.isValid(session)) { "Occupied region was released." }

            guest.coords = manager.leave(guest, session, tick)
            assertNull(manager.sessionForId(session.id))
            assertEquals(other, manager.sessionForPlayer(player))
        }

    @Test
    fun GameTestState.`logout outside an entered room keeps its reclaim window`() =
        runInjectedGameTest(Deps::class) { deps ->
            val manager = deps.manager
            val tick = mapClock.cycle
            val spec = SPEC.copy(destroyWhenEmpty = false, reclaimTicks = 2)
            val created = manager.create(player, KEY, spec, InstanceAccess.Private, tick)
            check(created is InstanceManager.Result.Created) { "Create failed: $created" }
            val session = created.session
            val region = checkNotNull(manager.regionOf(session))
            player.coords = created.enter
            manager.finalizeEntry(player, session, tick)

            player.coords = manager.leave(player, session, tick)
            manager.handleLogout(player, tick)
            manager.tickReclaim(tick + 1)
            removeInactiveRegions()
            assertTrue(deps.isValid(session)) { "Region was released before the reclaim deadline." }

            manager.tickReclaim(tick + 2)
            removeInactiveRegions()
            assertNull(manager.sessionForId(session.id))
            assertEquals(Region.INVALID_SLOT, region.slot)
        }

    @Test
    fun GameTestState.`logout inside an instance without an exit keeps its login exit unset`() =
        runInjectedGameTest(Deps::class) { deps ->
            deps.enter(player, CoordGrid.ZERO, mapClock.cycle)

            deps.manager.handleLogout(player, mapClock.cycle)

            assertNull(player.attr[InstanceAttributes.LOGIN_EXIT_COORD])
        }

    @Test
    fun GameTestState.`logout inside an instance stores its configured login exit`() =
        runInjectedGameTest(Deps::class) { deps ->
            deps.enter(player, EXIT_COORD, mapClock.cycle)

            deps.manager.handleLogout(player, mapClock.cycle)

            assertEquals(EXIT_COORD.packed, player.attr[InstanceAttributes.LOGIN_EXIT_COORD])
        }

    class Deps
    @Inject
    constructor(val manager: InstanceManager, private val regionRepo: RegionRepository) {
        fun create(owner: Player): InstanceSession = create(owner, EXIT_COORD, currentTick = 0).session

        fun enter(player: Player, exitCoord: CoordGrid, currentTick: Int) {
            val created = create(player, exitCoord, currentTick)
            player.coords = created.enter
            manager.finalizeEntry(player, created.session, currentTick)
        }

        private fun create(
            owner: Player,
            exitCoord: CoordGrid,
            currentTick: Int,
        ): InstanceManager.Result.Created {
            val spec = SPEC.copy(area = AREA.copy(exitCoord = exitCoord))
            val result = manager.create(owner, KEY, spec, InstanceAccess.Private, currentTick)
            check(result is InstanceManager.Result.Created) { "Create failed: $result" }
            return result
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

        private val EXIT_COORD = CoordGrid(0, 50, 50, 0, 0)

        private val AREA =
            InstanceArea.template(
                template = TEMPLATE,
                enterCoord = RegionLocal(0, 28, 70, 9, 17),
                exitCoord = EXIT_COORD,
            )

        private val SPEC =
            InstanceSpec(
                fee = 0,
                maxPlayers = 1,
                reclaimTicks = 0,
                graceTicks = 0,
                destroyWhenEmpty = true,
                area = AREA,
                settingsRowId = 0,
            )
    }
}
