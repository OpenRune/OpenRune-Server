package org.rsmod.content.bosses.tormenteddemon

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.rsmod.api.combat.weapon.scripts.WeaponAttackStylesScript
import org.rsmod.api.combat.weapon.scripts.WeaponAttackTypesScript
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.combat.weapon.types.AttackTypes
import org.rsmod.api.hit.plugin.NpcHitScript
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid

class TormentedDemonTest {
    /** The ticks come from 543 fights in RSProx recordings 1756, 3312 and 3308. */
    @Test
    fun GameTestState.`a fight follows the recorded timeline`() =
        runInjectedGameTest(
            Deps::class,
            SharedWeaponData,
            WeaponAttackTypesScript::class,
            WeaponAttackStylesScript::class,
            TormentedDemon::class,
            NpcHitScript::class,
        ) { deps ->
            val demon = spawnDemon()
            fun attack() {
                demon.queueHit(player, 1, HitType.Ranged, 10, deps.modifier)
            }
            fun takesFullDamage(): Boolean {
                val before = demon.hitpoints
                attack()
                advance()
                return before - demon.hitpoints == 10
            }
            demon.vars["varn.td_overhead_style"] = 1

            attack()
            advance(2)
            val burst = demon.vars["varn.td_burst_at"]
            assertTrue(burst > 0)
            assertEquals(1, demon.vars["varn.td_shield_up"])

            advance(3)
            assertEquals(0, demon.vars["varn.td_shield_up"])
            assertEquals(1, demon.vars["varn.guaranteed_hit"])
            assertTrue(takesFullDamage())
            assertEquals(1, demon.vars["varn.td_shield_up"])
            assertFalse(takesFullDamage())

            while (demon.vars["varn.td_defenceless"] == 0) advance()
            assertEquals(30, deps.lastTick() - burst)

            while (demon.vars["varn.td_burst_at"] == burst) advance()
            assertEquals(60, demon.vars["varn.td_burst_at"] - burst)
            assertEquals(1, demon.vars["varn.guaranteed_hit"])
        }

    @Test
    fun GameTestState.`a demon that loses its target heals and starts over`() =
        runInjectedGameTest(
            Deps::class,
            SharedWeaponData,
            WeaponAttackTypesScript::class,
            WeaponAttackStylesScript::class,
            TormentedDemon::class,
            NpcHitScript::class,
        ) { deps ->
            val demon = spawnDemon()
            demon.vars["varn.td_overhead_style"] = 1
            demon.queueHit(player, 1, HitType.Ranged, 100, deps.modifier)
            advance(2)
            assertEquals(520, demon.hitpoints)

            player.teleport(player.coords.translateX(60))
            advance(40)
            assertEquals(600, demon.hitpoints)
        }

    private fun GameTestScope.spawnDemon(): Npc {
        val tile = CoordGrid(0, 50, 50, 16, 16)
        allocZoneCollision(tile)
        player.teleport(tile.translateX(6))
        val type = ServerCacheManager.getNpc("npc.tormented_demon_1".asRSCM(RSCMType.NPC))!!
        val demon = spawnNpc(tile, type)
        advance(10)
        return demon
    }

    private object SharedWeaponData : AbstractModule() {
        override fun configure() {
            bind(AttackTypes::class.java).`in`(Scopes.SINGLETON)
            bind(AttackStyles::class.java).`in`(Scopes.SINGLETON)
        }
    }

    private class Deps
    @Inject
    constructor(val modifier: NpcHitModifier, private val mapClock: MapClock) {
        fun lastTick(): Int = mapClock.cycle - 1
    }
}
