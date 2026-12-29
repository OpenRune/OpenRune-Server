package org.rsmod.content.minigames.sorceressgarden

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcMode
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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
            for ((x, z) in listOf(0 to 0, 1 to 0, 3 to 0)) {
                sneakBeside(x, z)
                assertTrue(isSpotted(ticks = 5)) { "Not spotted at $x, $z" }
                assertEquals(garden.landing, player.coords) { "Not caught at $x, $z" }
            }
            for ((x, z) in listOf(4 to 0, 1 to 1, 0 to 1, 0 to -1, -1 to 0)) {
                sneakBeside(x, z)
                assertFalse(isSpotted(ticks = 5)) { "Spotted at $x, $z" }
                assertEquals(POST.translate(x, z), player.coords) { "Caught at $x, $z" }
            }
        }

    @Test
    fun GameTestState.`intruders who got behind a hedge are chased until they are seen again`() =
        runElementalTest {
            sneakBeside(2, 0)
            advance(ticks = 2)
            player.placeAt(BEHIND_HEDGE)
            assertTrue(isSpotted(ticks = 10))
            assertEquals(BEHIND_HEDGE, player.coords)
            assertEquals(NpcMode.ApPlayer1, elemental.mode)
            assertEquals(POST.translateX(4), elemental.coords)

            player.placeAt(POST)
            advance(ticks = 5)
            assertEquals(garden.landing, player.coords)
            assertNotEquals(NpcMode.ApPlayer1, elemental.mode)
        }

    private lateinit var garden: SorceressGardenRow
    private lateinit var elemental: Npc

    /** Places the player beside an elemental that just took a step to the east. */
    private fun GameTestScope.sneakBeside(x: Int, z: Int) {
        elemental.resetMode()
        elemental.telejump(POST)
        elemental.lastProcessedCoord = POST.translateX(-1)
        player.placeAt(POST.translate(x, z))
    }

    private fun GameTestScope.isSpotted(ticks: Int): Boolean =
        List(ticks) {
                advance()
                SPOTTED in client.mapOf(MessageGame::message)
            }
            .any { it }

    private fun GameTestState.runElementalTest(body: GameTestScope.() -> Unit) =
        runGameTest(ElementalScript::class) {
            garden = SorceressGardenRow.all().first { it.level == 1 }
            val type = checkNotNull(ServerCacheManager.getNpc("npc.100_osman_winter_elemental_1"))
            elemental = spawnNpc(POST, type.copy(defaultMode = NpcMode.None))

            body()
            // All tests share one map, where a leftover elemental would catch the next player.
            npcRepo.del(elemental, Int.MAX_VALUE)
        }

    private companion object {
        val POST = CoordGrid(2891, 5472)
        val BEHIND_HEDGE = POST.translateX(6)
        const val SPOTTED =
            "You've been spotted by an elemental and teleported out of its garden."
    }
}
