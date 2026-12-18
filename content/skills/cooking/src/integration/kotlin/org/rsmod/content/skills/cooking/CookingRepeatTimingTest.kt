package org.rsmod.content.skills.cooking

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.player.events.PlayerSkillAttemptEvent
import org.rsmod.api.player.stat.PlayerSkillXP
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerSkillXP.eventBus")
class CookingRepeatTimingTest {
    @Test
    fun GameTestState.`repeats preserve the short first gap then cook every four ticks`() =
        runGameTest(CookingEvents::class) {
            openCookingMenu()
            selectQuantity(4)
            selectQuantity(4)
            assertCadence(listOf(3, 4, 4))
        }

    @Test
    fun GameTestState.`one tick skill cycles never drain the batch on the same tick`() =
        runGameTest(CookingEvents::class) {
            val previousBus = PlayerSkillXP.eventBus
            PlayerSkillXP.eventBus = eventBus
            eventBus.subscribeUnbound(PlayerSkillAttemptEvent::class.java) {
                if (stat == "stat.cooking") cycles = 1
            }
            try {
                openCookingMenu()
                selectQuantity(4)
                assertCadence(listOf(1, 1, 1))
            } finally {
                PlayerSkillXP.eventBus = previousBus
            }
        }

    @Test
    fun GameTestState.`walking interrupts pending repeat awards`() =
        runGameTest(CookingEvents::class) {
            openCookingMenu()
            selectQuantity(28)
            advanceUntil({ player.inv.count("obj.shrimp") == 1 }, timeoutTicks = 10)
            val xp = player.statMap.getFineXP("stat.cooking")
            player.moveGameClick(player.coords.translateX(-1))
            advance(ticks = 12)
            assertEquals(27, player.inv.count("obj.raw_shrimp"))
            assertEquals(1, player.inv.count("obj.shrimp"))
            assertEquals(xp, player.statMap.getFineXP("stat.cooking"))
        }

    @Test
    fun GameTestState.`missing raw food stops pending cooking without awards`() =
        runGameTest(CookingEvents::class) {
            openCookingMenu()
            selectQuantity(4)
            player.clearInv()
            val xp = player.statMap.getFineXP("stat.cooking")
            advance(ticks = 25)
            assertEquals(0, player.inv.count("obj.shrimp"))
            assertEquals(0, player.inv.count("obj.burnt_shrimp"))
            assertEquals(xp, player.statMap.getFineXP("stat.cooking"))
        }

    private fun GameTestScope.assertCadence(expectedGaps: List<Int>) {
        val ticks = mutableListOf<Int>()
        var previous = 28
        repeat(25) { tick ->
            advance()
            val raw = player.inv.count("obj.raw_shrimp")
            if (raw != previous) {
                assertEquals(previous - 1, raw)
                ticks.add(tick)
            }
            assertEquals(28, raw + player.inv.count("obj.shrimp"))
            previous = raw
        }
        assertEquals(24, player.inv.count("obj.raw_shrimp"))
        assertEquals(4, player.inv.count("obj.shrimp"))
        assertEquals(expectedGaps, ticks.zipWithNext { first, second -> second - first })
    }

    private fun GameTestScope.openCookingMenu() {
        player.clearInv()
        player.fillInv(InvObj("obj.raw_shrimp"))
        player.setBaseLevel("stat.cooking", 99)
        player.setCurrentLevel("stat.cooking", 99)
        val fire = placeMapLoc(CoordGrid(0, 50, 50, 34, 31), "loc.fire_cook")
        player.teleport(fire.coords.translateX(-1))
        player.opLoc1(fire)
        advanceUntil({ player.isAccessProtected })
        assertModalOpen("interface.skillmulti")
    }

    private fun GameTestScope.selectQuantity(amount: Int) {
        val packed = "component.skillmulti:a".asRSCM(RSCMType.COMPONENT)
        ResumePauseButtonHandler().handle(
            player,
            ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), amount),
        )
    }
}
