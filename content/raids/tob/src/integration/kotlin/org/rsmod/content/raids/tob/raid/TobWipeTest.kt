package org.rsmod.content.raids.tob.raid

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.PlayerDeathCleanupHook
import org.rsmod.api.death.PlayerGraveHook
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.raids.toa.raid.ToaRetrievalDeathHook
import org.rsmod.content.raids.tob.party.TobMode
import org.rsmod.content.raids.tob.party.TobParties
import org.rsmod.content.raids.tob.party.TobPartySettings
import org.rsmod.content.raids.tob.raid.TobRetrieval.Companion.tobRetrieval
import org.rsmod.content.raids.tob.raid.TobRetrieval.Companion.tobRetrievalLocked
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

private var Player.toaRetrievalLocked by intVarp("varp.toa_retrieval_locked")
private val Player.toaRetrieval: Inventory
    get() = invMap.getOrPut("inv.toa_retrieval")
private val Player.grave: Inventory
    get() = invMap.getOrPut("inv.gravestone")

@Execution(ExecutionMode.SAME_THREAD)
class TobWipeTest {
    @Test
    fun GameTestState.`two pending wipe checks store the items once`() =
        runInjectedGameTest(Wipe::class, DeathHooks()) { wipe ->
            val raid = wipe.jailed(this, TobMode.Normal)
            BODIES.reversed().forEachIndexed { slot, obj -> player.inv[slot] = InvObj(obj, 1) }
            wipe.raids.checkWipe(raid)
            wipe.raids.checkWipe(raid)
            advance(SETTLE)

            for (obj in BODIES.drop(KEPT)) assertEquals(1, player.tobRetrieval.count(obj), obj)
            for (obj in BODIES) {
                assertEquals(1, player.inv.count(obj) + player.tobRetrieval.count(obj), obj)
            }
            assertEquals(1, player.tobRetrievalLocked)
        }

    @Test
    fun GameTestState.`an Entry Mode retry adds three bandages to those carried`() =
        runInjectedGameTest(Wipe::class, DeathHooks()) { wipe ->
            val raid = wipe.jailed(this, TobMode.Entry)
            repeat(CARRIED) { player.inv[it] = InvObj(BANDAGES, 1) }
            wipe.raids.checkWipe(raid)
            advance(SETTLE)
            assertEquals(CARRIED + RETRY, player.inv.count(BANDAGES))
        }

    @Test
    fun GameTestState.`an Entry Mode retry adds only the bandages that fit`() =
        runInjectedGameTest(Wipe::class, DeathHooks()) { wipe ->
            val raid = wipe.jailed(this, TobMode.Entry)
            for (slot in 0 until player.inv.size - 1) player.inv[slot] = InvObj(FILLER, 1)
            wipe.raids.checkWipe(raid)
            advance(SETTLE)
            assertEquals(1, player.inv.count(BANDAGES))
            assertEquals(player.inv.size - 1, player.inv.count(FILLER))
        }

    @Test
    fun GameTestState.`a Normal Mode death loses every raid's retrieval items but not an ordinary grave`() =
        runInjectedGameTest(Wipe::class, DeathHooks()) { wipe ->
            wipe.entered(this, TobMode.Normal)
            wipe.stash(player)
            wipe.die(this)
            assertTrue(player.tobRetrieval.isEmpty())
            assertEquals(0, player.tobRetrievalLocked)
            assertTrue(player.toaRetrieval.isEmpty())
            assertEquals(0, player.toaRetrievalLocked)
            assertEquals(1, player.grave.count(GRAVE_ITEM))
        }

    @Test
    fun GameTestState.`an Entry Mode death keeps every raid's retrieval items and an ordinary grave`() =
        runInjectedGameTest(Wipe::class, DeathHooks()) { wipe ->
            wipe.entered(this, TobMode.Entry)
            wipe.stash(player)
            wipe.die(this)
            assertEquals(1, player.tobRetrieval.count(BODIES.first()))
            assertEquals(1, player.tobRetrievalLocked)
            assertEquals(1, player.toaRetrieval.count(BODIES.last()))
            assertEquals(1, player.toaRetrievalLocked)
            assertEquals(1, player.grave.count(GRAVE_ITEM))
        }

    class Wipe
    @Inject
    constructor(
        val raids: TobRaids,
        private val parties: TobParties,
        private val death: TobDeathOverrideHook,
    ) {
        fun die(scope: GameTestScope) {
            with(scope) { player.withProtectedAccess { with(death) { override() } } }
            scope.advance(DEATH_TICKS)
        }

        fun jailed(scope: GameTestScope, mode: TobMode): TobRaid {
            val raid = entered(scope, mode)
            raid.member(scope.player).jailed = true
            return raid
        }

        fun stash(player: Player) {
            player.tobRetrieval[0] = InvObj(BODIES.first(), 1)
            player.tobRetrievalLocked = 1
            player.toaRetrieval[0] = InvObj(BODIES.last(), 1)
            player.toaRetrievalLocked = 1
            player.grave[0] = InvObj(GRAVE_ITEM, 1)
        }

        fun entered(scope: GameTestScope, mode: TobMode): TobRaid {
            val player = scope.player
            val party = parties.create(player, TobPartySettings(mode = mode), 0)
            assertNotNull(party)
            val result = raids.begin(player, party!!)
            assertTrue(result is InstanceManager.Result.Created, "$result")
            val raid = raids.of(party)
            assertNotNull(raid)
            raids.entered(player, raid!!)
            scope.advance(ARRIVE)
            val member = raid.member(player)
            assertEquals(raid.room, member.room)
            return raid
        }
    }

    private class DeathHooks : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), PlayerGraveHook::class.java)
            val cleanup = Multibinder.newSetBinder(binder(), PlayerDeathCleanupHook::class.java)
            cleanup.addBinding().to(TobRetrievalDeathHook::class.java)
            cleanup.addBinding().to(ToaRetrievalDeathHook::class.java)
        }
    }

    private companion object {
        const val ARRIVE = 3
        const val DEATH_TICKS = 8
        const val SETTLE = 8
        const val KEPT = 3
        const val CARRIED = 2
        const val RETRY = 3
        const val BANDAGES = "obj.tob_bandages"
        const val FILLER = "obj.bronze_dagger"
        const val GRAVE_ITEM = "obj.abyssal_whip"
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
