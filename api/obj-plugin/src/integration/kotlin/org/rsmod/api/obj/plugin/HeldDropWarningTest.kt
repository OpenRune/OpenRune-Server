package org.rsmod.api.obj.plugin

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj
import org.rsmod.game.type.getInvObj
import org.rsmod.api.invtx.set

class HeldDropWarningTest {
    @Test
    fun GameTestState.`stack value above the int limit opens the warning without dropping`() =
        runGameTest {
            val type = getInvObj(InvObj("obj.naturerune"))
            val stack = InvObj(type, Int.MAX_VALUE / type.cost + 1)
            player.observerUUID = 1L
            player.inv.set(0, stack)
            player.setVarBit("varbit.option_dropwarning_on", 1)
            player.setVarBit("varbit.option_dropwarning_value", 1)

            player.withProtectedAccess { opHeld5(0) }

            assertTrue(player.ui.containsModal("interface.objectbox"))
            assertEquals(stack, player.inv[0])
        }
}
