package org.rsmod.content.bosses.doom

import dev.openrune.types.NpcServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.bosses.runtime.BossEncounter
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.validation.SpecValidator
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc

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
        val baseSpec = doomSpec(DoomDelve.of(1))
        val baseChargeDelay = scheduledShockwaveChargeDelay(baseSpec)
        val baseVolatileDelay = baseSpec.abilityAttackDelays.getValue("volatile_earth")

        for (delve in DoomDelve.LEVELS.filter { it.hasBurrow }) {
            val spec = doomSpec(delve)
            val schedule = simulatePostEmergeSequence(delve, spec)
            val expectedCount =
                generateSequence(baseVolatileDelay) { it + delve.attackSpeed }
                    .takeWhile { it < baseChargeDelay }
                    .count()
            assertEquals(0, schedule.postEmergeTick)
            assertEquals(1, schedule.volatileEarthTick)
            assertEquals(spec.abilityAttackDelays.getValue("rock_throw"), schedule.standardTicks.first())
            assertEquals(expectedCount, schedule.standardTicks.size)
            assertTrue(schedule.standardTicks.last() < schedule.chargeTick)
        }
    }

    @Test
    fun `delve eight post-emerge standards attack at twelve sixteen and twenty before charge`() {
        val delve = DoomDelve.of(8)
        val schedule = simulatePostEmergeSequence(delve, doomSpec(delve))
        assertEquals(0, schedule.postEmergeTick)
        assertEquals(1, schedule.volatileEarthTick)
        assertEquals(22, schedule.chargeTick)
        assertEquals(listOf(12, 16, 20), schedule.standardTicks)
    }

    private data class PostEmergeSchedule(
        val postEmergeTick: Int,
        val volatileEarthTick: Int,
        val chargeTick: Int,
        val standardTicks: List<Int>,
    )

    private fun simulatePostEmergeSequence(delve: DoomDelve, spec: BossSpec): PostEmergeSchedule {
        val type = NpcServerType(id = 1, name = "Doom", size = 5, hitpoints = delve.hitpoints)
        val encounter = BossEncounter(Npc(type, DoomArena.BOSS_SPAWN), spec, MapClock()) { null }

        val postEmergeTick = 0
        var nextReadyTick = postEmergeTick + (spec.abilityAttackDelays["post_emerge_rock"] ?: spec.stats.attackRate)
        val forced =
            collectEffects(spec.abilities.getValue("post_emerge_rock"))
                .filterIsInstance<Effect.ForceNext>()
                .single()
                .ability
        assertEquals("volatile_earth", forced)
        encounter.forceNext(forced)

        var volatileEarthTick = -1
        var chargeTick = -1
        val standardTicks = mutableListOf<Int>()
        for (tick in 1..40) {
            if (chargeTick >= 0 && tick >= chargeTick) break
            if (tick < nextReadyTick) continue
            if (volatileEarthTick < 0) {
                val next = encounter.selectPriorityAbility(tick, null)
                assertEquals("volatile_earth", next)
                volatileEarthTick = tick
                nextReadyTick = tick + (spec.abilityAttackDelays[next] ?: spec.stats.attackRate)
                chargeTick = tick + scheduledShockwaveChargeDelay(spec)
            } else {
                standardTicks += tick
                nextReadyTick = tick + (spec.abilityAttackDelays["standard"] ?: spec.stats.attackRate)
            }
        }
        assertTrue(volatileEarthTick >= 0 && chargeTick >= 0)
        return PostEmergeSchedule(postEmergeTick, volatileEarthTick, chargeTick, standardTicks)
    }

    private fun scheduledShockwaveChargeDelay(spec: BossSpec): Int {
        val afterEffects =
            collectEffects(spec.abilities.getValue("volatile_earth"))
                .filterIsInstance<Effect.After>()
                .filter { after ->
                    collectEffects(after.effect).any { it is Effect.Anim && it.seq == "seq.dom_area_charge" }
                }
        assertEquals(1, afterEffects.size)
        return afterEffects.single().ticks
    }

    private fun collectEffects(root: Effect): List<Effect> {
        val out = mutableListOf<Effect>()
        fun visit(effect: Effect) {
            out += effect
            when (effect) {
                is Effect.Sequence -> effect.effects.forEach(::visit)
                is Effect.After -> visit(effect.effect)
                is Effect.Repeat -> visit(effect.effect)
                else -> Unit
            }
        }
        visit(root)
        return out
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
