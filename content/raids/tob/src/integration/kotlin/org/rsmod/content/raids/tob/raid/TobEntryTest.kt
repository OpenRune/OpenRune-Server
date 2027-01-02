package org.rsmod.content.raids.tob.raid

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.PlayerGraveHook
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.raids.tob.party.TobParties
import org.rsmod.content.raids.tob.party.TobPartySettings

@Execution(ExecutionMode.SAME_THREAD)
class TobEntryTest {
    @Test
    fun GameTestState.`the leader opens the Theatre`() =
        runInjectedGameTest(Entry::class, DeathHooks()) { it.begin(this) }

    class Entry @Inject constructor(private val raids: TobRaids, private val parties: TobParties) {
        fun begin(scope: GameTestScope) {
            val leader = scope.player
            val party = parties.create(leader, TobPartySettings(), 0)
            assertNotNull(party)
            val result = raids.begin(leader, party!!)
            assertTrue(result is InstanceManager.Result.Created, "$result")
            assertNotNull(raids.of(party))
        }
    }

    private class DeathHooks : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), PlayerGraveHook::class.java)
        }
    }
}
