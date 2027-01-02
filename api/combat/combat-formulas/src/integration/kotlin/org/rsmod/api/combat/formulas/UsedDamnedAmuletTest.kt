package org.rsmod.api.combat.formulas

import org.junit.jupiter.api.Test
import org.rsmod.api.combat.formulas.accuracy.melee.MeleeAccuracyOperations
import org.rsmod.api.player.front
import org.rsmod.api.player.hat
import org.rsmod.api.player.legs
import org.rsmod.api.player.righthand
import org.rsmod.api.player.torso
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj

class UsedDamnedAmuletTest {
    @Test
    fun GameTestState.`Torag's set defends the same with a full and a used amulet`() =
        runGameTest {
            player.hat = InvObj("obj.barrows_torag_head_100")
            player.torso = InvObj("obj.barrows_torag_body_100")
            player.legs = InvObj("obj.barrows_torag_legs_100")
            player.righthand = InvObj("obj.barrows_torag_weapon_100")
            player.setCurrentLevel("stat.defence", 99)
            player.setBaseLevel("stat.hitpoints", 99)
            player.setCurrentLevel("stat.hitpoints", 10)

            val (none, full, used) =
                listOf(null, "obj.damned_amulet", "obj.damned_amulet_degraded").map { amulet ->
                    player.front = amulet?.let { InvObj(it) }
                    MeleeAccuracyOperations.calculateEffectiveDefence(player, attackStyle = null)
                }

            assertTrue(full > none)
            assertEquals(full, used)
        }
}
