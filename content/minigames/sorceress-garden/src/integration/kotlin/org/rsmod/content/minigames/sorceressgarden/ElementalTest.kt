package org.rsmod.content.minigames.sorceressgarden

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcMode
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.table.SorceressGardenRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class ElementalTest {
    @Test
    fun GameTestState.`elementals catch intruders up to three tiles ahead of them`() =
        runElementalTest {
            for (x in 1..3) {
                sneakBeside(x, 0)
                advance()
                assertTrue(player.isDelayed) { "Not caught at $x" }
                assertEquals(POST, elemental.coords)
                assertNotEquals(NpcMode.ApPlayer1, elemental.mode)

                advance(ticks = 2)
                assertTrue(SPOTTED in client.mapOf(MessageGame::message))
                assertEquals(POST.translateX(x), player.coords)
                advance(ticks = 2)
                assertEquals(garden.landing, player.coords)
                advance()
            }
            for ((x, z) in listOf(4 to 0, 1 to 1, 0 to 1, 0 to -1, -1 to 0)) {
                sneakBeside(x, z)
                advance(ticks = 5)
                assertEquals(POST.translate(x, z), player.coords) { "Caught at $x, $z" }
            }
        }

    @Test
    fun GameTestState.`intruders an elemental ran into are chased until it sees them`() =
        runElementalTest {
            sneakBeside(0, 0)
            advance()
            assertEquals(NpcMode.ApPlayer1, elemental.mode)

            player.placeAt(BEHIND_HEDGE)
            advance(ticks = 10)
            assertEquals(BEHIND_HEDGE, player.coords)
            assertEquals(NpcMode.ApPlayer1, elemental.mode)
            assertNotEquals(POST, elemental.coords)

            player.placeAt(POST)
            advance(ticks = 10)
            assertEquals(garden.landing, player.coords)
            assertNotEquals(NpcMode.ApPlayer1, elemental.mode)
        }

    @Test
    fun GameTestState.`a chase ends when the intruder leaves the garden`() =
        runElementalTest(defaultMode = NpcMode.Patrol) {
            sneakBeside(0, 0, post = ON_PATROL)
            advance()
            assertEquals(NpcMode.ApPlayer1, elemental.mode)

            player.placeAt(CENTRAL_GARDEN)
            advance(ticks = 2)
            assertEquals(NpcMode.Patrol, elemental.mode)
            val left = elemental.coords
            advance()
            assertNotEquals(left, elemental.coords)
            advance(ticks = 10)
            assertEquals(CENTRAL_GARDEN, player.coords)
        }

    private lateinit var garden: SorceressGardenRow
    private lateinit var elemental: Npc

    /** Places the player beside an elemental that just took a step to the east. */
    private fun GameTestScope.sneakBeside(x: Int, z: Int, post: CoordGrid = POST) {
        elemental.resetMode()
        elemental.telejump(BEHIND_HEDGE)
        player.placeAt(post.translate(x, z))
        // Players can only be found where they were at the end of a tick.
        advance()
        elemental.telejump(post)
        elemental.lastProcessedCoord = post.translateX(-1)
    }

    private fun GameTestState.runElementalTest(
        defaultMode: NpcMode = NpcMode.None,
        body: GameTestScope.() -> Unit,
    ) =
        runGameTest(ElementalScript::class) {
            garden = SorceressGardenRow.all().first { it.level == 1 }
            val type = checkNotNull(ServerCacheManager.getNpc("npc.100_osman_winter_elemental_1"))
            // A copy loses the patrol.
            val copy = type.copy(defaultMode = defaultMode).apply { patrol = type.patrol }
            elemental = spawnNpc(POST, copy)

            body()
            // All tests share one map, where a leftover elemental would catch the next player.
            npcRepo.del(elemental, Int.MAX_VALUE)
        }

    private companion object {
        val POST = CoordGrid(2891, 5472)
        val BEHIND_HEDGE = POST.translateX(6)
        val ON_PATROL = CoordGrid(2897, 5468)
        val CENTRAL_GARDEN = CoordGrid(2911, 5470)
        const val SPOTTED =
            "You've been spotted by an elemental and teleported out of its garden."
    }
}
