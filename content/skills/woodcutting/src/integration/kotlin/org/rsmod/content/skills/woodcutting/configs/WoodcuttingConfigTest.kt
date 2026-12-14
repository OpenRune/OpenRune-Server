package org.rsmod.content.skills.woodcutting.configs

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.rsmod.api.config.refs.params
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.cutSuccessRates
import org.rsmod.game.inv.InvObj

class WoodcuttingConfigTest {
    @Test
    fun GameTestState.`ensure all axe objs have required params`() = runBasicGameTest {
        val axes = ServerCacheManager.getItems().values.filter { it.isContentType("content.woodcutting_axe") }
        for (axe in axes) {
            val axeParams = checkNotNull(axe.paramMap)
            assertTrue(params.levelrequire in axeParams)
            assertTrue(params.skill_anim in axeParams)
        }
    }

    @Test
    fun GameTestState.`ensure all tree locs have required params`() = runBasicGameTest {
        val trees = ServerCacheManager.getObjects().values.filter { it.isContentType("content.tree") }
        for (tree in trees) {
            val treeParams = checkNotNull(tree.paramMap)
            assertTrue(params.levelrequire in treeParams)
            assertTrue(params.skill_productitem in treeParams)
            assertTrue(params.skill_xp in treeParams)
            assertTrue(params.next_loc_stage in treeParams)
            assertTrue(params.respawn_time in treeParams)
            assertTrue(WoodcuttingParams.success_rates in treeParams)
        }

        // Trees which turn into stumps after a set period of time.
        val timed = trees.filter { it.paramMap?.contains(params.despawn_time) == true }
        for (tree in timed) {
            val treeParams = checkNotNull(tree.paramMap)
            assertFalse(params.deplete_chance in treeParams)
        }

        // Trees which turn into stumps based on random rates.
        val standard = trees.filterNot { it in timed || it.hasParam(WoodcuttingParams.fixed_yields) }
        for (tree in standard) {
            val treeParams = checkNotNull(tree.paramMap)
            assertTrue(params.deplete_chance in treeParams)
            assertTrue(tree.param(params.deplete_chance) in 0..255)
        }

        // Trees which have a variable respawn time.
        val respawnVariable =
            trees.filter {
                it.hasParam(params.respawn_time_low) || it.hasParam(params.respawn_time_high)
            }
        for (tree in respawnVariable) {
            val treeParams = checkNotNull(tree.paramMap)
            assertTrue(params.respawn_time_low in treeParams)
            assertTrue(params.respawn_time_high in treeParams)
            assertEquals(0, tree.param(params.respawn_time))
        }

        for (tree in trees) {
            val rates = tree.param(WoodcuttingParams.success_rates)
            assertTrue(rates.isNotEmpty)
            for (axe in rates.keys) {
                val (lowRate, highRate) =
                    assertDoesNotThrow("Axe success rates not defined: axe=$axe, tree=$tree") {
                        cutSuccessRates(tree, InvObj(axe))
                    }
                assertTrue(lowRate > 0)
                assertTrue(highRate > 0)
            }
        }
    }
}
