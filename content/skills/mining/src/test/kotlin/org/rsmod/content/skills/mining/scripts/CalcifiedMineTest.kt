package org.rsmod.content.skills.mining.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import java.io.File
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.game.process.world.WorldQueueListProcess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.registry.loc.LocRegistry
import org.rsmod.api.registry.loc.LocRegistryNormal
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.EntityLifecycleProcess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocShape
import org.rsmod.game.loc.LocZoneKey
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.loc.LocLayerConstants

@ResourceLock("ServerCacheManager")
class CalcifiedMineTest {
    @Test
    fun `water only depletes the rock that has not already respawned`() {
        val early = CoordGrid(3000, 3000)
        val late = early.translateX(1)
        val clock = MapClock()
        val storage = LocZoneStorage()
        val normal = LocRegistryNormal(ZoneUpdateMap(), CollisionFlagMap(), storage)
        val locs = LocRepository(clock, LocRegistry(storage, normal, mockk()), mockk())
        val lifecycle = EntityLifecycleProcess(mockk(relaxed = true), locs, mockk(relaxed = true), mockk(relaxed = true))
        val shape = LocShape.CentrepieceStraight
        val layer = LocLayerConstants.of(shape.id)
        val entity = LocEntity(ROCK.asRSCM(RSCMType.LOC), shape.id, LocAngle.West.id)
        for (tile in listOf(early, late)) {
            storage.mapLocs[ZoneKey.from(tile), LocZoneKey(ZoneGrid.from(tile), layer)] = entity
        }
        val players = PlayerList().apply { this[1] = Player().apply { coords = early } }
        val random = mockk<GameRandom> {
            every { of(any<Int>(), any<Int>()) } answers { firstArg() }
            every { of(38, 54) } returns 54
        }
        val areas = mockk<AreaChecker> {
            every { inArea("area.cam_torum_mine", any<CoordGrid>()) } returns true
            every { inArea("area.cam_torum_mine_east", any<CoordGrid>()) } returns false
        }
        val queues = WorldQueueList()
        val queueProcess = WorldQueueListProcess(queues)
        val mine = CalcifiedMine(locs, mockk(relaxed = true), queues, players, random, areas)

        fun advance(ticks: Int) = repeat(ticks) {
            queueProcess.process()
            clock.tick()
            lifecycle.process()
        }

        mine.start()
        advance(1)
        mine.arm(BoundLocInfo(early, entity, layer, width = 1, length = 1, forceApproachFlags = 0))
        advance(116)
        assertTrue(locs.findLoc(early, WATER))
        assertTrue(locs.findLoc(late, WATER))

        advance(1)
        assertTrue(locs.findLoc(early, EMPTY))
        assertFalse(locs.findLoc(early, WATER))
        assertTrue(locs.findLoc(late, WATER))

        advance(50)
        assertTrue(locs.findLoc(early, ROCK))
        assertFalse(mine.isWet(early))
        assertTrue(locs.findLoc(late, ROCK))

        advance(4)
        assertTrue(locs.findLoc(early, ROCK))
        assertTrue(locs.findLoc(late, EMPTY))
        assertFalse(locs.findLoc(late, WATER))
    }

    companion object {
        private const val ROCK = "loc.varlamore_mining_rock"
        private const val EMPTY = "loc.varlamore_mining_rock_empty"
        private const val WATER = "loc.varlamore_mining_special_rock"

        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision = File("game.yml").useLines { lines ->
                lines.first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            }
            ServerCacheManager.init(revision).close()
        }
    }
}
