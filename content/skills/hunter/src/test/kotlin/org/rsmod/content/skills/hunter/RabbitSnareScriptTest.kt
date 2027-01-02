package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.random.GameRandom
import org.rsmod.api.registry.loc.LocRegistry
import org.rsmod.api.registry.loc.LocRegistryNormal
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.MapClock
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class RabbitSnareScriptTest {
    private val full = "loc.hunting_rabbit_launcher1".asRSCM()
    private val empty = "loc.hunting_rabbit_launcher_empty".asRSCM()
    private val flushed = CoordGrid(2320, 3627, 0)
    private val near = CoordGrid(2326, 3632, 0)
    private val twoZonesAway = CoordGrid(2308, 3633, 0)
    private val f = HunterFixture()
    private val zones = LocZoneStorage()
    private val locRepo =
        LocRepository(
            MapClock(100),
            LocRegistry(zones, LocRegistryNormal(ZoneUpdateMap(), CollisionFlagMap(), zones), mockk(relaxed = true)),
            mockk(relaxed = true),
        )
    private val worldRepo = mockk<WorldRepository>(relaxed = true)
    private val random = mockk<GameRandom> { every { of(any<Int>()) } returns 0 }
    private val traps =
        mockk<HunterTrapScript> {
            every { kinds() } returns emptyList()
            every { trapAt(any()) } returns null
        }
    private val script = RabbitSnareScript(locRepo, worldRepo, random, traps)

    private fun hole(coords: CoordGrid, id: Int = full, angle: LocAngle = LocAngle.West) =
        LocInfo(2, coords, LocEntity(id, LocShape.CentrepieceStraight.id, angle.id)).also { locRepo.add(it, Int.MAX_VALUE) }

    private fun flush(hole: LocInfo) {
        f.player.statMap.setBaseLevel("stat.hunter", 99)
        f.player.statMap.setCurrentLevel("stat.hunter", 99)
        f.player.inv.set(0, InvObj("obj.hunting_ferret", 1))
        f.call(script, "flush", BoundLocInfo(hole, 1, 1, 0))
    }

    private fun at(coords: CoordGrid) = locRepo.findAll(coords).single()

    private fun run(): ProjAnim {
        val run = slot<ProjAnim>()
        verify(exactly = 1) { worldRepo.projAnim(capture(run)) }
        return run.captured
    }

    @Test
    fun `the hole the rabbit leaves empties in place of the flushed one`() {
        val from = hole(flushed)
        hole(twoZonesAway, angle = LocAngle.South)
        flush(from)
        f.finish()
        assertEquals(twoZonesAway, run().startCoord)
        assertEquals(flushed, run().endCoord)
        assertEquals(LocEntity(empty, LocShape.CentrepieceStraight.id, LocAngle.South.id), at(twoZonesAway).entity)
        assertEquals(full, at(flushed).id)
    }

    @Test
    fun `a hole emptied by another flush is not left again`() {
        val from = hole(flushed)
        hole(near)
        flush(from)
        hole(flushed, empty)
        f.finish()
        assertEquals(near, run().startCoord)
        assertEquals(flushed, run().endCoord)
        assertEquals(empty, at(near).id)
    }

    @Test
    fun `no rabbit leaves when every hole is empty`() {
        val from = hole(flushed)
        hole(near)
        flush(from)
        hole(flushed, empty)
        hole(near, empty)
        f.finish()
        verify(exactly = 0) { worldRepo.projAnim(any<ProjAnim>()) }
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
