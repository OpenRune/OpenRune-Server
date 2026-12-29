package org.rsmod.api.cache.types.varn

import dev.openrune.ServerCacheManager
import dev.openrune.types.util.VarnpcCollisions
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.testing.GameTestState

class VarnBitCollisionTest {
    @Test
    fun GameTestState.`detect varnbit children collisions`() = runBasicGameTest {
        val varns = ServerCacheManager.getVarns().filterValues { it.bitProtect }
        val varnbits =
            (0..MAX_ID).mapNotNull(ServerCacheManager::getVarnBit).filter { it.baseVar.id in varns }

        val collisions = VarnpcCollisions.detect(varns.values, varnbits)
        assertEquals(emptyList<VarnpcCollisions.Error>(), collisions.take(50))
    }

    private companion object {
        private const val MAX_ID = 65535
    }
}
