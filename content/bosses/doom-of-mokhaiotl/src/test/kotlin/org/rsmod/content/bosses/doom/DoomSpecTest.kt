package org.rsmod.content.bosses.doom

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.validation.SpecValidator

class DoomSpecTest {
    @Test
    fun `every delve level builds a valid spec`() {
        val specs = DoomDelve.LEVELS.map(::doomSpec)
        assertTrue(SpecValidator.validateAll(specs).isEmpty())
    }

    @Test
    fun `rock throws take two attack slots, three for a double throw`() {
        for (delve in DoomDelve.LEVELS) {
            val slots = if (delve.doubleRockThrow) 3 else 2
            assertEquals(delve.attackSpeed * slots, doomSpec(delve).abilityAttackDelays["rock_throw"])
        }
    }

    @Test
    fun `only delve three and deeper have the shield phase`() {
        for (delve in DoomDelve.LEVELS) {
            assertEquals(delve.level >= 3, DoomShield.PHASE in doomSpec(delve).phases)
        }
    }

    @Test
    fun `only level five has burrow phases`() {
        for (delve in DoomDelve.LEVELS) {
            val phases = doomSpec(delve).phases
            assertEquals(delve.level >= 5, DoomCar.ENTRY_PHASE in phases)
            assertEquals(delve.level >= 5, DoomCar.PHASE in phases)
        }
    }

    @Test
    fun `the burrow animation keeps the shielded form`() {
        for (delve in DoomDelve.LEVELS.filter { it.hasBurrow }) {
            val phases = doomSpec(delve).phases
            assertNull(phases.getValue(DoomCar.ENTRY_PHASE).transmog)
            assertEquals(DoomNpcs.BURROWED, phases.getValue(DoomCar.PHASE).transmog)
        }
    }

    @Test
    fun `the charge bar is hidden with an empty one-cycle bar, not removed`() {
        assertEquals(Effect.Headbar(DoomCharge.CHARGE_BAR, fromPercent = 0, toPercent = 0, cycles = 1), DoomCharge.hideBar)
        for (delve in DoomDelve.LEVELS.filter { it.hasBurrow }) {
            val emerge = (doomSpec(delve).abilities.getValue(DoomCar.EMERGE_ABILITY) as Effect.Sequence).effects
            assertTrue(DoomCharge.hideBar in emerge)
            assertTrue(emerge.none { it is Effect.ClearHeadbar })
        }
    }

    @Test
    fun `fight is the opening phase`() {
        for (delve in DoomDelve.LEVELS) {
            assertEquals(FIGHT_PHASE, doomSpec(delve).phases.keys.first())
        }
    }

    @Test
    fun `delve levels are contiguous from one`() {
        assertEquals((1..DoomDelve.DEEP_LEVEL).toList(), DoomDelve.LEVELS.map { it.level })
    }
}
