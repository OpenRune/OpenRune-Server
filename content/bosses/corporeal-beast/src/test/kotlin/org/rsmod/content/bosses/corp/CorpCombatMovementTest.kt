package org.rsmod.content.bosses.corp

import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import io.mockk.every
import io.mockk.mockk
import java.util.ArrayDeque
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.game.process.world.WorldQueueListProcess
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.random.GameRandom
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.interact.InteractionPlayerOp
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid

class CorpCombatMovementTest {
    @Test
    fun `attack roll of one in ten schedules a one tick target drop`() {
        val fixture = Fixture()
        fixture.controller.onAttack(fixture.npc)
        assertTrue(fixture.npc.routeDestination.isEmpty())
        assertTrue(fixture.queues.isNotEmpty)

        fixture.processQueues()
        assertEquals(NpcMode.Wander, fixture.npc.mode)
        assertNull(fixture.npc.interaction)
        assertNull(fixture.npc.routeRequest)
        assertFalse(fixture.npc.isFacingEntity)
        assertEquals(0, fixture.npc.huntRange)

        fixture.processQueues()
        assertSame(fixture.interaction, fixture.npc.interaction)
        assertEquals(NpcMode.ApPlayer2, fixture.npc.mode)
    }

    @Test
    fun `attack roll above one does not drop target`() {
        val fixture = Fixture(dropRoll = 1)
        fixture.controller.onAttack(fixture.npc)
        assertTrue(fixture.queues.isEmpty)

        fixture.processQueues()
        assertSame(fixture.interaction, fixture.npc.interaction)
        assertEquals(NpcMode.ApPlayer2, fixture.npc.mode)
    }

    @Test
    fun `target drop preserves the residual wander destination`() {
        val fixture = Fixture()
        val residual = CoordGrid(2990, 4250, 2)
        fixture.npc.walk(residual)
        fixture.controller.onAttack(fixture.npc)
        fixture.processQueues()
        assertEquals(residual, fixture.npc.routeDestination.lastOrNull())
        assertFalse(fixture.npc.routeDestination.isEmpty())
    }

    private class Fixture(dropRoll: Int = 0) {
        val random = QueueRandom(dropRoll)
        val queues = WorldQueueList()
        val mapClock = MapClock()
        private val deps =
            mockk<BossDeps>(relaxed = true).also {
                every { it.random } returns random
                every { it.worldQueues } returns queues
                every { it.mapClock } returns mapClock
            }
        val controller =
            CorpRoomController(deps, mockk<InstanceManager>(relaxed = true))
        private val type =
            NpcServerType(
                id = 319,
                name = "Corporeal Beast",
                size = 5,
                hitpoints = 2000,
                huntMode = 8,
                huntRange = 20,
                attackRange = 15,
                maxRange = 40,
                wanderRange = 20,
                giveChase = false,
            )
        val npc =
            Npc(type, CoordGrid(2993, 4254, 2)).apply {
                slotId = 1
                mode = NpcMode.ApPlayer2
            }
        val interaction: InteractionPlayerOp

        init {
            val player = Player().apply {
                slotId = 2
                uuid = 1234L
            }
            assignPlayerUid(player)
            interaction =
                InteractionPlayerOp(
                    target = player,
                    op = InteractionOp.Op2,
                    hasOpTrigger = false,
                    hasApTrigger = true,
                    startApRange = 15,
                )
            npc.interaction = interaction
            npc.facePlayer(player)
        }

        @OptIn(InternalApi::class)
        private fun assignPlayerUid(player: Player) {
            player.assignUid()
        }

        fun processQueues() {
            WorldQueueListProcess(queues).process()
        }
    }

    private class QueueRandom(vararg values: Int) : GameRandom {
        private val values = ArrayDeque<Int>().apply { values.forEach(::addLast) }

        override fun of(maxExclusive: Int): Int = values.removeFirst()

        override fun of(minInclusive: Int, maxInclusive: Int): Int = values.removeFirst()

        override fun randomDouble(): Double = values.removeFirst() / 100.0
    }
}
