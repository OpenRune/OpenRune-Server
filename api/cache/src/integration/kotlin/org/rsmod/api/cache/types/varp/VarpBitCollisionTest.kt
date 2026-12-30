package org.rsmod.api.cache.types.varp

import dev.openrune.ServerCacheManager
import dev.openrune.gamevals.GameValMaxIdManifest
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.VarplayerCollisions
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.testing.GameTestState

class VarpBitCollisionTest {
    @Test
    fun GameTestState.`custom varbits do not share bits with other varbits`() = runBasicGameTest {
        val maxCacheId = GameValMaxIdManifest.load(File(".")).maxIds.getValue("varbit")
        val varps = ServerCacheManager.getVarps().values
        val varbits = ServerCacheManager.getVarbits().values.sortedBy { it.id }

        val collisions =
            VarplayerCollisions.detect(varps, varbits)
                .filter { it.varbit.id > maxCacheId }
                .map { RSCM.getReverseMapping(RSCMType.VARBIT, it.varbit.id) }
        assertEquals(INTENDED_OVERLAPS, collisions)
    }

    private companion object {
        /** Covers all repair flags of the dwarf cannon at once. */
        private val INTENDED_OVERLAPS = listOf("varbit.dwarf_cannon_repairs")
    }
}
