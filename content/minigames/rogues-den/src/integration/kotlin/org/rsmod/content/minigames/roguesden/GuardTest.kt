package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.NpcUEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class GuardTest {
    @Test
    fun GameTestState.`guards walk up to players who come close and punch them`() = runMazeTest {
        player.teleport(GUARD_POST.translateX(-4))
        advance(ticks = 5)
        assertEquals(GUARD_POST, guard.coords)

        player.teleport(GUARD_POST.translate(-3, -1))
        advance()
        assertEquals(GUARD_POST, guard.coords)
        for (steps in 1..3) {
            assertFalse(player.isDelayed)
            advance()
            assertEquals(GUARD_POST.translateX(-steps), guard.coords)
        }
        assertTrue(player.isDelayed)

        advance(ticks = 6)
        finishDialogue()
        assertEquals(RoguesDen.LOBBY, player.coords)
    }

    @Test
    fun GameTestState.`flash powder dazes guards once they finished their steps`() = runMazeTest {
        guard.walk(GUARD_POST.translateX(-3))
        advance()
        player.teleport(GUARD_POST.translate(-1, 1))
        throwPowderAt(guard)
        assertEquals(4, player.inv.count(RoguesDen.FLASH_POWDER))

        advance()
        assertEquals(GUARD_POST.translateX(-1), guard.coords)
        advance(ticks = 9)
        assertEquals(GUARD_POST.translateX(-3), guard.coords)
        advance()
        assertFalse(player.isDelayed)
        advance()
        assertTrue(player.isDelayed)
    }

    private lateinit var guard: Npc

    private fun GameTestScope.throwPowderAt(npc: Npc) {
        val powder = ServerCacheManager.getItemOrDefault(RoguesDen.FLASH_POWDER)
        player.withProtectedAccess {
            check(eventBus.publish(this, NpcUEvents.Ap(npc, 0, powder, npc.type)))
        }
    }

    private fun GameTestState.runMazeTest(body: GameTestScope.() -> Unit) =
        runGameTest(MazeScript::class, GuardScript::class) {
            allocZoneCollision(RoguesDen.LOBBY)
            allocZoneCollision(GUARD_POST)
            player.setBaseLevel(THIEVING, 80)
            player.setBaseLevel(AGILITY, 80)
            player.inv.set(0, InvObj(RoguesDen.FLASH_POWDER, 5))
            val type = ServerCacheManager.getNpcOrDefault("npc.roguesden_guard2")
            guard = spawnNpc(GUARD_POST, type.copy(wanderRange = 0))
            body()
        }

    private companion object {
        val GUARD_POST = CoordGrid(3012, 5064, 1)
    }
}
