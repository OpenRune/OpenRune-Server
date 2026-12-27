package org.rsmod.content.areas.city.lumbridge.npcs

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
class MistagOreSaleTest {
    @Test
    fun GameTestState.`a full pack of ore turns into coins and leaves everything else`() =
        runInjectedGameTest(ObjRepository::class) { objRepo ->
            prepareInventory("obj.iron_ore", "obj.silver_ore", "obj.iron_ore", "obj.cert_iron_ore")
            fillWithBeer(from = 4)

            var sold = false
            player.withProtectedAccess { sold = sellOreToMistag(objRepo, iron = 2, silver = 1) }

            assertTrue(sold)
            assertEquals(87, player.inv.count("obj.coins"))
            assertEquals(0, player.inv.count("obj.iron_ore"))
            assertEquals(0, player.inv.count("obj.silver_ore"))
            assertEquals(1, player.inv.count("obj.cert_iron_ore"))
            assertEquals(24, player.inv.count("obj.beer"))
        }

    @Test
    fun GameTestState.`ore that is gone by the time it is sold pays nothing`() =
        runInjectedGameTest(ObjRepository::class) { objRepo ->
            prepareInventory("obj.iron_ore")

            var sold = true
            player.withProtectedAccess { sold = sellOreToMistag(objRepo, iron = 1, silver = 1) }

            assertFalse(sold)
            assertEquals(1, player.inv.count("obj.iron_ore"))
            assertEquals(0, player.inv.count("obj.coins"))
        }

    @Test
    fun GameTestState.`coins that do not fit on the stack land on the ground`() =
        runInjectedGameTest(ObjRepository::class) { objRepo ->
            player.observerUUID = 1
            prepareInventory("obj.silver_ore")
            player.inv[1] = InvObj("obj.coins".asRSCM(RSCMType.OBJ), Int.MAX_VALUE)

            player.withProtectedAccess { sellOreToMistag(objRepo, iron = 0, silver = 1) }

            assertEquals(Int.MAX_VALUE, player.inv.count("obj.coins"))
            assertEquals(0, player.inv.count("obj.silver_ore"))
            val coins = "obj.coins".asRSCM(RSCMType.OBJ)
            assertEquals(60, objRepo.findAll(player.coords).single { it.type == coins }.count)
        }

    private fun GameTestScope.prepareInventory(vararg objs: String) {
        player.clearInv()
        for ((slot, obj) in objs.withIndex()) {
            player.inv[slot] = InvObj(obj.asRSCM(RSCMType.OBJ), 1)
        }
    }

    private fun GameTestScope.fillWithBeer(from: Int) {
        for (slot in from until player.inv.size) {
            player.inv[slot] = InvObj("obj.beer".asRSCM(RSCMType.OBJ), 1)
        }
    }
}
