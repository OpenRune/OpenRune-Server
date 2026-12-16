package org.rsmod.content.generic.locs.web

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj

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

    private fun item(name: String): ItemServerType =
        requireNotNull(ServerCacheManager.getItem(name.asRSCM(RSCMType.OBJ)))

    private companion object {
        private const val KNIFE = "obj.knife"
        private const val FLETCHING_KNIFE = "obj.fletching_knife"
    }
}
