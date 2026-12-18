package org.rsmod.content.skills.cooking

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class CookingEventsTest {
    @Test
    fun GameTestState.`first result runs on the next queue pass in a full inventory`() =
        runGameTest(CookingEvents::class) {
            openCookingMenu()
            selectQuantity(2)
            selectQuantity(2)
            advance(ticks = 1)
            assertEquals(27, player.inv.count("obj.raw_shrimp"))
            assertEquals(1, player.inv.count("obj.shrimp"))

            advance(ticks = 1)
            assertEquals(27, player.inv.count("obj.raw_shrimp"))
            advance(ticks = 8)
            assertEquals(26, player.inv.count("obj.raw_shrimp"))
            assertEquals(2, player.inv.count("obj.shrimp"))
            assertEquals(0, player.inv.count("obj.burnt_shrimp"))
        }

    @Test
    fun GameTestState.`raw food disappearing before the first queue pass grants nothing`() =
        runGameTest(CookingEvents::class) {
            openCookingMenu()
            selectQuantity(2)
            assertFalse(player.isModalButtonProtected)
            player.clearInv()
            val xp = player.statMap.getFineXP("stat.cooking")
            advance(ticks = 10)
            assertEquals(0, player.inv.count("obj.shrimp"))
            assertEquals(0, player.inv.count("obj.burnt_shrimp"))
            assertEquals(xp, player.statMap.getFineXP("stat.cooking"))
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
