package org.rsmod.content.areas.city.desert.nardah

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class DecantingTest {
    @Test
    fun GameTestState.`pouring keeps every dose and every vial`() = runGameTest {
        player.clearAllInvs()
        player.inv[0] = InvObj(THREE, 1)
        player.inv[1] = InvObj(THREE, 1)
        player.inv[2] = InvObj(THREE, 1)

        assertEquals(Decanting.Result.Decanted, Decanting.decant(player, 4))
        assertEquals(2, player.inv.count(FOUR))
        assertEquals(1, player.inv.count(ONE))
        assertEquals(9, player.doses())
        assertEquals(0, player.inv.count(VIAL))
        assertEquals(Decanting.Result.NothingToDecant, Decanting.decant(player, 4))

        assertEquals(Decanting.Result.CannotPayForVials, Decanting.decant(player, 1))
        assertEquals(2, player.inv.count(FOUR))
        assertEquals(1, player.inv.count(ONE))

        player.inv[5] = InvObj("obj.coins", 1_000)
        player.inv[6] = InvObj(VIAL, 1)
        assertEquals(Decanting.Result.Decanted, Decanting.decant(player, 1))
        assertEquals(9, player.inv.count(ONE))
        assertEquals(0, player.inv.count(VIAL))
        assertEquals(1_000 - 5 * Decanting.vialPrice(), player.inv.count("obj.coins"))
    }

    @Test
    fun GameTestState.`notes stay notes and give back spare vials`() = runGameTest {
        player.clearAllInvs()
        val two = TWO.note()
        player.inv[0] = InvObj(two, 100)
        assertEquals(Decanting.Result.Decanted, Decanting.decant(player, 4))
        assertEquals(0, player.inv.count(two))
        assertEquals(50, player.inv.count(FOUR.note()))
        assertEquals(50, player.inv.count(VIAL.note()))
    }

    @Test
    fun GameTestState.`a stack too large to split is left alone`() = runGameTest {
        player.clearAllInvs()
        val four = FOUR.note()
        player.inv[0] = InvObj(four, Int.MAX_VALUE)
        player.inv[1] = InvObj("obj.coins", Int.MAX_VALUE)
        assertEquals(Decanting.Result.CannotPayForVials, Decanting.decant(player, 1))
        assertEquals(Int.MAX_VALUE, player.inv.count(four))
        assertEquals(Int.MAX_VALUE, player.inv.count("obj.coins"))
    }

    private fun Player.doses(): Int =
        inv.count(ONE) + 2 * inv.count(TWO) + 3 * inv.count(THREE) + 4 * inv.count(FOUR)

    private fun String.note(): String =
        checkNotNull(ServerCacheManager.getItem(checkNotNull(ServerCacheManager.getItem(this)).certlink))
            .internalName

    private companion object {
        const val ONE = "obj.1doseprayerrestore"
        const val TWO = "obj.2doseprayerrestore"
        const val THREE = "obj.3doseprayerrestore"
        const val FOUR = "obj.4doseprayerrestore"
        const val VIAL = "obj.vial_empty"
    }
}
