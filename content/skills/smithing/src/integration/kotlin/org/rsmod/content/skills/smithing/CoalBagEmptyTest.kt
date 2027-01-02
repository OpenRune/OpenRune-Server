package org.rsmod.content.skills.smithing

import dev.openrune.ServerCacheManager
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.inv.HeldOpScript
import org.rsmod.api.inv.InvOpenScript
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.smithing.coalbag.CoalBag
import org.rsmod.content.skills.smithing.coalbag.CoalBagScript
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class CoalBagEmptyTest {
    @Test
    fun GameTestState.`empty bag moves nothing`() =
        runCoalBagTest {
            seed(stored = 0)
            empty()
            assertCounts(inv = 0, stored = 0)
            assertMessageSent("The coal bag is empty.")
        }

    @Test
    fun GameTestState.`full transfer empties the bag without duplicating coal on repeat`() =
        runCoalBagTest {
            seed(stored = 27)
            empty()
            assertCounts(inv = 27, stored = 0)
            assertMessageSent("The coal bag is now empty.")

            empty()
            assertCounts(inv = 27, stored = 0)
            assertMessageSent("The coal bag is empty.")
        }

    @Test
    fun GameTestState.`partial transfer reports one remaining piece`() =
        runCoalBagTest {
            seed(stored = 27, filler = 1)
            empty()
            assertCounts(inv = 26, stored = 1)
            assertMessageSent("The coal bag still contains one piece of coal.")
        }

    @Test
    fun GameTestState.`full inventory keeps every piece in the bag`() =
        runCoalBagTest {
            seed(stored = 27, filler = 27)
            empty()
            assertCounts(inv = 0, stored = 27)
            assertMessageSent("You don't have any free space in your inventory.")
        }

    private fun GameTestState.runCoalBagTest(test: GameTestScope.() -> Unit) =
        runGameTest(InvOpenScript::class, HeldOpScript::class, CoalBagScript::class) {
            player.ifOpenOverlay("interface.inventory", "component.toplevel_osrs_stretch:side3")
            test()
        }

    private fun GameTestScope.seed(stored: Int, filler: Int = 0) {
        player.clearAllInvs()
        player.inv.set(0, InvObj("obj.coal_bag", 1))
        repeat(filler) { player.inv.set(it + 1, InvObj("obj.pot_empty", 1))}
        player.setVarBit("varbit.coal_bag_storage_count", stored)
    }

    private fun GameTestScope.empty() {
        val bag = checkNotNull(player.inv[0])
        val items = ServerCacheManager.fromComponent("component.inventory:items")
        player.ifButton(items, comsub = 0, op = IfButtonOp.Op6, obj = bag.id)
        advance()
    }

    private fun GameTestScope.assertCounts(inv: Int, stored: Int) {
        assertEquals(inv, player.inv.physicalCount("obj.coal"))
        assertEquals(stored, CoalBag.storedAmount(player))
    }
}
