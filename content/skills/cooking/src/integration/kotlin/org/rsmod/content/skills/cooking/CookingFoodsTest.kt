package org.rsmod.content.skills.cooking

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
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
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class CookingFoodsTest {
    @Test
    fun GameTestState.`raw meat on a range offers sinew before cooked meat`() =
        runGameTest(CookingEvents::class) {
            player.clearInv()
            setCooking(99)
            wearCookingCape()
            player.inv.set(0, InvObj("obj.raw_beef"))
            player.inv.set(1, InvObj("obj.raw_beef"))
            click("loc.range")
            assertModalOpen("interface.skillmulti")
            choose("component.skillmulti:a", 1)
            advance(ticks = 8)
            assertEquals(1, player.inv.count("obj.raw_beef"))
            assertEquals(1, player.inv.count("obj.xbows_sinew"))
            assertEquals(0, player.inv.count("obj.cooked_meat"))
        }

    @Test
    fun GameTestState.`giant seaweed trades one weed for six ashes without experience`() =
        runGameTest(CookingEvents::class) {
            player.clearInv()
            setCooking(99)
            player.inv.set(0, InvObj("obj.giant_seaweed"))
            val xp = player.statMap.getFineXP("stat.cooking")
            click("loc.fire_cook")
            advance(ticks = 2)
            assertEquals(0, player.inv.count("obj.giant_seaweed"))
            assertEquals(6, player.inv.count("obj.soda_ash"))
            assertEquals(xp, player.statMap.getFineXP("stat.cooking"))
        }

    @Test
    fun GameTestState.`giant seaweed that does not fit stays unburned`() =
        runGameTest(CookingEvents::class) {
            player.clearInv()
            player.fillInv(InvObj("obj.bucket_empty"))
            setCooking(99)
            player.inv.set(0, InvObj("obj.giant_seaweed"))
            click("loc.fire_cook")
            advance(ticks = 2)
            assertEquals(1, player.inv.count("obj.giant_seaweed"))
            assertEquals(0, player.inv.count("obj.soda_ash"))
            assertEquals(27, player.inv.count("obj.bucket_empty"))
        }

    @Test
    fun GameTestState.`fires leave food alone that needs a range`() =
        runGameTest(CookingEvents::class) {
            player.clearInv()
            setCooking(99)
            wearCookingCape()
            player.inv.set(0, InvObj("obj.uncooked_cake"))
            click("loc.fire_cook")
            advance(ticks = 2)
            assertEquals(1, player.inv.count("obj.uncooked_cake"))
            player.ifClose()
            advance(ticks = 2)

            val xp = player.statMap.getFineXP("stat.cooking")
            click("loc.range")
            advance(ticks = 2)
            assertEquals(0, player.inv.count("obj.uncooked_cake"))
            assertEquals(1, player.inv.count("obj.cake"))
            assertEquals(1800, player.statMap.getFineXP("stat.cooking") - xp)
        }

    private fun GameTestScope.setCooking(level: Int) {
        player.setBaseLevel("stat.cooking", level)
        player.setCurrentLevel("stat.cooking", level)
    }

    private fun GameTestScope.wearCookingCape() {
        player.worn.set(Wearpos.Back.slot, InvObj("obj.skillcape_cooking"))
    }

    /** Stands on the east side, the only one a range can be used from. */
    private fun GameTestScope.click(loc: String) {
        val surface = placeMapLoc(CoordGrid(0, 50, 50, 34, 31), loc)
        player.teleport(surface.coords.translateX(1))
        player.opLoc1(surface)
        advance(ticks = 2)
    }

    private fun GameTestScope.choose(button: String, amount: Int) {
        val packed = button.asRSCM(RSCMType.COMPONENT)
        ResumePauseButtonHandler().handle(
            player,
            ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), amount),
        )
    }
}
