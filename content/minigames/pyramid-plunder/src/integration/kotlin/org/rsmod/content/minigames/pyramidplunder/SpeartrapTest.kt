package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.hit.plugin.PlayerHitScript
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class SpeartrapTest {
    @Test
    fun GameTestState.`disarming the trap leads through its invisible wall`() = runTrapTest { trap ->
        val xp = player.statMap.getXP(THIEVING)

        random.next = SUCCESS
        player.opLoc1(trap)
        advance(ticks = 10)

        assertEquals(BEHIND, player.coords)
        assertFalse(player.speartrapArmed)
        assertEquals(xp + 10, player.statMap.getXP(THIEVING))
    }

    @Test
    fun GameTestState.`failing to disarm the trap hurts and leaves the player in front of it`() =
        runTrapTest { trap ->
            random.next = FAILURE
            random.next = 2
            player.opLoc1(trap)
            advance(ticks = 10)

            assertEquals(IN_FRONT, player.coords)
            assertTrue(player.speartrapArmed)
            assertEquals(97, player.statMap.getCurrentLevel("stat.hitpoints").toInt())
        }

    private fun GameTestState.runTrapTest(body: GameTestScope.(BoundLocInfo) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            null,
            PlunderRunScript::class,
            SpeartrapScript::class,
            PlayerHitScript::class,
        ) { deps ->
            for (stat in listOf(THIEVING, "stat.hitpoints")) {
                player.setBaseLevel(stat, 99)
                player.setCurrentLevel(stat, 99)
            }
            allocZoneCollision(PlunderRooms.first.entry)
            allocZoneCollision(BEHIND)
            for (x in WALLED_LANES) {
                placeMapLoc(
                    CoordGrid(x, WALL_Z),
                    "loc.inviswall",
                    LocShape.WallStraight,
                    LocAngle.South,
                )
            }
            repeat(PlunderRooms.count) { random.next = 0 }
            player.withProtectedAccess { with(deps.runs) { start() } }
            advance()
            player.teleport(IN_FRONT)
            advance()
            body(placeMapLoc(CoordGrid(1926, WALL_Z), "loc.ntk_speartrap_inmotion"))
        }

    class Deps @Inject constructor(val runs: PlunderRuns)

    private companion object {
        const val SUCCESS = 0
        const val FAILURE = 255
        const val WALL_Z = 4473
        val WALLED_LANES = 1926..1929
        val IN_FRONT = CoordGrid(1927, 4474)
        val BEHIND = CoordGrid(1927, 4471)
    }
}
