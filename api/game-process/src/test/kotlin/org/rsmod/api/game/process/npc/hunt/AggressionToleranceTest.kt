package org.rsmod.api.game.process.npc.hunt

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.npc.aggression.AggressionTolerance
import org.rsmod.api.npc.aggression.AggressionTolerance.Companion.TOLERANCE_TICKS
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class AggressionToleranceTest {
    private val clock = MapClock(cycle = 50)
    private val tolerance = AggressionTolerance(clock)
    private val here = CoordGrid(1773, 3460, 0)

    @Test
    fun `ordinary hunt NPCs stop acquiring after ten minutes without repeated sightings`() {
        val player = Player().apply { coords = here }
        val npc = Npc("npc.nasty_tree", here)
        assertFalse(tolerance.isTolerant(npc, player))
        clock.cycle += TOLERANCE_TICKS - 1
        assertFalse(tolerance.isTolerant(npc, player))
        clock.tick()
        assertTrue(tolerance.isTolerant(npc, player))
    }

    @Test
    fun `only exiting both inclusive squares restarts the timer`() {
        val player = Player().apply { coords = here }
        val npc = Npc("npc.nasty_tree", here)
        tolerance.isTolerant(npc, player)
        player.olderCentre = here.translateX(-10).packed + 1
        clock.cycle += TOLERANCE_TICKS

        move(player, here.translateX(-20))
        assertTrue(tolerance.isTolerant(npc, player))
        move(player, here.translateX(10))
        assertTrue(tolerance.isTolerant(npc, player))
        move(player, here.translateZ(11))
        move(player, here)
        assertFalse(tolerance.isTolerant(npc, player))

        clock.cycle += TOLERANCE_TICKS
        move(player, here.translateX(-11))
        assertFalse(tolerance.isTolerant(npc, player))
    }

    @Test
    fun `a run through a gap in the union resets before the next hunt`() {
        val player = Player().apply { coords = here }
        val npc = Npc("npc.nasty_tree", here)
        tolerance.isTolerant(npc, player)
        move(player, here.translate(11, 11))
        move(player, here.translate(-1, 10))
        clock.cycle += TOLERANCE_TICKS
        assertTrue(tolerance.isTolerant(npc, player))

        player.pendingStepCount = 2
        player.lastProcessedCoord = here.translateZ(11)
        move(player, here.translate(1, 12))
        player.pendingStepCount = 0
        move(player, here)
        assertFalse(tolerance.isTolerant(npc, player))
    }

    @Test
    fun `an in-region telejump on a running tick keeps tolerance`() {
        val player = Player().apply { coords = here }
        val npc = Npc("npc.nasty_tree", here)
        tolerance.isTolerant(npc, player)
        clock.cycle += TOLERANCE_TICKS

        val collision = CollisionFlagMap().apply { allocateIfAbsent(here.x, here.z, here.level) }
        player.pendingStepCount = 2
        player.lastProcessedCoord = here.translateX(1)
        PathingEntityCommon.telejump(player, collision, here.translateX(2))
        tolerance.onPostTick(player)
        assertTrue(tolerance.isTolerant(npc, player))
    }

    @Test
    fun `king black dragon still acquires a tolerant player`() {
        val player = Player().apply { coords = here }
        val ordinary = Npc("npc.nasty_tree", here)
        val boss = Npc("npc.king_dragon", here)
        tolerance.isTolerant(ordinary, player)
        clock.cycle += TOLERANCE_TICKS
        assertTrue(tolerance.isTolerant(ordinary, player))
        assertFalse(tolerance.isTolerant(boss, player))
    }

    private var Player.olderCentre: Int by intVarp("varp.aggression_tolerance_older_centre")

    private fun move(player: Player, to: CoordGrid) {
        player.coords = to
        tolerance.onPostTick(player)
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}
