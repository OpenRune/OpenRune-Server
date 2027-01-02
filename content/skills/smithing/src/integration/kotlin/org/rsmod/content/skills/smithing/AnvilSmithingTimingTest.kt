package org.rsmod.content.skills.smithing

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.skills.crafting.interfaces.setMakeQuantity
import org.rsmod.content.skills.smithing.util.SmithingData
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class AnvilSmithingTimingTest {
    @Test
    fun GameTestState.`bare anvil receipts are five ticks apart`() = assertCadence(null, 5)

    @Test
    fun GameTestState.`full regular uniform receipts are four ticks apart`() =
        assertCadence("obj.smithing_uniform_gloves", 4)

    @Test
    fun GameTestState.`full iced uniform receipts are four ticks apart`() =
        assertCadence("obj.smithing_uniform_gloves_ice", 4)

    private fun GameTestState.assertCadence(gloves: String?, interval: Int) =
        runInjectedGameTest(XpModifiers::class, SmithingModule(), AnvilSmithingScript::class) {
            player.clearAllInvs()
            player.inv.set(0, InvObj("obj.hammer", 1))
            repeat(4) { player.inv.set(it + 1, InvObj("obj.bronze_bar", 1))}
            if (gloves != null) {
                player.worn.set(4, InvObj("obj.smithing_uniform_torso", 1))
                player.worn.set(7, InvObj("obj.smithing_uniform_legs", 1))
                player.worn.set(9, InvObj(gloves, 1))
                player.worn.set(10, InvObj("obj.smithing_uniform_boots", 1))
            }
            val bar = checkNotNull(SmithingData.barsByOutput["obj.bronze_bar"])
            player.setVarBit(SmithingData.SMITHING_BAR_TYPE_VARBIT, checkNotNull(SmithingData.barIndexFor(bar)))
            player.withProtectedAccess { setMakeQuantity(4) }
            player.ifOpenMain(SmithingData.SMITHING_INTERFACE)
            val xp = player.statMap.getFineXP("stat.smithing")
            player.ifButton(ServerCacheManager.fromComponent("component.smithing:dagger"))

            val receipts = mutableListOf<Int>()
            repeat(25) { tick ->
                advance()
                val count = player.inv.count("obj.bronze_dagger")
                if (count != receipts.size) {
                    assertEquals(receipts.size + 1, count)
                    assertEquals(4 - count, player.inv.count("obj.bronze_bar"))
                    assertEquals(xp + count * 125, player.statMap.getFineXP("stat.smithing"))
                    receipts += tick
                }
            }
            assertEquals(4, receipts.size)
            assertEquals(listOf(interval, interval, interval), receipts.zipWithNext { a, b -> b - a })
            assertEquals(1, player.inv.count("obj.hammer"))
        }
}
