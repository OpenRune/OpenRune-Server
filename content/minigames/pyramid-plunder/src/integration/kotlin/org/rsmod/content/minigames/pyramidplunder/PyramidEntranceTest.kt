package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class PyramidEntranceTest {
    @Test
    fun GameTestState.`the guardian's door stays open until the player leaves`() =
        runEntranceTest { deps ->
            val guarded = deps.doors.pyramidDoor()
            val xp = player.statMap.getXP(THIEVING)

            random.next = SUCCESS
            search(guarded)
            advance(ticks = 3)
            assertEquals(START, player.coords)

            advance()
            assertEquals(GUARDIAN_CHAMBER, player.coords)
            assertEquals(xp + 20, player.statMap.getXP(THIEVING))
            assertEquals(PYRAMID_DOOR_OPEN, player.vars[DOOR_VARBITS[guarded]])
            assertTrue(
                client.anyOf<MessageGame> {
                    it.message == "You find a door! You open it successfully."
                }
            )

            player.opLoc1(placeMapLoc(player.coords.translate(-1, 0), "loc.ntk_antechamber_exit"))
            advance(ticks = 2)
            assertEquals(PlunderRooms.OUTSIDE, player.coords)
            assertEquals(PYRAMID_DOOR_CLOSED, player.vars[DOOR_VARBITS[guarded]])
        }

    @Test
    fun GameTestState.`a failed search gets the player punched away from the door`() =
        runEntranceTest { deps ->
            val guarded = deps.doors.pyramidDoor()

            player.setBaseLevel(HITPOINTS, 99)
            player.setCurrentLevel(HITPOINTS, 99)

            random.next = FAILURE
            random.then = PUNCH_DAMAGE
            search(guarded)
            advance(ticks = 5)
            assertEquals(START, player.coords)
            assertEquals(PYRAMID_DOOR_PUNCHING, player.vars[DOOR_VARBITS[guarded]])

            advance()
            assertEquals(2, player.coords.chebyshevDistance(START))
            advance(ticks = 5)
            assertEquals(PYRAMID_DOOR_CLOSED, player.vars[DOOR_VARBITS[guarded]])
            assertEquals(97, player.statMap.getCurrentLevel(HITPOINTS).toInt())
        }

    private fun GameTestScope.search(door: Int) {
        player.opLoc1(placeMapLoc(START.translate(-1, 0), DOORS[door]))
    }

    private fun GameTestState.runEntranceTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(Deps::class, null, PyramidEntranceScript::class) { deps ->
            player.setBaseLevel(THIEVING, 99)
            player.setCurrentLevel(THIEVING, 99)
            for (coords in listOf(START, GUARDIAN_CHAMBER, PlunderRooms.OUTSIDE)) {
                allocZoneCollision(coords)
            }
            player.teleport(START)
            advance(ticks = 2)
            body(deps)
        }

    class Deps @Inject constructor(val doors: PlunderDoors)

    private companion object {
        const val HITPOINTS = "stat.hitpoints"
        const val SUCCESS = 0
        const val FAILURE = 255
        const val PUNCH_DAMAGE = 2
        val START = CoordGrid(3289, 2804)
        val GUARDIAN_CHAMBER = CoordGrid(1934, 4420, 3)

        val DOORS =
            listOf(
                "loc.ntk_pyramid_door_north_multi",
                "loc.ntk_pyramid_door_east_multi",
                "loc.ntk_pyramid_door_south_multi",
                "loc.ntk_pyramid_door_west_multi",
            )

        val DOOR_VARBITS =
            listOf(
                "varbit.ntk_outside_door1_state",
                "varbit.ntk_outside_door2_state",
                "varbit.ntk_outside_door3_state",
                "varbit.ntk_outside_door4_state",
            )
    }
}
