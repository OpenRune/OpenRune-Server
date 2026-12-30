package org.rsmod.api.mechanics.burn

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.rsmod.api.config.refs.done.hitmark_groups
import org.rsmod.api.game.process.npc.NpcTimerProcessor
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.factory.npcTypeFactory
import org.rsmod.game.hit.Hit
import org.rsmod.map.CoordGrid

class BurnTimingTest {
    @Test
    fun GameTestState.`staggered burns pulse together and consumption stops the timer`() =
        runInjectedGameTest(Dependencies::class, null, BurnTimerScript::class) { (burn, timers) ->
            val npc = spawnNpc(
                CoordGrid(0, 50, 50, 0, 0),
                npcTypeFactory.create { hitpoints = 100 },
            )
            assertTrue(burn.inflict(npc))

            for (tick in 1..8) {
                timers.process(npc)
                if (tick == 1) {
                    assertTrue(burn.inflict(npc))
                }
                if (tick == 4 || tick == 8) {
                    assertEquals(1, npc.queueList.size)
                    assertEquals(2, (npc.queueList.iterator()!!.next().args as Hit).damage)
                    npc.queueList.clear()
                } else {
                    assertTrue(npc.queueList.isEmpty) { "Unexpected burn hit on tick $tick" }
                }
            }

            assertEquals(16, burn.remainingDamage(npc))
            assertEquals(16, burn.consume(npc))
            assertEquals(0, burn.remainingDamage(npc))
            repeat(4) { timers.process(npc) }
            assertTrue(npc.queueList.isEmpty)
        }

    @Test
    fun GameTestState.`a burn added after a pulse gets ten pulses of its own`() =
        runInjectedGameTest(Dependencies::class, null, BurnTimerScript::class) { (burn, timers) ->
            val npc = spawnNpc(
                CoordGrid(0, 50, 50, 0, 0),
                npcTypeFactory.create { hitpoints = 100 },
            )
            assertTrue(burn.inflict(npc))

            val damage = mutableListOf<Int>()
            for (tick in 1..48) {
                timers.process(npc)
                if (tick == 5) {
                    assertTrue(burn.inflict(npc))
                }
                if (npc.queueList.size > 0) {
                    assertEquals(1, npc.queueList.size)
                    damage += (npc.queueList.iterator()!!.next().args as Hit).damage
                    npc.queueList.clear()
                }
            }

            assertEquals(listOf(1) + List(9) { 2 } + listOf(1), damage)
            assertEquals(0, burn.consume(npc))
        }

    @Test
    fun GameTestState.`burn pulses respect current NPC ranged protection and immunity`() =
        runInjectedGameTest(Dependencies::class, null, BurnTimerScript::class) { (burn, timers) ->
            val npc = spawnNpc(
                CoordGrid(0, 50, 50, 0, 0),
                npcTypeFactory.create { hitpoints = 100 },
            )
            repeat(2) { assertTrue(burn.inflict(npc)) }

            fun assertPulseDamage(expected: Int) {
                repeat(4) { timers.process(npc) }
                assertEquals(1, npc.queueList.size)
                val hit = npc.queueList.iterator()!!.next().args as Hit
                assertEquals(expected, hit.damage)
                assertEquals(hitmark_groups.burn.lit.asRSCM(RSCMType.HITMARK), hit.hitmark.public)
                npc.queueList.clear()
            }

            assertPulseDamage(2)
            npc.vars["varn.protect_ranged"] = 50
            assertPulseDamage(1)
            npc.vars["varn.protect_ranged"] = 100
            assertPulseDamage(0)
            npc.vars["varn.protect_ranged"] = 0
            npc.vars["varn.immune_ranged"] = 1
            assertPulseDamage(0)
            npc.vars["varn.immune_ranged"] = 0
            assertPulseDamage(2)
        }

    @Test
    fun GameTestState.`the buff bar counts the damage and the stacks a player has left`() =
        runInjectedGameTest(Dependencies::class, null, BurnTimerScript::class) { (burn, _) ->
            fun assertBuff(damage: Int, stacks: Int) {
                assertEquals(damage, player.vars["varbit.player_own_burn_damage_total"])
                assertEquals(stacks, player.vars["varbit.player_own_burn_damage_hitsplat_size"])
            }

            player.setCurrentLevel("stat.hitpoints", 99)
            assertTrue(burn.inflict(player))
            burn.tick(player)
            assertBuff(damage = 9, stacks = 1)

            assertTrue(burn.inflict(player))
            assertBuff(damage = 19, stacks = 2)
            repeat(9) { burn.tick(player) }
            assertBuff(damage = 1, stacks = 2)
            advance(ticks = 1)
            assertBuff(damage = 1, stacks = 1)

            burn.clear(player)
            assertBuff(damage = 0, stacks = 0)
        }

    private data class Dependencies @Inject constructor(
        val burn: Burn,
        val timers: NpcTimerProcessor,
    )
}
