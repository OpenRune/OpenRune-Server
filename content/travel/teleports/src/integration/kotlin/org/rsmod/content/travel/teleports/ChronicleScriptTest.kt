package org.rsmod.content.travel.teleports

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class ChronicleScriptTest {
    @Test
    fun GameTestState.`only the cards that fit are taken`() =
        runInjectedGameTest(ChronicleScript::class, null, ChronicleScript::class) { script ->
            allocZoneCollision(START)
            player.teleport(START)
            player.clearInv()
            player.inv[0] = InvObj(CHRONICLE)
            for (slot in 1..5) player.inv[slot] = InvObj(TELEPORT_CARD)
            VarPlayerIntMapSetter.set(player, CHARGES, 998)

            repeat(2) {
                with(script) { player.withProtectedAccess { addCards() } }
                advance(ticks = 1)
                assertEquals(1000, player.vars[CHARGES])
                assertEquals(3, player.inv.count(TELEPORT_CARD))
            }
        }

    @Test
    fun GameTestState.`a teleport spends one charge on arrival and none when empty`() =
        runInjectedGameTest(ChronicleScript::class, null, ChronicleScript::class) { script ->
            allocZoneCollision(START)
            for (dx in -1..1) for (dz in -1..1) {
                allocZoneCollision(GUILD.translate(dx * 8, dz * 8))
            }
            player.teleport(START)
            player.clearInv()
            player.inv[0] = InvObj(CHRONICLE)
            VarPlayerIntMapSetter.set(player, CHARGES, 1)

            with(script) { player.withProtectedAccess { teleport() } }
            advance(ticks = 2)
            assertEquals(1, player.vars[CHARGES])
            advance(ticks = 2)
            assertEquals(0, player.vars[CHARGES])
            assertTrue(player.coords.chebyshevDistance(GUILD) <= 2, "${player.coords}")

            player.teleport(START)
            with(script) { player.withProtectedAccess { teleport() } }
            advance(ticks = 5)
            assertEquals(0, player.vars[CHARGES])
            assertEquals(START, player.coords)
        }

    private companion object {
        const val CHRONICLE = "obj.chronicle"
        const val TELEPORT_CARD = "obj.chronicle_tele_card"
        const val CHARGES = "varp.chronicle_charges"

        val START = CoordGrid(0, 50, 50, 10, 10)
        val GUILD = CoordGrid(3201, 3355, 0)
    }
}
