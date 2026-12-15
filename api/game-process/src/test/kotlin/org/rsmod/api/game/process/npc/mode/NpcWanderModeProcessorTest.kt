package org.rsmod.api.game.process.npc.mode

import dev.openrune.ServerCacheManager
import dev.openrune.types.MoveRestrict
import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import java.util.ArrayDeque
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.rsmod.api.game.process.npc.NpcMovementProcessor
import org.rsmod.api.random.GameRandom
import org.rsmod.api.route.StepFactory
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

class NpcWanderModeProcessorTest {
    @Test
    fun `wander rolls once per eight ticks and picks destinations in the spawn square`() {
        val fixture = Fixture(wanderRange = 16)
        val npc = fixture.npc(CoordGrid(0, 0, 0, 25, 25))
        val spawn = CoordGrid(0, 0, 0, 25, 25)
        fixture.random.offer(1, 0, 4, -2)
        fixture.process(npc)
        assertTrue(npc.routeDestination.isEmpty())
        fixture.process(npc)
        assertEquals(spawn.translate(4, -2), npc.routeDestination.lastOrNull())
    }

    @Test
    fun `destination equal to current position preserves the existing route`() {
        val fixture = Fixture(wanderRange = 8)
        val spawn = CoordGrid(0, 0, 0, 25, 25)
        val existing = spawn.translate(4, 0)
        val npc = fixture.npc(spawn)
        npc.walk(existing)
        fixture.random.offer(0, 0, 0)

        fixture.process(npc)

        assertEquals(existing, npc.routeDestination.lastOrNull())
        assertFalse(npc.routeDestination.isEmpty())
    }

    @Test
    fun `no move restriction skips wander without touching random`() {
        val fixture = Fixture(wanderRange = 8, moveRestrict = MoveRestrict.NoMove)
        val spawn = CoordGrid(0, 0, 0, 25, 25)
        val npc = fixture.npc(spawn)

        fixture.process(npc)

        assertEquals(spawn, npc.coords)
        assertTrue(npc.routeDestination.isEmpty())
        assertTrue(fixture.random.isEmpty)
    }

    @Test
    fun `wander is not limited by zero max range`() {
        val fixture = Fixture(wanderRange = 8, maxRange = 0)
        val spawn = CoordGrid(0, 0, 0, 25, 25)
        val npc = fixture.npc(spawn)
        fixture.random.offer(0, 3, -1)

        fixture.process(npc)

        assertEquals(spawn.translate(3, -1), npc.routeDestination.lastOrNull())
    }

    @Test
    fun `blocked wander route pauses until the path clears`() {
        val fixture = Fixture(wanderRange = 8)
        val spawn = CoordGrid(0, 0, 0, 5, 5)
        val destination = CoordGrid(0, 0, 0, 5, 7)
        val blocked = CoordGrid(0, 0, 0, 5, 6)
        val npc = fixture.npc(spawn)
        fixture.collision[blocked.x, blocked.z, blocked.level] = CollisionFlag.LOC

        npc.walk(destination)
        fixture.processMovement(npc)
        assertEquals(spawn, npc.coords)
        assertEquals(destination, npc.routeDestination.lastOrNull())
        assertFalse(npc.routeDestination.isEmpty())

        fixture.processMovement(npc)
        assertEquals(spawn, npc.coords)
        assertFalse(npc.routeDestination.isEmpty())

        fixture.collision[blocked.x, blocked.z, blocked.level] = 0
        fixture.processMovement(npc)
        assertEquals(blocked, npc.coords)
        assertFalse(npc.routeDestination.isEmpty())

        fixture.processMovement(npc)
        assertEquals(destination, npc.coords)
        assertTrue(npc.routeDestination.isEmpty())
    }

