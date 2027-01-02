package org.rsmod.content.raids.cox.raid

import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.raids.cox.layout.CoxLayoutPool
import org.rsmod.content.raids.cox.party.CoxParties
import org.rsmod.content.raids.cox.party.CoxPartySettings

@Execution(ExecutionMode.SAME_THREAD)
class CoxEntryTest {
    @Test
    fun GameTestState.`entering builds a small raid`() =
        runInjectedGameTest(Entry::class) { it.enter(this, CoxLayoutPool.Small) }

    @Test
    fun GameTestState.`entering builds a large raid`() =
        runInjectedGameTest(Entry::class) { it.enter(this, CoxLayoutPool.Large) }

    @Test
    fun GameTestState.`entering builds a full raid`() =
        runInjectedGameTest(Entry::class) { it.enter(this, CoxLayoutPool.Full) }

    @Test
    fun GameTestState.`cancelling before anyone is admitted releases the instance`() =
        runInjectedGameTest(Entry::class) { it.cancelBeforeAdmission(this) }

    class Entry @Inject constructor(private val raids: CoxRaids, private val parties: CoxParties) {
        fun enter(scope: GameTestScope, pool: CoxLayoutPool) {
            val leader = scope.player
            val party = parties.create(leader, CoxPartySettings(pool = pool), 0)
            assertNotNull(party)
            assertNull(raids.enter(leader, party!!))
            assertNotNull(raids.of(party))
        }

        fun cancelBeforeAdmission(scope: GameTestScope) {
            val leader = scope.player
            val party = parties.create(leader, CoxPartySettings(pool = CoxLayoutPool.Small), 0)
            assertNotNull(party)
            assertNull(raids.enter(leader, party!!))
            val raid = raids.of(party)
            assertNotNull(raid)
            val sessionId = raid!!.session.id
            raids.destroy(raid, null)
            scope.advance(10)
            assertNull(raids.manager.sessionForId(sessionId))
            assertNull(raids.manager.sessionForPlayer(leader))
            assertFalse(raid.has(leader))
        }
    }
}
