package org.rsmod.content.bosses.doom

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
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
    fun `post-emerge rock throw and volatile earth preserve full rock throw attack delay`() {
        for (delve in DoomDelve.LEVELS.filter { it.hasBurrow }) {
            val delays = doomSpec(delve).abilityAttackDelays
            val combined = delays.getValue("post_emerge_rock") + delays.getValue("volatile_earth")
            assertEquals(delays.getValue("rock_throw"), combined)
        }
    }

    @Test
    fun `burrow delves keep the pre-shockwave attack count after post-emerge volatile earth`() {
        val baseChargeDelay = DoomShockwave.chargeDelay(DoomDelve.of(1))
        for (delve in DoomDelve.LEVELS.filter { it.hasBurrow }) {
            val delays = doomSpec(delve).abilityAttackDelays
            val emergeTick = delays.getValue("post_emerge_rock")
            val firstAttack = emergeTick + delays.getValue("volatile_earth")
            val chargeTick = emergeTick + DoomShockwave.chargeDelay(delve)
            val attacks = attackTicks(firstAttack, delve.attackSpeed, chargeTick)
            val baseFirst = emergeTick + DoomShockwave.PRE_SHOCKWAVE_ROCK_THROW_DELAY
            val baseCharge = emergeTick + baseChargeDelay
            assertEquals(attackTicks(baseFirst, delve.attackSpeed, baseCharge).size, attacks.size)
            assertEquals(delays.getValue("rock_throw"), firstAttack)
            assertEquals(firstAttack, attacks.first())
            assertTrue(attacks.last() < chargeTick)
        }
    }

    @Test
    fun `delve eight post-emerge standards attack at twelve sixteen and twenty before charge`() {
        val delve = DoomDelve.of(8)
        val delays = doomSpec(delve).abilityAttackDelays
        val emergeTick = delays.getValue("post_emerge_rock")
        val firstAttack = emergeTick + delays.getValue("volatile_earth")
        val chargeTick = emergeTick + DoomShockwave.chargeDelay(delve)
        assertEquals(12, firstAttack)
        assertEquals(22, chargeTick)
        assertEquals(listOf(12, 16, 20), attackTicks(firstAttack, delve.attackSpeed, chargeTick))
    }

    private fun attackTicks(first: Int, speed: Int, chargeTick: Int): List<Int> =
        generateSequence(first) { it + speed }.takeWhile { it < chargeTick }.toList()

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
