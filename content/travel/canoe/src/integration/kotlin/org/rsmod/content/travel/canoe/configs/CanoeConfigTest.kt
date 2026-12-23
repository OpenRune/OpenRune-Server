package org.rsmod.content.travel.canoe.configs

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.enums.CanoeShapingAxeEnums.canoe_shaping_axe_anims
import org.rsmod.api.enums.CanoeShapingAxeEnums.canoe_shaping_axe_rates
import org.rsmod.api.enums.NamedEnums.canoe_station_axe_rates
import org.rsmod.api.testing.GameTestState

class CanoeConfigTest {
    @Test
    fun GameTestState.`every axe can fell the station tree and shape a canoe`() = runBasicGameTest {
        val axes =
            ServerCacheManager.getItems().values
                .filter { it.isContentType("content.woodcutting_axe") }
                .map { it.gameval }
                .filter { it !in GAUNTLET_AXES }
        val known =
            listOf(canoe_station_axe_rates, canoe_shaping_axe_rates, canoe_shaping_axe_anims)
                .map { enum -> enum.map { it.key.gameval }.toSet() }
        assertEquals(emptyList<String>(), axes.filter { axe -> known.any { axe !in it } })
    }

    private companion object {
        val GAUNTLET_AXES = setOf("obj.gauntlet_axe", "obj.gauntlet_axe_hm")
    }
}
