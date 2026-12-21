package org.rsmod.content.generic.locs.web

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.ObjectServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class WebInteractionTest {
    @Test
    fun `fletching knife qualifies as a knife and uses the chop animation`() {
        val knife = item(KNIFE)
        val fletchingKnife = item(FLETCHING_KNIFE)
        val shark = item("obj.shark")

        assertTrue(WebInteraction.isKnife(knife))
        assertTrue(WebInteraction.isKnife(fletchingKnife))
        assertTrue(WebInteraction.isEligible(knife))
        assertTrue(WebInteraction.isEligible(fletchingKnife))
        assertFalse(WebInteraction.isEligible(shark))
        assertEquals(
            "seq.human_knife_chop",
            WebInteraction.slashAnimation(fletchingKnife, fromInventory = false),
        )
        assertEquals(
            "seq.human_knife_chop",
            WebInteraction.slashAnimation(fletchingKnife, fromInventory = true),
        )
    }

    @Test
    fun GameTestState.`equipped offhand fletching knife is selected for slashing`() =
        runGameTest {
            val fletchingKnife = item(FLETCHING_KNIFE)
            player.clearAllInvs()
            player.worn[fletchingKnife.wearpos1] = InvObj(fletchingKnife)

            var best: ItemServerType? = null
            player.withProtectedAccess { best = WebInteraction.bestSlashItem(this) }

            assertEquals(fletchingKnife, best)
        }

    @Test
    fun GameTestState.`successful slash messages on slash tick and changes web two ticks later`() =
        runGameTest(WebScript::class) {
            val web = placeMapLoc(COORDS, WEB)
            player.placeAt(COORDS.translateX(-1))
            player.clearAllInvs()
            val fletchingKnife = item(FLETCHING_KNIFE)
            player.worn[fletchingKnife.wearpos1] = InvObj(fletchingKnife)

            random.next = 0
            player.opLoc1(web)
            advance(ticks = 1)

            assertMessageSent("You slash the web apart.")
            assertExists(web)
            assertDoesNotExist(COORDS, objectType(SLICED_WEB))

            advance(ticks = 1)
            assertExists(web)
            assertDoesNotExist(COORDS, objectType(SLICED_WEB))

            advance(ticks = 1)
            assertDoesNotExist(web)
            assertExists(COORDS, objectType(SLICED_WEB))
        }

    private fun item(name: String): ItemServerType =
        requireNotNull(ServerCacheManager.getItem(name.asRSCM(RSCMType.OBJ)))

    private fun objectType(name: String): ObjectServerType =
        requireNotNull(ServerCacheManager.getObject(name.asRSCM(RSCMType.LOC)))

    private companion object {
        private const val KNIFE = "obj.knife"
        private const val FLETCHING_KNIFE = "obj.fletching_knife"
        private const val WEB = "loc.webwall"
        private const val SLICED_WEB = "loc.sliced_web"
        private val COORDS = CoordGrid(0, 50, 50, 10, 10)
    }
}
