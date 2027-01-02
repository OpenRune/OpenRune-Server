package org.rsmod.api.combat.formulas

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.rsmod.api.combat.commons.styles.RangedAttackStyle
import org.rsmod.api.combat.commons.types.RangedAttackType
import org.rsmod.api.combat.formulas.maxhit.ranged.PvNRangedMaxHit
import org.rsmod.api.combat.formulas.maxhit.ranged.PvPRangedMaxHit
import org.rsmod.api.combat.weapon.scripts.WeaponAttackStylesScript
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.player.front
import org.rsmod.api.player.quiver
import org.rsmod.api.player.righthand
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj

class OgreBowMaxHitTest {
    class Deps @Inject constructor(val npc: PvNRangedMaxHit, val player: PvPRangedMaxHit)

    @Test
    fun GameTestState.`only the visible level and the ammunition count`() =
        runInjectedGameTest(Deps::class, TestModule, WeaponAttackStylesScript::class) { deps ->
            player.front = InvObj("obj.nzone_salve_amulet_e")
            player.setVarBit("varbit.prayer_rigour", 1)
            player.setBaseLevel("stat.ranged", 99)

            player.righthand = InvObj("obj.ogre_bow")
            assertMaxHit(deps, level = 99, ammo = "obj.ogre_arrow", expected = 15)

            player.righthand = InvObj("obj.zogre_bow")
            assertMaxHit(deps, level = 99, ammo = "obj.ogre_arrow", expected = 15)
            assertMaxHit(deps, level = 99, ammo = "obj.zogre_brutal_rune", expected = 21)
            assertMaxHit(deps, level = 112, ammo = "obj.zogre_brutal_rune", expected = 24)
        }

    private fun GameTestScope.assertMaxHit(deps: Deps, level: Int, ammo: String, expected: Int) {
        player.setCurrentLevel("stat.ranged", level)
        player.quiver = InvObj(ammo, 10)
        val ankou = "npc.wilderness_ankou".asRSCM(RSCMType.NPC)
        val undead = Npc(checkNotNull(ServerCacheManager.getNpc(ankou)))
        for (style in RangedAttackStyle.entries) {
            val type = RangedAttackType.Standard
            assertEquals(expected, deps.npc.getMaxHit(player, undead, type, style, 1.0, 0))
            assertEquals(expected, deps.player.getMaxHit(player, player, type, style, 1.0, 0))
        }
    }

    private object TestModule : AbstractModule() {
        override fun configure() {
            bind(AttackStyles::class.java).`in`(Scopes.SINGLETON)
        }
    }
}
