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
import org.rsmod.api.death.PlayerGraveHook
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.raids.tob.party.TobMode
import org.rsmod.content.raids.tob.party.TobParties
import org.rsmod.content.raids.tob.party.TobPartySettings
import org.rsmod.content.raids.tob.raid.TobRetrieval.Companion.tobRetrieval
import org.rsmod.content.raids.tob.raid.TobRetrieval.Companion.tobRetrievalLocked
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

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
    fun GameTestState.`a Normal Mode death loses the unclaimed retrieval items`() =
        runInjectedGameTest(Wipe::class, DeathHooks()) { wipe ->
            wipe.entered(this, TobMode.Normal)
            wipe.stash(player)
            wipe.raids.died(player, player.coords)
            assertTrue(player.tobRetrieval.isEmpty())
            assertEquals(0, player.tobRetrievalLocked)
        }

    @Test
    fun GameTestState.`an Entry Mode death keeps the unclaimed retrieval items`() =
        runInjectedGameTest(Wipe::class, DeathHooks()) { wipe ->
            wipe.entered(this, TobMode.Entry)
            wipe.stash(player)
            wipe.raids.died(player, player.coords)
            assertEquals(1, player.tobRetrieval.count(BODIES.first()))
            assertEquals(1, player.tobRetrievalLocked)
        }

    class Wipe @Inject constructor(val raids: TobRaids, private val parties: TobParties) {
        fun jailed(scope: GameTestScope, mode: TobMode): TobRaid {
            val raid = entered(scope, mode)
            raid.member(scope.player).jailed = true
            return raid
        }

        fun stash(player: Player) {
            player.tobRetrieval[0] = InvObj(BODIES.first(), 1)
            player.tobRetrievalLocked = 1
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
        }
    }

    private companion object {
        const val ARRIVE = 3
        const val SETTLE = 8
        const val KEPT = 3
        const val CARRIED = 2
        const val RETRY = 3
        const val BANDAGES = "obj.tob_bandages"
        const val FILLER = "obj.bronze_dagger"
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
