package org.rsmod.content.bosses.doom

import java.lang.reflect.Modifier
import java.util.Collections
import java.util.IdentityHashMap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.DamageExpr
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.TargetExpr

class DoomShotTest {
    private fun shots(root: Effect): List<Effect.Projectile> {
        val found = mutableListOf<Effect.Projectile>()
        val seen = Collections.newSetFromMap(IdentityHashMap<Any, Boolean>())
        fun walk(node: Any?) {
            when (node) {
                null -> return
                is Iterable<*> -> node.forEach(::walk)
                is Map<*, *> -> node.values.forEach(::walk)
                is Effect -> {
                    if (!seen.add(node)) return
                    if (node is Effect.Projectile && node.hit != null) found += node
                    for (field in node.javaClass.declaredFields) {
                        if (Modifier.isStatic(field.modifiers)) continue
                        field.isAccessible = true
                        walk(field.get(node))
                    }
                }
            }
        }
        walk(root)
        return found
    }

    private fun impactOf(style: DoomStyle): Effect =
        Effect.Sequence(
            listOf(
                Effect.Spotanim(
                    style.impactSpotanim,
                    height = DoomAttacks.IMPACT_HEIGHT,
                    slot = DoomAttacks.IMPACT_SLOT,
                    target = TargetExpr.CurrentTarget,
                ),
                Effect.SoundTo(style.impactSynth),
            )
        )

    private fun styleOf(shot: Effect.Projectile): DoomStyle = DoomStyle.entries.first { it.projectile == shot.spotanim }

    @Test
    fun `a volley shot shows its impact and plays its sound on landing whatever the prayer`() {
        for (delve in DoomDelve.LEVELS) {
            val volley = shots(DoomRockThrow.rockThrow(delve))
            assertTrue(volley.isNotEmpty())
            for (shot in volley) {
                val hit = shot.hit!!
                assertTrue(shot.resolveOnImpact)
                assertNull(hit.spotanim)
                assertTrue(hit.onHitEvenOnMiss)
                assertEquals(impactOf(styleOf(shot)), hit.onHit)
            }
        }
    }

    @Test
    fun `an unprayed volley shot always lands`() {
        for (delve in DoomDelve.LEVELS) {
            for (shot in shots(DoomRockThrow.rockThrow(delve))) {
                assertEquals(DamageExpr.Roll(0..delve.standardMaxHit), shot.hit!!.damage)
            }
        }
    }

    @Test
    fun `the boss's own shots show their impact only when the prayer is not up`() {
        for (delve in DoomDelve.LEVELS) {
            val own = shots(DoomAttacks.standard(delve)) + shots(DoomAttacks.burrowShot(delve))
            assertTrue(own.isNotEmpty())
            for (shot in own) {
                val hit = shot.hit!!
                val style = styleOf(shot)
                assertTrue(shot.resolveOnImpact)
                assertNull(hit.spotanim)
                assertTrue(hit.onHitEvenOnMiss)
                assertEquals(
                    Effect.Whenever(Condition.Not(Condition.TargetPraying(style.type)), impactOf(style)),
                    hit.onHit,
                )
                assertEquals(DamageExpr.Accuracy(DamageExpr.Roll(0..delve.standardMaxHit)), hit.damage)
            }
        }
    }

    @Test
    fun `volley shots fly for the cycles the packets show at each delve`() {
        val expected =
            mapOf(
                1 to listOf(90),
                2 to listOf(150, 180),
                3 to listOf(90, 120),
                4 to listOf(90, 120, 150),
                5 to listOf(90, 120, 150),
                6 to listOf(90, 120, 150),
                7 to listOf(30, 60, 90),
                8 to listOf(30, 60, 90),
                9 to listOf(30, 60, 90),
            )
        for (delve in DoomDelve.LEVELS) {
            val flights =
                shots(DoomRockThrow.rockThrow(delve))
                    .map { checkNotNull(it.config).startDelay to checkNotNull(it.config).travelTime }
                    .distinct()
                    .sortedBy { it.second }
            assertEquals(expected.getValue(delve.level).map { 0 to it }, flights, "delve ${delve.level}")
        }
    }

    @Test
    fun `volley styles alternate from the rock's own`() {
        for (delve in DoomDelve.LEVELS) {
            val byFlight =
                shots(DoomRockThrow.rockThrow(delve)).groupBy { checkNotNull(it.config).travelTime }.toSortedMap()
            val first = byFlight.values.first().map(::styleOf).toSet()
            assertEquals(DoomStyle.DISTANCED.toSet(), first)
            assertEquals(delve.secondaryProjCount, byFlight.size)
        }
    }
}
