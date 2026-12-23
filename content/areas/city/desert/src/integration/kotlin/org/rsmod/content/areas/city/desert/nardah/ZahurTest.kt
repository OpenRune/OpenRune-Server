package org.rsmod.content.areas.city.desert.nardah

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.areas.city.desert.nardah.Zahur.Companion.COINS
import org.rsmod.content.areas.city.desert.nardah.Zahur.Companion.FEE
import org.rsmod.content.areas.city.desert.nardah.Zahur.Companion.WATER
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class ZahurTest {
    @Test
    fun GameTestState.`only as many as the coins cover are served`() = runGameTest {
        player.clearAllInvs()
        player.inv[0] = InvObj(COINS, FEE * 3 - 1)
        for (slot in 1..3) player.inv[slot] = InvObj(HERB, 1)
        for (slot in 4..8) player.inv[slot] = InvObj(WATER, 1)

        assertEquals(2, Zahur.serve(player, mapOf(HERB to 1, WATER to 1), POTION))
        assertEquals(FEE - 1, player.inv.count(COINS))
        assertEquals(1, player.inv.count(HERB))
        assertEquals(3, player.inv.count(WATER))
        assertEquals(2, player.inv.count(POTION))

        assertEquals(0, Zahur.serve(player, mapOf(HERB to 1, WATER to 1), POTION))
        assertEquals(FEE - 1, player.inv.count(COINS))
        assertEquals(1, player.inv.count(HERB))
        assertEquals(3, player.inv.count(WATER))
    }

    @Test
    fun GameTestState.`each potion takes its full amount of every ingredient`() = runGameTest {
        player.clearAllInvs()
        player.inv[0] = InvObj(COINS, Int.MAX_VALUE)
        for (slot in 1..5) player.inv[slot] = InvObj(HERB, 1)
        for (slot in 6..9) player.inv[slot] = InvObj(WATER, 1)

        assertEquals(2, Zahur.serve(player, mapOf(HERB to 2, WATER to 1), POTION))
        assertEquals(Int.MAX_VALUE - FEE * 2, player.inv.count(COINS))
        assertEquals(1, player.inv.count(HERB))
        assertEquals(2, player.inv.count(WATER))
        assertEquals(2, player.inv.count(POTION))
    }

    private companion object {
        const val HERB = "obj.guam_leaf"
        const val POTION = "obj.guamvial"
    }
}
