package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import jakarta.inject.Inject
import kotlin.math.abs
import kotlin.math.max
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.scripts.CurrentDuckScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
class CurrentDuckTest {
    class Deps
    @Inject
    constructor(val boats: SailingBoats, val ducks: CurrentDuckScript, val collision: CollisionFlagMap)

    @Test
    fun GameTestState.`a route is walked a tile a step, and its legs are where it turns`() = runGameTest {
        val spot = checkNotNull(Charting.spot("current_duck_catherby_bay"))
        val route = spot.data.route
        val steps = CurrentDuckScript.routeSteps(route)
        val length = route.zipWithNext { a, b -> max(abs(a.x - b.x), abs(a.z - b.z)) }.sum()
        assertEquals(length, steps.size)
        assertEquals(route.last(), steps.last())
        var from = route.first()
        for (step in steps) {
            assertTrue(max(abs(step.x - from.x), abs(step.z - from.z)) == 1) { "$from to $step" }
            from = step
        }
        // South, then south west and west (one leg: diagonals, then straight), then south west again.
        val legs = CurrentDuckScript.legStarts(route, steps)
        assertTrue(12 in legs) { "$legs" }
        assertTrue(18 !in legs) { "$legs" }
        assertTrue(26 in legs) { "$legs" }
        assertFalse(1 in legs)
    }

    @Test
    fun GameTestState.`a duck is released only from a boat, near a current worth tracking`() =
        runInjectedGameTest(Deps::class, null, SailingScript::class, CurrentDuckScript::class) { deps ->
            player.inv[0] = InvObj(DUCK.asRSCM(RSCMType.OBJ), 1)
            allocZoneCollision(player.coords)
            track()
            assertNull(deps.ducks.duckOf(player))

            board(deps.boats)
            // Port Sarim has no current, and a quest-gated one needs Current Affairs and 22 Sailing.
            track()
            assertNull(deps.ducks.duckOf(player))
            moorAt(deps.boats, CoordGrid(1978, 3106, 0))
            player.setBaseLevel("stat.sailing", 1)
            player.setCurrentLevel("stat.sailing", 1)
            track()
            assertNull(deps.ducks.duckOf(player))
            assertEquals(DUCK.asRSCM(RSCMType.OBJ), player.inv[0]?.id)
        }

    @Test
    fun GameTestState.`a released duck swims its current and charts it when collected`() =
        runInjectedGameTest(Deps::class, null, SailingScript::class, CurrentDuckScript::class) { deps ->
            val spot = checkNotNull(Charting.spot("current_duck_catherby_bay"))
            board(deps.boats)
            for (x in 2790..2845 step 8) {
                for (z in 3315..3425 step 8) {
                    allocZoneCollision(CoordGrid(x, z, 0))
                }
            }
            moorAt(deps.boats, checkNotNull(spot.data.location))
            player.inv[0] = InvObj(DUCK.asRSCM(RSCMType.OBJ), 1)
            track()
            advanceUntil({ deps.ducks.duckOf(player) != null }, timeoutTicks = 5)
            assertNull(player.inv[0])
            assertTrue(CurrentDuckScript.remainingSeconds(player) > 0)

            advanceUntil({ deps.ducks.isStopped(player) }, timeoutTicks = 300)
            val duck = checkNotNull(deps.ducks.duckOf(player))
            assertEquals(spot.data.route.last(), duck.coords)

            moorAt(deps.boats, checkNotNull(spot.data.location2).translate(0, 4))
            val xp = player.statMap.getXP("stat.sailing")
            player.opNpc1(duck)
            advanceUntil({ Charting.isCharted(player, spot) }, timeoutTicks = 10)
            assertEquals(xp + 125, player.statMap.getXP("stat.sailing"))
            play()
            assertNull(deps.ducks.duckOf(player))
            assertEquals(0, CurrentDuckScript.remainingSeconds(player))
            assertTrue(player.inv.any { it?.id == DUCK.asRSCM(RSCMType.OBJ) })
        }

