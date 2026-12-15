package org.rsmod.content.bosses.corp

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.NpcMode
import dev.openrune.types.hunt.HuntType
import dev.openrune.types.hunt.HuntVis
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode

@Execution(ExecutionMode.SAME_THREAD)
class CorpAggressionConfigTest {
    @Test
    fun `corp uses aggressive ranged hunting and the logged attack distance`() {
        val npc = checkNotNull(ServerCacheManager.getNpc("npc.corp_beast".asRSCM()))
        assertEquals(8, npc.huntMode)
        assertEquals(20, npc.huntRange)
        assertEquals(15, npc.attackRange)
        assertEquals(40, npc.maxRange)
        assertEquals(20, npc.wanderRange)
        assertFalse(npc.giveChase)
        val hunt = checkNotNull(ServerCacheManager.getHunt(8))
        assertEquals(HuntType.Player, hunt.type)
        assertEquals(HuntVis.LineOfSight, hunt.checkVis)
        assertEquals(NpcMode.ApPlayer2, hunt.findNewMode)
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}
