package org.rsmod.content.areas.misc.revenantcaves

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.weapon.scripts.WeaponAttackStylesScript
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class RevenantCombatTest {
    class Deps @Inject constructor(val combat: RevenantCombat)

    @Test
    fun GameTestState.`revenants avoid the prayer and only melee from an adjacent tile`() =
        runInjectedGameTest(Deps::class, StylesModule, WeaponAttackStylesScript::class) { deps ->
            val prayers =
                mapOf(
                    HitType.Magic to "varbit.prayer_protectfrommagic",
                    HitType.Ranged to "varbit.prayer_protectfrommissiles",
                    HitType.Melee to "varbit.prayer_protectfrommelee",
                )
            val ork = spawnNpc(CoordGrid(3200, 3200), checkNotNull(ServerCacheManager.getNpc(ORK)))
            fun style(): HitType = with(deps.combat) { ork.pickStyle(player) }

            player.teleport(CoordGrid(3203, 3201))
            for ((style, varbit) in prayers) {
                player.setVarBit(varbit, 1)
                assertNotEquals(style, style())
                player.setVarBit(varbit, 0)
            }

            player.setVarBit("varbit.prayer_protectfrommagic", 1)
            for (tile in listOf(CoordGrid(3203, 3203), CoordGrid(3206, 3201))) {
                player.teleport(tile)
                assertEquals(HitType.Ranged, style())
            }
        }

    @OptIn(InternalApi::class)
    @Test
    fun GameTestState.`a revenant runs out of heals until it respawns`() =
        runInjectedGameTest(Deps::class, StylesModule, WeaponAttackStylesScript::class) { deps ->
            val ork = spawnNpc(CoordGrid(3200, 3200), checkNotNull(ServerCacheManager.getNpc(ORK)))
            player.teleport(CoordGrid(3205, 3201))
            fun healsOften(): Int =
                (1..50).count {
                    ork.vars["varn.revenant_next_heal"] = 0
                    ork.hitpoints = 1
                    deps.combat.replacesAttack(ork, player)
                    ork.hitpoints > 1
                }

            assertEquals(36, healsOften())
            assertEquals(0, healsOften())
            ork.setRespawnValues()
            assertEquals(36, healsOften())
        }

    private object StylesModule : AbstractModule() {
        override fun configure() {
            bind(AttackStyles::class.java).`in`(Scopes.SINGLETON)
        }
    }

    private companion object {
        private val ORK = "npc.wild_cave_ork".asRSCM(RSCMType.NPC)
    }
}
