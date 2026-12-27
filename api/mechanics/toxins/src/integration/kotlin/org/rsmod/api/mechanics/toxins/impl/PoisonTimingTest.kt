package org.rsmod.api.mechanics.toxins.impl

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import org.junit.jupiter.api.Test
import org.rsmod.api.game.process.npc.NpcTimerProcessor
import org.rsmod.api.game.process.player.PlayerTimerProcessor
import org.rsmod.api.mechanics.toxins.NpcPoisonTimerScript
import org.rsmod.api.mechanics.toxins.PlayerPoisonTimerScript
import org.rsmod.api.player.stat.stat
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.factory.npcTypeFactory
import org.rsmod.game.hit.Hit
import org.rsmod.map.CoordGrid

class PoisonTimingTest {
    @Test
    fun GameTestState.`player poison waits thirty ticks before its first hit`() =
        runInjectedGameTest(Timers::class, null, PlayerPoisonTimerScript::class) { timers ->
            player.currentMapClock = mapClock.cycle
            val hitpoints = player.stat("stat.hitpoints")
            val severity = PlayerPoison.severityForInitialDamage(4)
            assertTrue(PlayerPoison.tryPoison(player, initialDamage = 4))
            assertEquals(hitpoints, player.stat("stat.hitpoints"))
            assertTrue(player.queueList.isEmpty)
            assertEquals(severity, player.vars["varp.poison_severity"])
            assertEquals(30, player.timerMap.remainingCycles("timer.player_poison", mapClock.cycle))

            repeat(29) {
                mapClock.tick()
                player.currentMapClock = mapClock.cycle
                timers.players.process(player)
            }
            assertTrue(player.queueList.isEmpty)
            assertEquals(hitpoints, player.stat("stat.hitpoints"))
            assertEquals(severity, player.vars["varp.poison_severity"])

            mapClock.tick()
            player.currentMapClock = mapClock.cycle
            timers.players.process(player)
            assertEquals(1, player.queueList.size)
            val hit = player.queueList.iterator()!!.next().args as Hit
            assertEquals(4, hit.damage)
            assertEquals(severity - 1, player.vars["varp.poison_severity"])
            assertEquals(30, player.timerMap.remainingCycles("timer.player_poison", mapClock.cycle))
        }

    @Test
    fun GameTestState.`npc poison waits thirty ticks before its first hit`() =
        runInjectedGameTest(Timers::class, null, NpcPoisonTimerScript::class) { timers ->
            val npc = spawnNpc(
                CoordGrid(0, 50, 50, 0, 0),
                npcTypeFactory.create { hitpoints = 20 },
            )
            val severity = PlayerPoison.severityForInitialDamage(4)
            assertTrue(NpcPoison.tryPoison(npc, severity))
            assertEquals(20, npc.hitpoints)
            assertTrue(npc.queueList.isEmpty)
            assertEquals(severity, npc.vars["varn.poison_severity"])

            repeat(29) { timers.npcs.process(npc) }
            assertTrue(npc.queueList.isEmpty)
            assertEquals(20, npc.hitpoints)
            assertEquals(severity, npc.vars["varn.poison_severity"])

            timers.npcs.process(npc)
            assertEquals(1, npc.queueList.size)
            val hit = npc.queueList.iterator()!!.next().args as Hit
            assertEquals(4, hit.damage)
            assertEquals(severity - 1, npc.vars["varn.poison_severity"])
        }

    @Test
    fun GameTestState.`upgrading player poison preserves the next damage tick`() =
        runInjectedGameTest(Timers::class, null, PlayerPoisonTimerScript::class) { timers ->
            player.currentMapClock = mapClock.cycle
            assertTrue(PlayerPoison.tryPoison(player, initialDamage = 4))
            repeat(29) {
                mapClock.tick()
                player.currentMapClock = mapClock.cycle
                timers.players.process(player)
            }

            assertTrue(PlayerPoison.tryPoison(player, severity = 20))
            assertTrue(player.queueList.isEmpty)
            assertEquals(20, player.vars["varp.poison_severity"])
            assertEquals(1, player.timerMap.remainingCycles("timer.player_poison", mapClock.cycle))

            mapClock.tick()
            player.currentMapClock = mapClock.cycle
            timers.players.process(player)
            assertEquals(1, player.queueList.size)
            assertEquals(4, (player.queueList.iterator()!!.next().args as Hit).damage)
            assertEquals(19, player.vars["varp.poison_severity"])
        }

