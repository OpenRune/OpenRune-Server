package org.rsmod.content.bosses.doom

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.bosses.runtime.BossEncounter
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc

@Execution(ExecutionMode.SAME_THREAD)
class DoomRotationTest {
    @Test
    fun `level five waits for its first shield instead of the old timed shockwave`() {
        val encounter = encounter(5)
        encounter.npc.vars[DoomVarns.FIGHT_TICKS] = 200
        encounter.npc.vars[DoomVarns.ATTACKS] = 10
        assertNull(encounter.selectPriorityAbility(200, null))
        encounter.npc.hitpoints = 468
        assertEquals("start_shield", encounter.selectPriorityAbility(200, null))
    }

    @Test
    fun `levels one to four keep the timed shockwave`() {
        for (level in 1..4) {
            val encounter = encounter(level)
            encounter.npc.vars[DoomVarns.FIGHT_TICKS] = 200
            assertEquals("volatile_earth", encounter.selectPriorityAbility(200, null))
        }
    }

    @Test
    fun `shield repeats after two post shockwave attacks even above the initial hp threshold`() {
        val encounter = encounter(5)
        repeat(3) { cycle ->
            encounter.transitionTo(FIGHT_PHASE, cycle * 100)
            encounter.npc.vars[DoomVarns.ROTATION_STEP] = DoomCar.POST_SHOCKWAVE
            encounter.npc.vars[DoomVarns.STEP_ATTACKS] = 0
            assertNull(encounter.selectPriorityAbility(cycle * 100, null))
            encounter.npc.vars[DoomVarns.STEP_ATTACKS] = 1
            assertNull(encounter.selectPriorityAbility(cycle * 100 + 10, null))
            encounter.npc.vars[DoomVarns.STEP_ATTACKS] = 2
            assertEquals("start_shield", encounter.selectPriorityAbility(cycle * 100 + 15, null))
            encounter.transitionTo(DoomShield.PHASE, cycle * 100 + 15)
            assertNull(encounter.selectPriorityAbility(cycle * 100 + 20, null))
        }
    }

    @Test
    fun `low hp after emergence does not skip straight into another shield`() {
        val encounter = encounter(5)
        encounter.npc.hitpoints = 100
        encounter.npc.vars[DoomVarns.ATTACKS] = 20
        encounter.npc.vars[DoomVarns.ROTATION_STEP] = DoomCar.POST_EMERGE
        assertNull(encounter.selectPriorityAbility(200, null))
    }

    @Test
    fun `a fourth standard in a row never happens and a rock right after a rock is rare`() {
        for (level in listOf(1, 5, 8, 9)) {
            val encounter = encounter(level)
            val selector = encounter.currentPhase!!.selector
            encounter.npc.vars[DoomVarns.STANDARDS] = DoomRotation.MAX_STANDARDS
            repeat(200) { assertEquals("rock_throw", encounter.selectAbility(selector, it, null)) }
            rock(encounter.npc)
            val rocks = (200 until 2200).count { encounter.selectAbility(selector, it, null) == "rock_throw" }
            assertTrue(rocks in 30..150, "rocks right after a rock: $rocks of 2000")
        }
    }

    @Test
    fun `rock chance by standards since the last rock follows the recorded rates`() {
        assertEquals(listOf(5, 30, 75, 100), (0..3).map { DoomRotation.rockPercent(it, fresh = false) })
        assertEquals(listOf(30, 50, 75, 100), (0..3).map { DoomRotation.rockPercent(it, fresh = true) })
        val encounter = encounter(8)
        val selector = encounter.currentPhase!!.selector
        var tick = 0
        fun rockShare(): Int = (0 until 4000).count { encounter.selectAbility(selector, tick++, null) == "rock_throw" } / 40
        fun assertShare(expected: Int) = rockShare().let { assertTrue(it in expected - 5..expected + 5, "rock share $it, expected about $expected") }
        assertShare(30)
        encounter.npc.vars[DoomVarns.STANDARDS] = 1
        assertShare(50)
        rock(encounter.npc)
        encounter.npc.vars[DoomVarns.STANDARDS] = 1
        assertShare(30)
        encounter.npc.vars[DoomVarns.STANDARDS] = 2
        assertShare(75)
        rock(encounter.npc)
        encounter.npc.vars[DoomVarns.ROCK_THROWN] = 0
        assertShare(30)
    }

    @Test
    fun `the emergence resumes the usual attacks and times the orbs itself`() {
        for (level in 5..9) {
            val spec = doomSpec(DoomDelve.of(level))
            val emerge = (spec.abilities.getValue(DoomCar.EMERGE_ABILITY) as Effect.Sequence).effects
            assertTrue(emerge.none { it is Effect.ForceNext })
            assertTrue(Effect.NextAttackIn(DoomCar.POST_EMERGE_ATTACK_DELAY) in emerge)
            val orbs = emerge.filterIsInstance<Effect.After>().single()
            assertEquals(DoomCar.POST_EMERGE_ORB_DELAY, orbs.ticks)
            assertEquals(Effect.Run("volatile_earth"), (orbs.effect as Effect.Whenever).then)
            assertEquals(5, DoomCar.POST_EMERGE_ATTACK_DELAY)
            assertEquals(6, DoomCar.POST_EMERGE_ORB_DELAY)
            assertTrue("post_emerge_rock" !in spec.abilities)
            val encounter = encounter(level)
            encounter.npc.vars[DoomVarns.ROTATION_STEP] = DoomCar.POST_EMERGE
            encounter.npc.vars[DoomVarns.STEP_ATTACKS] = 3
            assertNull(encounter.selectPriorityAbility(10, null))
        }
    }

    private fun rock(npc: Npc) {
        npc.vars[DoomVarns.STANDARDS] = 0
        npc.vars[DoomVarns.ROCK_THROWN] = 1
    }

    private fun encounter(level: Int): BossEncounter {
        val delve = DoomDelve.of(level)
        val type = NpcServerType(id = 1, name = "Doom", size = 5, hitpoints = delve.hitpoints)
        return BossEncounter(Npc(type, DoomArena.BOSS_SPAWN), doomSpec(delve), MapClock()) { null }
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}
