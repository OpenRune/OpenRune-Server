package org.rsmod.content.minigames.tempoross

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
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

    @Test
    fun `doomsayer shantay toggle is component 583 55`() {
        val component = ServerCacheManager.fromComponent(38207543)
        assertNotNull(component)
        assertEquals(583, component.interfaceId)
        assertEquals(55, component.component)
    }

    @Test
    fun `desert elite diary bypass varbit is packed`() {
        val varbit =
            checkNotNull(
                ServerCacheManager.getVarbit(
                    "varbit.desert_diary_elite_complete".asRSCM(RSCMType.VARBIT),
                ),
            )
        assertEquals(4486, varbit.id)
    }

    @Test
    fun `desert achievement diary varp is packed`() {
        val varp =
            checkNotNull(
                ServerCacheManager.getVarp(
                    "varp.desert_achievement_diary".asRSCM(RSCMType.VARP),
                ),
            )
        assertEquals(1198, varp.id)
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}
