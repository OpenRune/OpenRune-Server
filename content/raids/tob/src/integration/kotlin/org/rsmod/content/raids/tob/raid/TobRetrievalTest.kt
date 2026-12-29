package org.rsmod.content.raids.tob.raid

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import com.google.inject.multibindings.Multibinder
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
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
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.stat.statRestoreAll
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.raids.tob.raid.TobRetrieval.Companion.tobRetrieval
import org.rsmod.content.raids.tob.raid.TobRetrieval.Companion.tobRetrievalLocked
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class TobRetrievalTest {
    @Test
    fun GameTestState.`a wipe keeps the three most valuable items and stores the rest`() =
        runInjectedGameTest(Retrieval::class, DeathHooks()) { retrieval ->
            carry(player)
            assertTrue(retrieval.store.store(player, protectItem = false))
            assertEquals(3, player.inv.count { it != null })
            for (obj in BODIES.take(3)) assertEquals(1, player.inv.count(obj))
            for (obj in BODIES.drop(3)) assertEquals(1, player.tobRetrieval.count(obj))
            assertEquals(1, player.tobRetrievalLocked)
            assertEveryItemOnce(player)
        }

    @Test
    fun GameTestState.`protect item keeps a fourth item`() =
        runInjectedGameTest(Retrieval::class, DeathHooks()) { retrieval ->
            carry(player)
            retrieval.store.store(player, protectItem = true)
            assertEquals(4, player.inv.count { it != null })
            assertEveryItemOnce(player)
        }

    @Test
    fun GameTestState.`claiming needs the fee and then moves each item once`() =
        runInjectedGameTest(Retrieval::class, DeathHooks()) { retrieval ->
            carry(player)
            retrieval.store.store(player, protectItem = false)
            assertTrue(!retrieval.unlock(this, player))
            assertEquals(1, player.tobRetrievalLocked)

            player.invMap.getOrPut(BANK)[0] = InvObj(COINS, TobRetrieval.FEE)
            assertTrue(retrieval.unlock(this, player))
            assertEquals(0, player.invMap.getOrPut(BANK).count(COINS))
            assertEquals(0, player.tobRetrievalLocked)

            retrieval.takeAll(this, player)
            retrieval.takeAll(this, player)
            assertTrue(player.tobRetrieval.isEmpty())
            assertEveryItemOnce(player)
        }

    @Test
    fun GameTestState.`a full backpack leaves the rest in the chest`() =
        runInjectedGameTest(Retrieval::class, DeathHooks()) { retrieval ->
            carry(player)
            retrieval.store.store(player, protectItem = false)
            player.tobRetrievalLocked = 0
            for (slot in 3 until player.inv.size - 1) player.inv[slot] = InvObj(FILLER, 1)
            retrieval.takeAll(this, player)
            assertEquals(2, player.tobRetrieval.count { it != null })
            assertEveryItemOnce(player)
        }

    @Test
    fun GameTestState.`an unsafe death before claiming loses the stored items`() =
        runInjectedGameTest(Deaths::class, DeathCleanup(), *DEATH_SCRIPTS) { deaths ->
            carry(player)
            deaths.store.store(player, protectItem = false)
            deaths.die(this)
            assertTrue(player.tobRetrieval.isEmpty())
            assertEquals(0, player.tobRetrievalLocked)
        }

    @Test
    fun GameTestState.`a safe death keeps the stored items`() =
        runInjectedGameTest(Deaths::class, DeathCleanup(), *DEATH_SCRIPTS) { deaths ->
            carry(player)
            deaths.store.store(player, protectItem = false)
            deaths.safe.enabled = true
            deaths.die(this)
            assertEquals(1, deaths.safe.deaths)
            for (obj in BODIES.drop(3)) assertEquals(1, player.tobRetrieval.count(obj))
            assertEquals(1, player.tobRetrievalLocked)
        }

    private fun carry(player: Player) {
        BODIES.reversed().forEachIndexed { slot, obj -> player.inv[slot] = InvObj(obj, 1) }
    }

    private fun assertEveryItemOnce(player: Player) {
        for (obj in BODIES) {
            assertEquals(1, player.inv.count(obj) + player.tobRetrieval.count(obj), obj)
        }
    }

    class Retrieval
    @Inject
    constructor(val store: TobRetrieval, private val script: TobRetrievalScript) {
        fun unlock(scope: GameTestScope, player: Player): Boolean {
            var unlocked = false
            with(scope) { player.withProtectedAccess { unlocked = with(script) { unlock() } } }
            return unlocked
        }

        fun takeAll(scope: GameTestScope, player: Player) {
            with(scope) { player.withProtectedAccess { with(script) { takeAll() } } }
        }
    }

    class Deaths @Inject constructor(val store: TobRetrieval, val safe: SafeDeath) {
        fun die(scope: GameTestScope) {
            val player = scope.player
            player.queueHit(1, HitType.Typeless, player.hitpoints, NoopPlayerHitModifier)
            scope.advance(DEATH_TICKS)
        }
    }

    /** A minigame-style death that keeps everything, as the safe areas override it. */
    class SafeDeath : PlayerDeathOverrideHook {
        var enabled = false
        var deaths = 0

        override suspend fun ProtectedAccess.override(): Boolean {
            if (!enabled) return false
            deaths++
            player.statRestoreAll(listOf(HITPOINTS))
            return true
        }
    }

    private class DeathCleanup : AbstractModule() {
        override fun configure() {
            bind(SafeDeath::class.java).`in`(Scopes.SINGLETON)
            Multibinder.newSetBinder(binder(), PlayerGraveHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathPlacementHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathPreDropHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathStorageHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerRespawnHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathCleanupHook::class.java)
                .addBinding()
                .to(TobRetrievalDeathHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathOverrideHook::class.java)
                .addBinding()
                .to(SafeDeath::class.java)
        }
    }

    private class DeathHooks : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), PlayerGraveHook::class.java)
        }
    }

    private companion object {
        const val BANK = "inv.bank"
        const val COINS = "obj.coins"
        const val FILLER = "obj.bronze_dagger"
        const val HITPOINTS = "stat.hitpoints"
        const val DEATH_TICKS = 12
        val DEATH_SCRIPTS = arrayOf(PlayerHitScript::class, PlayerDeathScript::class)
        val BODIES =
            listOf(
                "obj.rune_platebody",
                "obj.adamant_platebody",
                "obj.mithril_platebody",
                "obj.steel_platebody",
                "obj.iron_platebody",
                "obj.bronze_platebody",
            )
    }
}
