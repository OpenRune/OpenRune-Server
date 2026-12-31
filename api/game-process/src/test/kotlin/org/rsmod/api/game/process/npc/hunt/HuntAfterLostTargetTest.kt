package org.rsmod.api.game.process.npc.hunt

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcMode
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.hunt.Hunt
import org.rsmod.api.npc.aggression.AggressionTolerance
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.random.DefaultGameRandom
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.npc.NoopNpcInfo
import org.rsmod.game.entity.npc.NpcInfoProtocol
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class HuntAfterLostTargetTest {
    private val spawn = CoordGrid(2272, 4696, 0)
    private val npc = npc(spawn)
    private val player = player(spawn.translateX(3))

    @Test
    fun `an npc that loses its target attacks again`() {
        tick()
        assertTrue(npc.hasInteraction())

        npc.defaultMode()
        tick()

        assertTrue(npc.hasInteraction())
    }

    @Test
    fun `an escaping npc does not turn back on its target`() {
        npc.playerEscape(player)
        tick()

        assertEquals(NpcMode.PlayerEscape, npc.mode)
    }

    @Test
    fun `a hunt that a script turned off stays off`() {
        npc.setHunt(0)
        npc.defaultMode()
        tick()

        assertFalse(npc.hasInteraction())
    }

    @Test
    fun `a player the npc would not follow is left alone`() {
        val reach = npc.type.maxRange + npc.type.attackRange
        npc.coords = spawn.translateX(reach)
        player.coords = spawn.translateX(reach + 1)
        tick()
        assertFalse(npc.hasInteraction())

        player.coords = spawn.translateX(reach)
        tick()
        assertTrue(npc.hasInteraction())
    }

    private val clock = MapClock(cycle = 100)
    private val players = PlayerList().also { it[player.slotId] = player }
    private val hunt =
        mockk<Hunt> { every { findPlayers(any(), any(), any()) } answers { sequenceOf(player) } }
    private val random = DefaultGameRandom(1L)
    private val playerHunt =
        NpcPlayerHuntProcessor(random, clock, hunt, AggressionTolerance(clock))
    private val npcHunt =
        NpcHuntProcessor(
            random,
            clock,
            hunt,
            players,
            NpcList(),
            AiPlayerInteractions(EventBus(), players),
            mockk(),
            mockk(),
            mockk(),
        )

    private fun tick() {
        clock.tick()
        npc.currentMapClock = clock.cycle
        npc.processedMapClock = clock.cycle
        playerHunt.process(npc)
        npcHunt.process(npc)
    }

    private fun npc(at: CoordGrid): Npc =
        Npc("npc.king_dragon", at).apply {
            slotId = 1
            assignUid()
            infoProtocol =
                object : NpcInfoProtocol by NoopNpcInfo {
                    override fun isActive() = true
                }
        }

    private fun player(at: CoordGrid): Player =
        Player().apply {
            slotId = 1
            uuid = 1L
            assignUid()
            coords = at
        }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}
