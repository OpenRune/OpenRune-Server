package org.rsmod.api.stats.plugin.levelup

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.outgoing.sound.MidiJingle
import org.junit.jupiter.api.Test
import org.rsmod.api.death.PlayerDeathCleanupHook
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerDeathOverrideHook
import org.rsmod.api.death.PlayerDeathPlacementHook
import org.rsmod.api.death.PlayerDeathPreDropHook
import org.rsmod.api.death.PlayerDeathStorageHook
import org.rsmod.api.death.PlayerGraveHook
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.api.death.plugin.PlayerDeathScript
import org.rsmod.api.hit.plugin.PlayerHitScript
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.hit.HitType

class LevelUpDeathTest {
    @Test
    fun GameTestState.`hit closes a level-up opened on its cycle and death starts next cycle`() =
        runInjectedGameTest(GameTestScope::class, DeathHooks(), *SCRIPTS) {
            player.setCurrentLevel("stat.hitpoints", HITPOINTS)
            player.statAdvance("stat.attack", XP_TO_LEVEL_2, rate = 1.0, globalRate = 1.0)
            player.queueHit(1, HitType.Typeless, HITPOINTS, NoopPlayerHitModifier)

            advance()
            check(player.hitpoints == 0)
            assertFalse(player.isDelayed)
            assertFalse(player.ui.containsModal(LEVELUP_DISPLAY))
            assertEquals(0, player.vars["varbit.busy"])

            advance()
            assertTrue(player.isDelayed)
        }

    @Test
    fun GameTestState.`level-up gained on the killing cycle does not hold off death`() =
        runInjectedGameTest(GameTestScope::class, DeathHooks(), *SCRIPTS) {
            player.setCurrentLevel("stat.hitpoints", HITPOINTS)
            player.queueHit(1, HitType.Typeless, HITPOINTS, NoopPlayerHitModifier)

            advance()
            check(player.hitpoints == 0)
            player.statAdvance("stat.attack", XP_TO_LEVEL_2, rate = 1.0, globalRate = 1.0)

            advance()
            assertTrue(player.isDelayed)
        }

    @Test
    fun GameTestState.`hit clears busy while interrupting an open level-up`() =
        runInjectedGameTest(GameTestScope::class, DeathHooks(), *SCRIPTS) {
            player.setCurrentLevel("stat.hitpoints", HITPOINTS)
            player.statAdvance("stat.attack", XP_TO_LEVEL_2, rate = 1.0, globalRate = 1.0)
            advance()
            assertTrue(player.ui.containsModal(LEVELUP_DISPLAY))
            assertEquals(1, player.vars["varbit.busy"])

            player.queueHit(1, HitType.Typeless, 1, NoopPlayerHitModifier)
            advance()
            assertFalse(player.ui.containsModal(LEVELUP_DISPLAY))
            assertEquals(0, player.vars["varbit.busy"])
        }

    @Test
    fun GameTestState.`two lethal hits during a level-up play the death jingle once`() =
        runInjectedGameTest(GameTestScope::class, DeathHooks(), *SCRIPTS) {
            player.setCurrentLevel("stat.hitpoints", HITPOINTS)
            player.statAdvance("stat.attack", XP_TO_LEVEL_2, rate = 1.0, globalRate = 1.0)
            repeat(2) { player.queueHit(1, HitType.Typeless, HITPOINTS, NoopPlayerHitModifier) }
            advance()
            assertEquals(0, player.hitpoints)

            val jingles = mutableListOf<MidiJingle>()
            repeat(10) {
                advance()
                jingles += client.filterIsInstance<MidiJingle>()
            }

            assertEquals(1, player.vars["varp.tracking_deaths"])
            val deathJingleId = "jingle.death2".asRSCM(RSCMType.JINGLE)
            assertEquals(listOf(deathJingleId to 4_718), jingles.map { it.id to it.lengthInMillis })
        }

    private class DeathHooks : AbstractModule() {
        override fun configure() {
            install(EveryLevelPopups())
            Multibinder.newSetBinder(binder(), PlayerDeathHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathPlacementHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathCleanupHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathPreDropHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathOverrideHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerRespawnHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathStorageHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerGraveHook::class.java)
        }
    }

    private companion object {
        const val HITPOINTS = 5
        const val XP_TO_LEVEL_2 = 83.0
        const val LEVELUP_DISPLAY = "interface.levelup_display"
        val SCRIPTS =
            arrayOf(PlayerHitScript::class, PlayerDeathScript::class, LevelUpScript::class)
    }
}
