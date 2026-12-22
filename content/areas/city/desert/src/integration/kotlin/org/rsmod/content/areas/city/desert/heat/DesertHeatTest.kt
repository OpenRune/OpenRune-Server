package org.rsmod.content.areas.city.desert.heat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.hit.plugin.PlayerHitScript
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class DesertHeatTest {
    @Test
    fun GameTestState.`clothing and armour change how often the heat strikes`() =
        runInjectedGameTest(DesertHeat::class, null) { heat ->
            fun intervalOf(vararg objs: String): Int {
                player.worn.fillNulls()
                objs.forEachIndexed { slot, obj -> player.worn[slot] = InvObj(obj) }
                return heat.interval(player.worn)
            }
            assertEquals(150, intervalOf())
            assertEquals(200, intervalOf("obj.desert_shirt", "obj.desert_robe", "obj.desert_boots"))
            assertEquals(110, intervalOf("obj.rune_platebody"))
        }

    @Test
    fun GameTestState.`each strike dries a bucket and takes one sip`() =
        runGameTest(DesertHeat::class, PlayerHitScript::class) {
            carry(listOf(InvObj("obj.bucket_water"), InvObj("obj.water_skin1")))
            strike()
            assertEquals(
                listOf(InvObj("obj.bucket_empty"), InvObj("obj.water_skin0")),
                carried(),
            )
            val health = player.hitpoints
            strike()
            advance(2)
            assertTrue(player.hitpoints < health)
            assertEquals(
                listOf(InvObj("obj.bucket_empty"), InvObj("obj.water_skin0")),
                carried(),
            )
        }

    private fun GameTestScope.strike() {
        player.timer("timer.desert_heat", 1)
        advance(2)
    }

    private fun GameTestScope.carry(objs: List<InvObj?>) {
        player.clearInv()
        objs.forEachIndexed { slot, obj -> player.inv[slot] = obj }
    }

    private fun GameTestScope.carried(): List<InvObj?> =
        player.inv.objs.toList().dropLastWhile { it == null }
}
