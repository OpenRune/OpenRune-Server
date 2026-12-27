package org.rsmod.content.other.special.attacks.melee

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class AncientGodswordSpecialAttackTest {
    @ParameterizedTest
    @CsvSource(
        "167, false, 25, 25",
        "166, false, 25, 24",
        "100, false, 25, 15",
        "100, false, 10, 10",
        "99, true, 25, 14",
        "99, true, 8, 8",
        "10, true, 25, 1",
        "200, false, 0, 0",
    )
    fun `heal is 15 percent of max hp capped and limited by sacrifice damage`(
        maxHp: Int,
        player: Boolean,
        damage: Int,
        expected: Int,
    ) {
        assertEquals(expected, bloodSacrificeHeal(maxHp, player, damage))
    }

    @Test
    fun `player heal cap is 15 even above 99 max hp`() {
        assertEquals(15, bloodSacrificeHeal(120, targetIsPlayer = true, damageDealt = 25))
    }
}
