package org.rsmod.content.travel.teleports

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.travel.teleports.MagicCarpetScript.Companion.CHARMED_FARE
import org.rsmod.content.travel.teleports.MagicCarpetScript.Companion.FARE
import org.rsmod.content.travel.teleports.MagicCarpetScript.Companion.chargeFare
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class MagicCarpetFareTest {
    @Test
    fun GameTestState.`a fare is charged in full or not at all`() = runGameTest {
        player.clearAllInvs()
        player.hardDiary = 0
        player.inv[0] = InvObj(COINS, FARE * 2 - 1)

        assertTrue(chargeFare(player))
        assertEquals(FARE - 1, player.inv.count(COINS))
        assertFalse(chargeFare(player))
        assertEquals(FARE - 1, player.inv.count(COINS))
    }

    @Test
    fun GameTestState.`the ring halves the fare and the hard diary waives it`() = runGameTest {
        player.clearAllInvs()
        player.hardDiary = 0
        player.inv[0] = InvObj(COINS, FARE)
        player.worn[RING_SLOT] = InvObj("obj.ring_of_charos_unlocked", 1)

        assertTrue(chargeFare(player))
        assertEquals(FARE - CHARMED_FARE, player.inv.count(COINS))

        player.hardDiary = 1
        assertTrue(chargeFare(player))
        assertEquals(FARE - CHARMED_FARE, player.inv.count(COINS))
        player.hardDiary = 0
    }

    private companion object {
        const val COINS = "obj.coins"
        const val RING_SLOT = 12
        var Player.hardDiary: Int by intVarBit("varbit.desert_hard_reward")
    }
}
