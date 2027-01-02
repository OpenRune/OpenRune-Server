package org.rsmod.content.interfaces.equipment.prices

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class GuidePriceHeadTest {
    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `a fresh ensouled head comes back from the price checker as the tradeable head`(
        all: Boolean,
        state: GameTestState,
    ) =
        state.runGameTest(GuidePriceScript::class) {
            player.inv.set(0, InvObj("obj.arceuus_corpse_bear_initial"))
            player.inv.set(1, InvObj("obj.coins", 5))
            player.ifOpenOverlay("interface.wornitems", "component.toplevel_osrs_stretch:side4")
            player.ifButton(ServerCacheManager.fromComponent("component.wornitems:pricechecker"))
            advance()

            if (all) {
                player.ifButton(ServerCacheManager.fromComponent("component.ge_pricechecker:all"))
            } else {
                val side = ServerCacheManager.fromComponent("component.ge_pricechecker_side:items")
                player.ifButton(side, comsub = 0)
            }
            advance()
            val checker = checkNotNull(player.invMap["inv.tradeoffer"])
            assertEquals(1, checker.count("obj.arceuus_corpse_bear"))
            assertEquals(0, player.inv.count("obj.arceuus_corpse_bear_initial"))

            player.ifClose()
            advance()

            assertTrue(checker.isEmpty())
            assertEquals(1, player.inv.count("obj.arceuus_corpse_bear"))
            assertEquals(5, player.inv.count("obj.coins"))
            assertEquals(2, player.inv.occupiedSpace())
        }
}
