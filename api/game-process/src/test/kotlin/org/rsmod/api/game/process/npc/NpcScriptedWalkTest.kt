package org.rsmod.api.game.process.npc

import dev.openrune.ServerCacheManager
import dev.openrune.types.MoveRestrict
import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.StepFactory
import org.rsmod.api.route.walkTo
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

@ResourceLock("ServerCacheManager")
class NpcScriptedWalkTest {
    private val start = CoordGrid(3202, 3202)
    private val collision = CollisionFlagMap().apply { allocateIfAbsent(start.x, start.z, start.level) }
    private val routes = RouteFactory(collision)
    private val movement = NpcMovementProcessor(collision, StepFactory(collision), EventBus())
    private val type = NpcServerType(id = 1, name = "test_npc", defaultMode = NpcMode.None)
    private val npc = Npc(type, start).apply {
        moveRestrict = MoveRestrict.Normal
        currentMapClock = 1
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `replacement uses its own restriction and restores the original before arrival`(passThrough: Boolean) {
        val dest = start.translate(0, 2)
        var arrivedWith: MoveRestrict? = null
        npc.walkTo(routes, start.translate(2, 0)) { error("Replaced walk arrived") }
        assertEquals(MoveRestrict.PassThru, npc.moveRestrict)

        npc.walkTo(routes, dest, passThroughEntities = passThrough) {
            arrivedWith = npc.moveRestrict
        }
        val inTransit = if (passThrough) MoveRestrict.PassThru else MoveRestrict.Normal
        tick()
        assertEquals(start.translate(0, 1), npc.coords)
        assertEquals(inTransit, npc.moveRestrict)
        assertNull(arrivedWith)

        tick()
        assertEquals(dest, npc.coords)
        assertEquals(MoveRestrict.Normal, arrivedWith)
        assertEquals(MoveRestrict.Normal, npc.moveRestrict)
    }

    @Test
    fun `a direct walk discards the scripted restriction and callback`() {
        val dest = start.translate(0, 1)
        npc.walkTo(routes, start.translate(2, 0)) { error("Replaced walk arrived") }
        npc.walk(dest)

        assertEquals(MoveRestrict.Normal, npc.moveRestrict)
        tick()
        assertEquals(dest, npc.coords)
    }

    @Test
    fun `an empty scripted route restores the restriction without a callback`() {
        npc.walkTo(routes, start)
        tick()

        assertEquals(start, npc.coords)
        assertEquals(MoveRestrict.Normal, npc.moveRestrict)
    }

    private fun tick() {
        movement.process(npc)
        npc.processArrivalAction()
    }

    companion object {
        @BeforeAll
        @JvmStatic
        fun loadCache() {
            val revision =
                Files.readAllLines(Path.of("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
