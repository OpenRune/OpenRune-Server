package org.rsmod.content.minigames.roguesden

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class MazeSafeTest {
    @Test
    fun GameTestState.`a skilled thief finds something and is taken back`() = runSafeTest { deps ->
        random.next = LEVEL
        crackSafe()
        assertFoundReward()
        assertEquals(LEVEL, player.statMap.getCurrentLevel(THIEVING).toInt())
        assertTrue(deps.locRepo.findLoc(SAFE, "loc.roguesden_walldecor_safe_open"))
        assertBackInLobby()
    }

    @Test
    fun GameTestState.`the loot tracker lists a safe once`() = runSafeTest {
        random.next = LEVEL
        crackSafe()
        assertEquals(1, trackerScripts("script7197"))
        assertEquals(1, trackerScripts("script7198"))
        assertEquals(0, trackerScripts("script7193"))
        assertEquals(0, trackerScripts("script7194"))
    }

    @Test
    fun GameTestState.`slipping only hurts a little half of the time`() = runSafeTest {
        random.next = LEVEL + 1
        random.next = NO_TRAP
        crackSafe()
        assertFoundReward()
        assertEquals(LEVEL - 1, player.statMap.getCurrentLevel(THIEVING).toInt())
        assertBackInLobby()
    }

    @Test
    fun GameTestState.`the trap of a safe leaves nothing but spikes`() = runSafeTest { deps ->
        random.next = LEVEL + 1
        random.next = TRAP
        crackSafe()
        assertMessageSent("You slip and trigger a trap!")
        assertTrue(deps.locRepo.findLoc(SAFE, "loc.roguesden_trap_floor_spikes"))
        assertFalse(deps.locRepo.findLoc(SAFE, "loc.roguesden_walldecor_safe_open"))
        assertBackInLobby()
        assertTrue(player.inv.isEmpty())
    }

    private fun GameTestScope.crackSafe() {
        val safe =
            placeMapLoc(
                SAFE,
                "loc.roguesden_walldecor_mazesafe",
                LocShape.WallDecorStraightNoOffset,
                LocAngle.West,
            )
        player.opLoc1(safe)
        advance(ticks = 4)
    }

    private fun GameTestScope.trackerScripts(name: String): Int {
        val id = "clientscript.[clientscript,$name]".asRSCM(RSCMType.CLIENTSCRIPT)
        return client.mapOf(RunClientScript::id).count { it == id }
    }

    /** Drop tables roll on their own, so it can be either of the two. */
    private fun GameTestScope.assertFoundReward() {
        assertEquals(1, player.inv.occupiedSpace())
        if ("obj.roguesden_kit" in player.inv) {
            assertMessageSent("You find a handy Rogue kit.")
        } else {
            assertEquals(1, player.inv.count("obj.roguesden_crate"))
            assertMessageSent("You find a crate of equipment.")
        }
    }

    private fun GameTestScope.assertBackInLobby() {
        advance(ticks = 6)
        finishDialogue()
        assertEquals(RoguesDen.LOBBY, player.coords)
    }

    private fun GameTestState.runSafeTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            LootModule,
            MazeScript::class,
            MazeSafeScript::class,
        ) { deps ->
            allocZoneCollision(RoguesDen.LOBBY)
            allocZoneCollision(SAFE)
            for (stat in listOf(THIEVING, AGILITY)) {
                player.setBaseLevel(stat, LEVEL)
                player.setCurrentLevel(stat, LEVEL)
            }
            player.clearAllInvs()
            player.teleport(SAFE)
            advance(ticks = 2)
            body(deps)
        }

    class Deps @Inject constructor(val locRepo: LocRepository)

    private companion object {
        const val LEVEL = 80
        const val TRAP = 0
        const val NO_TRAP = 1
        val SAFE = CoordGrid(3018, 5047, 1)
    }
}
