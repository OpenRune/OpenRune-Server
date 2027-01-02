package org.rsmod.content.raids.cox.raid

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.raids.cox.layout.CoxLayoutPool
import org.rsmod.content.raids.cox.party.CoxParties
import org.rsmod.content.raids.cox.party.CoxPartySettings
import org.rsmod.content.raids.cox.rooms.CoxLyingToolHook
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape

@Execution(ExecutionMode.SAME_THREAD)
class CoxLyingToolTest {
    @Test
    fun GameTestState.`the shared tinderbox is only the raid's inside the raid`() =
        runInjectedGameTest(Tools::class) { tools ->
            val type = checkNotNull(ServerCacheManager.getObject(TINDERBOX_LOC.asRSCM(RSCMType.LOC)))
            val entity = LocEntity(type.id, LocShape.CentrepieceStraight.id, LocAngle.West.id)
            fun tinderbox() = BoundLocInfo(LocInfo(layer = 2, coords = player.coords, entity = entity), type)
            assertFalse(tools.hook.claims(player, tinderbox(), InteractionOp.Op1))

            val party = tools.parties.create(player, CoxPartySettings(pool = CoxLayoutPool.Small), 0)
            assertNull(tools.raids.enter(player, party!!))
            advance(ENTRY_TICKS)
            assertNotNull(tools.raids.inside(player))
            assertTrue(tools.hook.claims(player, tinderbox(), InteractionOp.Op1))

            player.inv.fillNulls()
            player.withProtectedAccess { with(tools.hook) { op(tinderbox(), InteractionOp.Op1) } }
            advance(2)
            assertEquals(1, player.inv.count(TINDERBOX))
        }

    class Tools
    @Inject
    constructor(val hook: CoxLyingToolHook, val raids: CoxRaids, val parties: CoxParties)

    private companion object {
        const val TINDERBOX_LOC = "loc.raids_icedemon_tinderbox"
        const val TINDERBOX = "obj.tinderbox"
        const val ENTRY_TICKS = 20
    }
}
