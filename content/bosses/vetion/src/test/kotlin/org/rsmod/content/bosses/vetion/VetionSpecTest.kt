package org.rsmod.content.bosses.vetion

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.bosses.validation.SpecValidator

class VetionSpecTest {
    @Test
    fun `both lairs build a valid spec`() {
        for (lair in listOf(VETION_LAIR, CALVARION_LAIR)) {
            assertEquals(emptyList<Any>(), SpecValidator.validate(vetionSpec(lair)))
        }
    }
}
