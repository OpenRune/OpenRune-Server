package org.rsmod.content.raids.cox.raid

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CoxScalingTest {
    private val tekton = CoxBaseLevels(300, 390, 390, 205, 1, 205)
    private val maxed = CoxScalingInputs(1, 126, 99, 99, challenge = false)

    @Test
    fun `solo maxed raid leaves a monster at its base levels`() {
        val scaled = CoxScaling.scale(tekton, CoxMonsterKind.Tekton, true, maxed)
        assertEquals(300, scaled.hitpoints)
        assertEquals(390, scaled.attack)
        assertEquals(390, scaled.strength)
        assertEquals(205, scaled.defence)
        assertEquals(205, scaled.magic)
        assertEquals(1, scaled.ranged)
    }

    @Test
    fun `hitpoints grow by half for every two raiders`() {
        val hp = (1..6).map { CoxScaling.scale(tekton, CoxMonsterKind.Tekton, true, maxed.copy(size = it)).hitpoints }
        assertEquals(listOf(300, 600, 600, 900, 900, 1200), hp)
    }

    @Test
    fun `offence and defence follow party size`() {
        val scaled = CoxScaling.scale(tekton, CoxMonsterKind.Tekton, true, maxed.copy(size = 5))
        assertEquals(390 * (100 + 2 * 7 + 4) / 100, scaled.attack)
        assertEquals(205 * (100 + 2 + 4 * 7 / 10) / 100, scaled.defence)
    }

    @Test
    fun `low party stats scale a monster down`() {
        val scaled =
            CoxScaling.scale(tekton, CoxMonsterKind.Tekton, true, maxed.copy(maxCombat = 63, maxHitpoints = 10))
        assertEquals(300 * 63 / 126, scaled.hitpoints)
        assertEquals(390 * 59 / 99, scaled.attack)
    }

    @Test
    fun `challenge mode raises tekton's defence by less`() {
        val cm = maxed.copy(challenge = true)
        val solo = CoxScaling.scale(tekton, CoxMonsterKind.Tekton, true, cm)
        assertEquals(450, solo.hitpoints)
        assertEquals(585, solo.attack)
        assertEquals(246, solo.defence)
        val four = CoxScaling.scale(tekton, CoxMonsterKind.Tekton, true, cm.copy(size = 4))
        val defence = 205 * (100 + 1 + 3 * 7 / 10) / 100
        assertEquals(defence + defence * 35 / 100, four.defence)
    }

    @Test
    fun `guardians take their hitpoints from the party's mining`() {
        val guardian = CoxBaseLevels(250, 140, 140, 100, 1, 1)
        val scaled = CoxScaling.scale(guardian, CoxMonsterKind.Guardian, false, maxed.copy(averageMining = 70))
        assertEquals(221, scaled.hitpoints)
    }

    @Test
    fun `scavenger beasts scale as a solo raid's whatever the party`() {
        val beast = CoxBaseLevels(30, 60, 60, 60, 1, 1)
        val party = CoxScaling.scale(beast, CoxMonsterKind.Single, false, maxed.copy(size = 20))
        assertEquals(30, party.hitpoints)
        assertEquals(60, party.attack)
        val weak = CoxScaling.scale(beast, CoxMonsterKind.Single, false, maxed.copy(maxCombat = 3, maxHitpoints = 10))
        assertEquals(14, weak.hitpoints)
        assertEquals(33, weak.attack)
    }

    @Test
    fun `great olm's hitpoints follow its own table`() {
        val olm = CoxBaseLevels(800, 250, 250, 150, 250, 250)
        fun head(size: Int) =
            CoxScaling.scale(olm, CoxMonsterKind.OlmHead, false, maxed.copy(size = size)).hitpoints
        assertEquals(800, head(1))
        assertEquals(1200, head(2))
        assertEquals(1600, head(3))
        assertEquals(2400, head(8))
        val claw = olm.copy(hitpoints = 600)
        val mage = CoxScaling.scale(claw, CoxMonsterKind.OlmMageClaw, true, maxed.copy(size = 2))
        assertEquals(900, mage.hitpoints)
    }

    @Test
    fun `levels of one stay one`() {
        val scaled = CoxScaling.scale(tekton, CoxMonsterKind.Tekton, true, maxed.copy(size = 50))
        assertEquals(1, scaled.ranged)
    }
}
