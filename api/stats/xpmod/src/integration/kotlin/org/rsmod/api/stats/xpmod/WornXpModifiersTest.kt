package org.rsmod.api.stats.xpmod

import dev.openrune.ServerCacheManager
import dev.openrune.util.Wearpos
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.rsmod.api.config.refs.params
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

class WornXpModifiersTest {
    @Test
    fun GameTestState.`lumberjack hat adds four tenths of a percent`() {
        runGameTest {
            player.worn.set(Wearpos.Hat.slot, InvObj("obj.ramble_lumberjack_hat"))
            val modifiers = XpModifiers(setOf(WornXpModifiers()))

            assertEquals(1.004, modifiers.get(player, "stat.woodcutting"), 1e-9)
        }
    }

    @Test
    fun GameTestState.`ensure objs with modifiers have required params`() {
        for (type in ServerCacheManager.getItemTypes()) {
            val stat = type.paramOrNull(params.xpmod_stat)
            val percent = type.paramOrNull(params.xpmod_percent)
            if (stat != null || percent != null) {
                assertNotNull(stat, "Type must have `xpmod_stat` set: $type")
                assertNotNull(percent, "Type must have `xpmod_percent` set: $type")
            }
        }
    }
}
