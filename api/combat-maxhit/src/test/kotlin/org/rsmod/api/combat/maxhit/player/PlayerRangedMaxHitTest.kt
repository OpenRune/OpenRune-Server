package org.rsmod.api.combat.maxhit.player

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class PlayerRangedMaxHitTest {
    @Test
    fun `elite void retains half-percent bonus in ranged max hit`() {
        val effectiveRanged =
            PlayerRangedMaxHit.calculateEffectiveRanged(
                visibleRangedLvl = 99,
                styleBonus = 8,
                prayerBonus = 1.23,
                voidBonus = 1.125,
            )

        val maxHit = PlayerRangedMaxHit.calculateBaseDamage(effectiveRanged, rangedStrengthBonus = 53)
        assertEquals(27, maxHit)
    }
}
