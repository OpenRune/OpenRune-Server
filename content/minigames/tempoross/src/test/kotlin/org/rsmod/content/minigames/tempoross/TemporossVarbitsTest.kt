package org.rsmod.content.minigames.tempoross

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class TemporossVarbitsTest {
    @Test
    fun `custom harpoon toggle and ca varps are packed`() {
        assertNotNull(
            ServerCacheManager.getVarbit("varbit.fishing_infernal_disabled".asRSCM(RSCMType.VARBIT)),
        )
        assertNotNull(
            ServerCacheManager.getVarp("varp.fishing_infernal_disabled".asRSCM(RSCMType.VARP)),
        )
        assertNotNull(
            ServerCacheManager.getVarp("varp.tempoross_ca_tasks".asRSCM(RSCMType.VARP)),
        )
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}
