package org.rsmod.api.combat.formulas

import dev.openrune.ServerCacheManager
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.formulas.attributes.CombatNpcAttributes
import org.rsmod.api.combat.formulas.attributes.collector.CombatNpcAttributeCollector
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid

@ResourceLock("ServerCacheManager")
class CombatNpcAttributeCollectorTest {
    @ParameterizedTest
    @CsvSource("25, 101, true", "25, 100, false", "26, 101, false", "536870912, 2147483647, false")
    fun `quarter health uses a strict threshold without rounding or overflow`(
        currentHp: Int,
        maxHp: Int,
        expected: Boolean,
    ) {
        val type = checkNotNull(ServerCacheManager.getNpc("npc.bob"))
        val attributes = CombatNpcAttributeCollector().collect(type, null, currentHp, maxHp, false)
        assertEquals(expected, CombatNpcAttributes.QuarterHealth in attributes)
    }

    @Test
    fun `an awakened boss gives no slayer task bonus`() {
        val type = checkNotNull(ServerCacheManager.getNpc("npc.vardorvis"))
        val boss = Npc(type, CoordGrid(0, 50, 50, 0, 0))
        fun onTask() =
            CombatNpcAttributes.SlayerTask in
                CombatNpcAttributeCollector().collect(type, boss, 100, 100, true)

        assertTrue(onTask())
        boss.vars["varn.awakened_state"] = 1
        assertFalse(onTask())
    }

    private companion object {
        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision =
                Files.readAllLines(Path.of("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
