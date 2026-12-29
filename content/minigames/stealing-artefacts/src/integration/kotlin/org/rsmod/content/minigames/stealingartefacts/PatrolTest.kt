package org.rsmod.content.minigames.stealingartefacts

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class PatrolTest {
    @Test
    fun GameTestState.`patrols catch smugglers up to three tiles ahead of them`() = runPatrolTest {
        val guard = spawnStanding()
        for ((x, z) in listOf(0 to 0, -1 to 0, -3 to 0, -3 to -2, -2 to 1)) {
            smuggleBeside(guard, x, z)
            advance()
            assertTrue(player.isSmuggling)
            advance(ticks = 2)
            assertFalse(player.isSmuggling) { "Not caught at $x, $z" }
            assertFalse(player.hasArtefact)
            assertTrue(player.coords.chebyshevDistance(POST) > 20)
        }
        for ((x, z) in listOf(-4 to 0, -2 to -2, 0 to 1, 1 to -1, 2 to 0)) {
            smuggleBeside(guard, x, z)
            advance(ticks = 4)
            assertTrue(player.isSmuggling) { "Caught at $x, $z" }
        }
    }

    @Test
    fun GameTestState.`patrols ignore players without an artefact`() = runPatrolTest {
        val guard = spawnStanding()
        smuggleBeside(guard, -1, 0)
        player.artefactTask = 1
        advance(ticks = 4)
        assertEquals(Direction.West, guard.facingDirection)
        assertEquals(POST.translateX(-1), player.coords)
    }

    @Test
    fun GameTestState.`patrols keep the pace of the live recordings`() = runPatrolTest {
        val guard = spawnGuard(POST, type("npc.piscarilius_patrolman_nw_2"))
        val turn = POST.translateX(3)
        advanceUntil({ guard.coords == turn })
        for (next in listOf(POST, turn, POST)) {
            advance(ticks = 4)
            val stop = guard.coords
            advance()
            assertEquals(1, guard.coords.chebyshevDistance(stop))
            advance(ticks = 2)
            assertEquals(next, guard.coords)
        }
    }

    @Test
    fun GameTestState.`patrols walk on once a smuggler got out of sight`() = runPatrolTest {
        val guard = spawnGuard(POST, type("npc.piscarilius_patrolman_nw_2"))
        advance(ticks = 2)
        player.placeAt(POST.translateZ(-2))
        guard.facingDirection = Direction.South
        advance(ticks = 2)
        assertEquals(NpcMode.PlayerFace, guard.mode)

        player.placeAt(POST.translateZ(-5))
        advance(ticks = 10)
        assertTrue(player.isSmuggling)
        assertEquals(NpcMode.Patrol, guard.mode)
        assertTrue(guard.coords.x > POST.x)
    }

    @Test
    fun GameTestState.`lured bridge guards look after a player until they change floors`() =
        runPatrolTest {
            val guard = spawnGuard(EAST_BRIDGE, type("npc.piscarilius_patrolman_idle"))
            advance()
            assertEquals(Direction.West, guard.facingDirection)

            player.placeAt(EAST_BRIDGE)
            advance(ticks = 2)
            player.placeAt(EAST_BRIDGE.translateZ(-9))
            advance(ticks = 3)
            assertTrue(player.isSmuggling)
            assertEquals(Direction.South, guard.facingDirection)

            player.placeAt(player.coords.translateLevel(1))
            advance(ticks = 2)
            player.placeAt(EAST_BRIDGE.translate(-3, 2))
            advance(ticks = 3)
            player.placeAt(EAST_BRIDGE.translate(2, 2))
            advance(ticks = 3)
            assertTrue(player.isSmuggling)
            assertEquals(Direction.South, guard.facingDirection)

            player.placeAt(EAST_BRIDGE.translateZ(1))
            advance(ticks = 5)
            assertFalse(player.isSmuggling)
            assertEquals(Direction.North, guard.facingDirection)
        }

    private val guards = mutableListOf<Npc>()

    private fun type(name: String) = checkNotNull(ServerCacheManager.getNpc(name))

    private fun GameTestScope.spawnGuard(coords: CoordGrid, type: NpcServerType): Npc =
        spawnNpc(coords, type).also { guards += it }

    private fun GameTestScope.spawnStanding(): Npc =
        spawnGuard(POST, type("npc.piscarilius_patrolman_nw_2").copy(defaultMode = NpcMode.None))

    private fun GameTestScope.smuggleBeside(guard: Npc, x: Int, z: Int) {
        guard.resetMode()
        guard.facingDirection = Direction.West
        player.placeAt(POST.translate(x, z))
        player.inv[0] = InvObj("obj.piscarilius_stolen_ring")
        player.artefactTask = ArtefactTask.DELIVER
    }

    private fun GameTestState.runPatrolTest(body: GameTestScope.() -> Unit) =
        runGameTest(PatrolScript::class) {
            for (x in 1744..1784 step 8) {
                for (z in 3728..3760 step 8) allocZoneCollision(CoordGrid(x, z))
            }
            allocZoneCollision(CoordGrid(1808, 3732))
            player.clearAllInvs()
            player.inv[0] = InvObj("obj.piscarilius_stolen_ring")
            player.artefactTask = ArtefactTask.DELIVER

            body()
            // All tests share one collision map, where leftover guards would block the others.
            for (guard in guards) npcRepo.del(guard, Int.MAX_VALUE)
        }

    private companion object {
        val POST = CoordGrid(1759, 3755)
        val EAST_BRIDGE = CoordGrid(1777, 3746)
    }
}
