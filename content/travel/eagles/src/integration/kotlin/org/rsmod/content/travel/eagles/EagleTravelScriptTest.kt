package org.rsmod.content.travel.eagles

import dev.openrune.ServerCacheManager
import dev.openrune.util.BlockWalk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class EagleTravelScriptTest {
    @Test
    fun GameTestState.`each eagle flies out from the peak and back again and leaves the rope`() {
        for ((eagle, eyrie) in ROUTES) {
            runGameTest(EagleTravelScript::class) {
                allocZoneCollision(PEAK)
                allocZoneCollision(eyrie)
                player.clearInv()
                player.inv[0] = InvObj(ROPE)
                fly(eagle, from = PEAK)
                assertEquals(eyrie, player.coords)
                fly(eagle, from = eyrie)
                assertEquals(PEAK, player.coords)
                assertEquals(InvObj(ROPE), player.inv[0])
            }
        }
    }

    @Test
    fun GameTestState.`an eagle goes nowhere without a rope`() =
        runGameTest(EagleTravelScript::class) {
            allocZoneCollision(PEAK)
            player.clearInv()
            fly("npc.eaglepeak_eagle_topolar", from = PEAK)
            assertEquals(PEAK, player.coords)
        }

    @Test
    fun GameTestState.`the desert boulder blocks players`() =
        runGameTest(EagleTravelScript::class) {
            val boulder = ServerCacheManager.getNpc("npc.eaglepeak_desert_boulder")
            assertEquals(BlockWalk.All, checkNotNull(boulder).blockWalk)
        }

    private fun GameTestScope.fly(eagle: String, from: CoordGrid) {
        player.teleport(from)
        val type = checkNotNull(ServerCacheManager.getNpc(eagle))
        val npc = spawnNpc(from.translateX(1), type)
        player.opNpc1(npc)
        advance(ticks = 20)
    }

    private companion object {
        const val ROPE = "obj.rope"
        val PEAK = CoordGrid(2026, 4958, 3)
        val ROUTES =
            listOf(
                "npc.eaglepeak_eagle_topolar" to CoordGrid(2725, 10204, 0),
                "npc.eaglepeak_eagle_todesert" to CoordGrid(3425, 9567, 0),
                "npc.eaglepeak_eagle_tojungle" to CoordGrid(2520, 9319, 0),
            )
    }
}