    @Test
    fun `zero wander range returns to spawn on a wander roll`() {
        val fixture = Fixture(wanderRange = 0)
        val spawn = CoordGrid(0, 0, 0, 25, 25)
        val current = CoordGrid(0, 0, 0, 30, 25)
        val npc = fixture.npc(current, spawn)
        fixture.random.offer(1)
        fixture.process(npc)
        assertEquals(current, npc.coords)
        assertTrue(npc.routeDestination.isEmpty())

        fixture.random.offer(0, 0, 0)
        fixture.process(npc)
        assertEquals(current.translateX(-1), npc.coords)
        assertEquals(spawn, npc.routeDestination.lastOrNull())

        repeat(5) { fixture.processMovement(npc) }
        assertEquals(spawn, npc.coords)
        assertTrue(npc.routeDestination.isEmpty())
    }

    @Test
    fun `idle on spawn resets counter without teleporting`() {
        val fixture = Fixture(wanderRange = 0)
        val spawn = CoordGrid(0, 0, 0, 25, 25)
        val npc = fixture.npc(spawn)
        npc.lastMovement = npc.currentMapClock

        repeat(NpcWanderModeProcessor.RESPAWN_IDLE_REQUIREMENT) {
            fixture.random.offer(1)
            fixture.process(npc)
        }
        assertEquals(spawn, npc.coords)
        assertFalse(npc.pendingTeleport)

        fixture.random.offer(1)
        fixture.process(npc)
        assertEquals(spawn, npc.coords)
        assertFalse(npc.pendingTeleport)
        assertEquals(0, npc.wanderIdleCycles)
    }

    @Test
    fun `stuck npc teleports to spawn after the idle threshold`() {
        val fixture = Fixture(wanderRange = 0)
        val spawn = CoordGrid(0, 0, 0, 25, 25)
        val current = CoordGrid(0, 0, 0, 30, 25)
        val npc = fixture.npc(current, spawn)
        npc.lastMovement = npc.currentMapClock

        repeat(NpcWanderModeProcessor.RESPAWN_IDLE_REQUIREMENT) {
            fixture.random.offer(1)
            fixture.process(npc)
        }
        assertEquals(current, npc.coords)

        fixture.random.offer(1)
        fixture.process(npc)
        assertEquals(spawn, npc.coords)
        assertTrue(npc.pendingTeleport)
        assertEquals(0, npc.wanderIdleCycles)
    }

    private class Fixture(
        wanderRange: Int,
        maxRange: Int = 7,
        moveRestrict: MoveRestrict = MoveRestrict.Normal,
    ) {
        val collision = CollisionFlagMap()
        val random = QueueRandom()
        private val movement =
            NpcMovementProcessor(collision, StepFactory(collision), EventBus())
        private val mode = NpcWanderModeProcessor(random, collision)
        private val type =
            NpcServerType(
                id = 1,
                name = "test",
                defaultMode = NpcMode.Wander,
                moveRestrict = moveRestrict,
                maxRange = maxRange,
                wanderRange = wanderRange,
            )

        init {
            for (x in 0..63) {
                for (z in 0..63) {
                    collision.allocateIfAbsent(x, z, 0)
                }
            }
        }

        fun npc(coords: CoordGrid, spawn: CoordGrid = coords) =
            Npc(type, coords).apply { spawnCoords = spawn }

        fun process(npc: Npc) {
            npc.previousCoords = npc.coords
            npc.currentMapClock++
            npc.processedMapClock++
            mode.process(npc)
            movement.process(npc)
        }

        fun processMovement(npc: Npc) {
            npc.previousCoords = npc.coords
            npc.currentMapClock++
            npc.processedMapClock++
            movement.process(npc)
        }
    }

    private class QueueRandom : GameRandom {
        private val values = ArrayDeque<Int>()

        val isEmpty: Boolean
            get() = values.isEmpty()

        fun offer(vararg values: Int) {
            values.forEach(this.values::addLast)
        }

        override fun of(maxExclusive: Int): Int = values.removeFirst()

        override fun of(minInclusive: Int, maxInclusive: Int): Int = values.removeFirst()

        override fun randomDouble(): Double = values.removeFirst() / 100.0
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}