    @Test
    fun GameTestState.`a duck jumped past a blocked step carries on and never swims back`() =
        runInjectedGameTest(Deps::class, null, SailingScript::class, CurrentDuckScript::class) { deps ->
            val spot = checkNotNull(Charting.spot("current_duck_catherby_bay"))
            val steps = CurrentDuckScript.routeSteps(spot.data.route)
            board(deps.boats)
            for (x in 2790..2845 step 8) {
                for (z in 3315..3425 step 8) {
                    allocZoneCollision(CoordGrid(x, z, 0))
                }
            }
            val blocked = steps[10]
            deps.collision.add(blocked.x, blocked.z, blocked.level, CollisionFlag.LOC)
            moorAt(deps.boats, checkNotNull(spot.data.location))
            player.inv[0] = InvObj(DUCK.asRSCM(RSCMType.OBJ), 1)
            track()
            advanceUntil({ deps.ducks.duckOf(player) != null }, timeoutTicks = 5)

            var furthest = -1
            repeat(300) {
                if (deps.ducks.isStopped(player)) {
                    return@repeat
                }
                advance(1)
                val at = steps.indexOf(checkNotNull(deps.ducks.duckOf(player)).coords)
                if (at >= 0) {
                    assertTrue(at >= furthest) { "the duck went back from step $furthest to $at" }
                    furthest = at
                }
            }
            assertTrue(furthest > 10) { "the duck never got past the blocked step" }
            assertEquals(spot.data.route.last(), checkNotNull(deps.ducks.duckOf(player)).coords)
        }

    private fun GameTestScope.track() {
        val item = checkNotNull(ServerCacheManager.getItem(DUCK.asRSCM(RSCMType.OBJ)))
        val op = item.interfaceOptions.indexOfFirst { it.equals("Track-current", ignoreCase = true) } + 1
        val slot = player.inv.indexOfFirst { it?.id == item.id }
        if (slot < 0) {
            return
        }
        // Clicking an item closes whatever dialogue was left open.
        player.ifClose()
        player.withProtectedAccess {
            when (op) {
                1 -> opHeld1(slot)
                2 -> opHeld2(slot)
                3 -> opHeld3(slot)
                4 -> opHeld4(slot)
                else -> opHeld5(slot)
            }
        }
        advance(4)
    }

    private fun GameTestScope.moorAt(boats: SailingBoats, at: CoordGrid) {
        val boat = checkNotNull(boats.boatOf(player))
        allocZoneCollision(at)
        boats.moor(boat, BoatPlacement(at.x * 128 + 64, at.z * 128 + 64, 0, 0))
        advance(1)
    }

    private fun GameTestScope.board(boats: SailingBoats) {
        boats.sailable = SailableCheck { _, _, level -> level == 0 }
        val port = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))
        for (tile in listOf(port.landing, port.gangplank)) {
            allocZoneCollision(tile)
        }
        val mooring = port.mooring(BoatType.Raft)
        for (dx in -32..32 step 8) {
            for (dz in -32..32 step 8) {
                allocZoneCollision(CoordGrid((mooring.fineX shr 7) + dx, (mooring.fineZ shr 7) + dz, 0))
            }
        }
        player.placeAt(port.landing)
        PlayerBoats.add(player, 1, BoatType.Raft, port)
        player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
        advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
        checkNotNull(boats.boatOf(player))
    }

    /** Clicks through whatever dialogue is open. */
    private fun GameTestScope.play() {
        repeat(20) {
            val coroutine = player.activeCoroutine ?: return
            val modal = CONTINUES.entries.firstOrNull { player.ui.containsModal(it.key) }?.value
            if (coroutine.isAwaiting(ResumePauseButtonInput::class) && modal != null) {
                coroutine.resumeWith(ResumePauseButtonInput(modal, -1))
            }
            advance(1)
        }
        error("The dialogue never ended")
    }

    private companion object {
        const val DUCK = CurrentDuckScript.DUCK
        val CONTINUES =
            mapOf(
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
                "interface.messagebox" to "component.messagebox:continue",
                "interface.objectbox" to "component.objectbox:universe",
            )
    }
}
