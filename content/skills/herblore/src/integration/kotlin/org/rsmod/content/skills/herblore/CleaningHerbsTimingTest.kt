package org.rsmod.content.skills.herblore

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.inv.storage.PlayerItemStorageModule
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class CleaningHerbsTimingTest {
    @Test
    fun GameTestState.`first clean is immediate then one tick then two ticks apart`() =
        runInjectedGameTest(
            PlayerItemStorage::class, PlayerItemStorageModule(),
            CleaningHerbsEvents::class, InvTransactionsScript::class,
        ) {
            prepareHerbs()
            val initialXp = player.statMap.getFineXP("stat.herblore")
            player.withProtectedAccess { opHeld1(0) }
            assertHerbs(1, initialXp)
            advance()
            assertHerbs(1, initialXp)
            for (cleaned in 2..5) {
                advance()
                assertHerbs(cleaned, initialXp)
                advance()
                assertHerbs(cleaned, initialXp)
            }
            advance(3)
            assertHerbs(5, initialXp)
        }

    @Test
    fun GameTestState.`interruption cancels the remaining herbs`() =
        runInjectedGameTest(
            PlayerItemStorage::class, PlayerItemStorageModule(),
            CleaningHerbsEvents::class, InvTransactionsScript::class,
        ) {
            prepareHerbs()
            val initialXp = player.statMap.getFineXP("stat.herblore")
            player.withProtectedAccess { opHeld1(0) }
            advance(2)
            assertHerbs(2, initialXp)
            player.ifClose(eventBus)
            advance(10)
            assertHerbs(2, initialXp)
        }

    private fun GameTestScope.prepareHerbs() {
        player.clearInv()
        player.setBaseLevel("stat.herblore", 58)
        player.setCurrentLevel("stat.herblore", 58)
        for (slot in 0..27) {
            player.inv.set(slot, InvObj(if (slot < 5) "obj.unidentified_huasca" else "obj.spade"))
        }
    }

    private fun GameTestScope.assertHerbs(cleaned: Int, initialXp: Int) {
        assertEquals(cleaned, player.inv.physicalCount("obj.huasca"))
        assertEquals(5 - cleaned, player.inv.physicalCount("obj.unidentified_huasca"))
        assertEquals(23, player.inv.physicalCount("obj.spade"))
        assertEquals(cleaned * 118, player.statMap.getFineXP("stat.herblore") - initialXp)
    }
}
