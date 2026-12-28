package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.interfaces.IfSetText
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope

@Execution(ExecutionMode.SAME_THREAD)
class MuralTest {
    @Test
    fun GameTestState.`the mural counts the golden chests opened in every room`() =
        runMuralTest { deps ->
            repeat(2) { openFirstChest(deps) }
            player.recordChestOpened(room = 8)

            val lines = readMural()

            assertEquals("Room 1 : 2 chests opened.", lines[2])
            assertEquals("Room 2 : 0 chests opened.", lines[3])
            assertEquals("Room 8 : 1 chest opened.", lines[9])
        }

    @Test
    fun GameTestState.`the mural says so when no chest has been opened`() = runMuralTest {
        val lines = readMural()

        assertEquals(
            "Historical records of ${player.displayName}'s golden chest pillaging:",
            lines[0],
        )
        assertEquals("At the time of writing, no pillaging has taken place here.", lines[2])
        assertEquals(List(7) { "" }, lines.drop(3))
    }

    private fun GameTestScope.openFirstChest(deps: Deps) {
        repeat(PlunderRooms.count) { random.next = 0 }
        player.withProtectedAccess { with(deps.runs) { start() } }
        advance()
        random.next = SUCCESS
        random.then = NO_ROLL
        random.then = NO_ROLL
        random.then = 0
        player.opLoc1(placeMapLoc(PlunderRooms.first.entry.translate(-1, 0), CHEST))
        advance(ticks = 4)
        assertTrue(player.chestLooted)
        player.withProtectedAccess { with(deps.runs) { leave() } }
        advance(ticks = 3)
        assertFalse(player.isPlundering)
    }

    private fun GameTestScope.readMural(): List<String> {
        player.opLoc1(placeMapLoc(player.coords.translate(-1, 0), "loc.ntk_tomb_wall_scoreboard"))
        advance()
        assertModalOpen("interface.ntk_scores")
        return client.mapOf(IfSetText::text)
    }

    private fun GameTestState.runMuralTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            null,
            PlunderRunScript::class,
            GoldenChestScript::class,
            MuralScript::class,
        ) { deps ->
            player.clearAllInvs()
            player.observerUUID = 1
            player.setBaseLevel(THIEVING, 99)
            player.setCurrentLevel(THIEVING, 99)
            allocZoneCollision(PlunderRooms.first.entry)
            allocZoneCollision(PlunderRooms.OUTSIDE)
            body(deps)
        }

    class Deps @Inject constructor(val runs: PlunderRuns)

    private companion object {
        const val CHEST = "loc.ntk_golden_chest_multi"
        const val SUCCESS = 0
        const val NO_ROLL = 1
    }
}
