package org.rsmod.content.interfaces.combat.tab.configs

import dev.openrune.util.WeaponCategory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.enums.NamedEnums.weapon_last_stance_varbits
import org.rsmod.api.testing.GameTestState

class CombatTabConfigTest {
    @Test
    fun GameTestState.`ensure all weapon categories have a stance-save varbit`() =
        runBasicGameTest {
            val missing = WeaponCategory.entries.filter { it.id !in weapon_last_stance_varbits.keys }
            assertEquals(emptyList<WeaponCategory>(), missing) {
                "Found missing weapon categories in `weapon_last_stance_varbits` enum:"
            }
        }
}