    @Test
    fun GameTestState.`quiet poison refresh raises severity without restarting damage or feedback`() =
        runInjectedGameTest(Timers::class, null, PlayerPoisonTimerScript::class) { timers ->
            player.currentMapClock = mapClock.cycle
            assertTrue(PlayerPoison.tryPoison(player, severity = 9, notifyOnRefresh = false))
            assertMessageSent("You have been poisoned!")
            assertTrue(client.hasAny<RunClientScript>())

            fun tick() {
                mapClock.tick()
                player.currentMapClock = mapClock.cycle
                timers.players.process(player)
            }

            repeat(28) { tick() }
            client.clearOutgoing()
            assertTrue(PlayerPoison.tryPoison(player, severity = 10, notifyOnRefresh = false))
            assertFalse(PlayerPoison.tryPoison(player, severity = 10, notifyOnRefresh = false))
            assertFalse(PlayerPoison.tryPoison(player, severity = 9, notifyOnRefresh = false))
            assertEquals(10, player.vars["varp.poison_severity"])
            assertEquals(10, player.vars["varp.poison"])
            assertNoMessageSent()
            assertTrue(client.hasNone<RunClientScript>())
            assertTrue(player.queueList.isEmpty)

            tick()
            assertTrue(player.queueList.isEmpty)
            tick()
            assertEquals(1, player.queueList.size)
            assertEquals(2, (player.queueList.iterator()!!.next().args as Hit).damage)
            assertEquals(9, player.vars["varp.poison_severity"])
        }

    @Test
    fun GameTestState.`upgrading npc poison preserves the next damage tick`() =
        runInjectedGameTest(Timers::class, null, NpcPoisonTimerScript::class) { timers ->
            val npc = spawnNpc(
                CoordGrid(0, 50, 50, 0, 0),
                npcTypeFactory.create { hitpoints = 20 },
            )
            assertTrue(NpcPoison.tryPoison(npc, severity = 16))
            repeat(29) { timers.npcs.process(npc) }

            assertTrue(NpcPoison.tryPoison(npc, severity = 20))
            assertTrue(npc.queueList.isEmpty)
            assertEquals(20, npc.vars["varn.poison_severity"])

            timers.npcs.process(npc)
            assertEquals(1, npc.queueList.size)
            assertEquals(4, (npc.queueList.iterator()!!.next().args as Hit).damage)
            assertEquals(19, npc.vars["varn.poison_severity"])
        }

    @Test
    fun GameTestState.`npc poison does not apply while venom is active`() =
        runGameTest {
            val npc = spawnNpc(
                CoordGrid(0, 50, 50, 0, 0),
                npcTypeFactory.create { hitpoints = 20 },
            )
            assertTrue(NpcVenom.tryVenom(npc))

            assertFalse(NpcPoison.tryPoison(npc, severity = 20))

            assertEquals(0, npc.vars["varn.poison_severity"])
            val venomTimer = "timer.npc_venom".asRSCM(RSCMType.TIMER).toShort()
            assertEquals(listOf(venomTimer), npc.timerMap.map { it.shortKey })
        }

    @Test
    fun GameTestState.`incidental poison queues damage without starting ongoing poison`() =
        runGameTest {
            assertTrue(PlayerPoison.incidentalPoisonHit(player, initialDamage = 4))
            assertEquals(1, player.queueList.size)
            val hit = player.queueList.iterator()!!.next().args as Hit
            assertEquals(4, hit.damage)
            assertEquals(0, player.vars["varp.poison_severity"])
            assertFalse(player.timerMap.isNotEmpty)
        }

    private class Timers @Inject constructor(
        val players: PlayerTimerProcessor,
        val npcs: NpcTimerProcessor,
    )
}
