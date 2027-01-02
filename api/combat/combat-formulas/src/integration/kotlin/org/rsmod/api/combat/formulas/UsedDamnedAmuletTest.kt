package org.rsmod.api.combat.formulas

import org.junit.jupiter.api.Test
import org.rsmod.api.combat.formulas.accuracy.melee.MeleeAccuracyOperations
import org.rsmod.api.player.front
import org.rsmod.api.player.hat
import org.rsmod.api.player.legs
import org.rsmod.api.player.righthand
import org.rsmod.api.player.torso
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj

class UsedDamnedAmuletTest {
    @Test
    fun GameTestState.`Torag's set defends the same with a full and a used amulet`() =
        runGameTest {
            wearToragsSet()

            player.setCurrentLevel("stat.hitpoints", 10)
            val (none, full, used) = AMULETS.map { effectiveDefence(it) }
            assertTrue(full > none)
            assertEquals(full, used)
        }

    @Test
    fun GameTestState.`hitpoints above the base level give neither amulet a bonus`() =
        runGameTest {
            wearToragsSet()

            player.setCurrentLevel("stat.hitpoints", 110)
            val (none, full, used) = AMULETS.map { effectiveDefence(it) }
            assertEquals(none, full)
            assertEquals(none, used)
        }

    private fun GameTestScope.wearToragsSet() {
        player.hat = InvObj("obj.barrows_torag_head_100")
        player.torso = InvObj("obj.barrows_torag_body_100")
        player.legs = InvObj("obj.barrows_torag_legs_100")
        player.righthand = InvObj("obj.barrows_torag_weapon_100")
        player.setCurrentLevel("stat.defence", 99)
        player.setBaseLevel("stat.hitpoints", 99)
    }

    private fun GameTestScope.effectiveDefence(amulet: String?): Int {
        player.front = amulet?.let { InvObj(it) }
        return MeleeAccuracyOperations.calculateEffectiveDefence(player, attackStyle = null)
    }

    private companion object {
        val AMULETS = listOf(null, "obj.damned_amulet", "obj.damned_amulet_degraded")
    }
}
