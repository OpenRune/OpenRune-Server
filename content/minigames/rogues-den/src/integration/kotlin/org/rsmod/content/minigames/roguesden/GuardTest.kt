package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.NpcUEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class GuardTest {
    @Test
    fun GameTestState.`guards throw out players who come close`() = runMazeTest {
        player.teleport(GUARD_POST.translateX(-3))
        advance(ticks = 5)
        assertEquals(GUARD_POST.translateX(-3), player.coords)
        assertFalse(player.isDelayed)

        player.teleport(GUARD_POST.translateX(-2))
        advance(ticks = 8)
        finishDialogue()
        assertEquals(RoguesDen.LOBBY, player.coords)
    }

    @Test
    fun GameTestState.`flash powder gets players past a guard for a while`() = runMazeTest {
        player.teleport(GUARD_POST.translateX(-3))
        advance()
        throwPowderAt(guard)
        assertEquals(4, player.inv.count(RoguesDen.FLASH_POWDER))

        advance()
        player.teleport(GUARD_POST.translateX(-1))
        advance(ticks = 6)
        assertEquals(GUARD_POST.translateX(-1), player.coords)
        assertFalse(player.isDelayed)

        advance(ticks = 12)
        finishDialogue()
        assertEquals(RoguesDen.LOBBY, player.coords)
    }

    @Test
    fun GameTestState.`flash powder only reaches three tiles`() = runMazeTest {
        player.teleport(GUARD_POST.translateX(-4))
        advance()
        throwPowderAt(guard)
        assertEquals(5, player.inv.count(RoguesDen.FLASH_POWDER))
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
            for (dx in -8..8 step 8) allocZoneCollision(GUARD_POST.translateX(dx))
            player.setBaseLevel(THIEVING, 80)
            player.setBaseLevel(AGILITY, 80)
            player.inv[0] = InvObj(RoguesDen.FLASH_POWDER, 5)
            val type = ServerCacheManager.getNpcOrDefault("npc.roguesden_guard2")
            guard = spawnNpc(GUARD_POST, type.copy(wanderRange = 0))
            body()
        }

    private companion object {
        val GUARD_POST = CoordGrid(3019, 5060, 1)
    }
}
