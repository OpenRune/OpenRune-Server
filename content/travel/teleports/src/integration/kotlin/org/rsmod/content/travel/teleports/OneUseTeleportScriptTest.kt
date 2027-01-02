package org.rsmod.content.travel.teleports

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class OneUseTeleportScriptTest {
    @Test
    fun GameTestState.`a basalt is used up once, and never by staying in place`() =
        runInjectedGameTest(OneUseTeleportScript::class, null, OneUseTeleportScript::class) {
            script ->
            allocZoneCollision(START)
            allocZoneCollision(WEISS)
            player.teleport(START)
            player.clearInv()
            player.inv[1] = InvObj(BASALT, 3)

            repeat(2) {
                with(script) {
                    player.withProtectedAccess { useBasalt(BASALT, slot = 1, WEISS, FLAMES) }
                }
                advance(ticks = 6)
                assertEquals(WEISS, player.coords)
                assertEquals(2, player.inv.count(BASALT))
            }
        }

    private companion object {
        const val BASALT = "obj.weiss_teleport_basalt"
        const val FLAMES = "spotanim.my2arm_flame_teleport_weiss"
        val START = CoordGrid(0, 50, 50, 10, 10)
        val WEISS = CoordGrid(2846, 3940, 0)
    }
}
