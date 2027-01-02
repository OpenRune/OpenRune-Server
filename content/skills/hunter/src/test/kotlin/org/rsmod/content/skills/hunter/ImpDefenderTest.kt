package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.game.process.world.WorldQueueListProcess
import org.rsmod.api.hunt.PlayerSearch
import org.rsmod.api.random.GameRandom
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.table.ImplingTypesRow
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ImpDefenderTest {
    private val tile = CoordGrid(2594, 4322, 0)
    private val f = HunterFixture(tile)
    private var roll = 255
    private val random =
        mockk<GameRandom> {
            every { of(any<Int>()) } answers { minOf(roll, firstArg<Int>() - 1) }
            every { of(any<Int>(), any<Int>()) } answers { secondArg() }
        }
    private val objRepo = ObjRepository(MapClock(100), ObjRegistry(ZoneUpdateMap()))
    private val freed = mutableListOf<Npc>()
    private val npcRepo = mockk<NpcRepository>(relaxed = true) { every { add(capture(freed), any()) } returns Unit }
    private val queues = WorldQueueList()
    private val search = mockk<PlayerSearch> { every { findAll(any(), any(), any()) } answers { sequenceOf(f.player) } }
    private val script =
        ImpDefenderScript(search, npcRepo, objRepo, mockk(relaxed = true), queues, CollisionFlagMap(), random)

    private fun defender() = mockk<Npc>(relaxed = true) { every { coords } returns tile }

    private fun thieving(level: Byte) {
        f.player.statMap.setBaseLevel("stat.thieving", level)
        f.player.statMap.setCurrentLevel("stat.thieving", level)
    }

    private fun land() = repeat(2) { WorldQueueListProcess(queues).process() }

    private fun jarsOnGround() = objRepo.findAll(tile).filter { it.type == ImplingScript.IMPLING_JAR.asRSCM(RSCMType.OBJ) }.sumOf { it.count }

    private fun steals(lost: Int): Boolean {
        roll = lost
        f.player.inv.set(0, InvObj(BABY, 1))
        script.defend(defender())
        return f.total(BABY) == 0L
    }

    @Test
    fun `a full pack loses the lowest impling for one empty jar and one impling`() {
        thieving(1)
        f.player.inv.set(0, InvObj(CRYSTAL, 1))
        f.player.inv.set(1, InvObj(GOURMET, 1))
        f.player.inv.set(2, InvObj(BABY, 2))
        f.fill()
        script.defend(defender())
        assertEquals(1L, f.total(BABY))
        assertEquals(1L, f.total(GOURMET))
        land()
        assertEquals(1, jarsOnGround())
        assertEquals(0L, f.total(ImplingScript.IMPLING_JAR))
        assertEquals(ImplingTypesRow.getRow("dbrow.impling_type_baby").npc.id, freed.single().id)
        assertEquals(f.player.uid, freed.single().spawnOwner)
    }

    @Test
    fun `two defenders in one tick free one impling once`() {
        thieving(1)
        f.player.inv.set(0, InvObj(BABY, 1))
        repeat(2) { script.defend(defender()) }
        land()
        assertEquals(0L, f.total(BABY))
        assertEquals(1, jarsOnGround())
        assertEquals(1, freed.size)
    }

    @Test
    fun `a jar falls beside the others of a full tile`() {
        thieving(1)
        repeat(200) { objRepo.add(ImplingScript.IMPLING_JAR, tile, 100) }
        f.player.inv.set(0, InvObj(BABY, 1))
        script.defend(defender())
        land()
        assertEquals(201, jarsOnGround())
    }

    @Test
    fun `a player gone before the jar lands leaves it and the impling`() {
        thieving(1)
        f.player.inv.set(0, InvObj(BABY, 1))
        script.defend(defender())
        f.player.slotId = -1
        land()
        assertEquals(0L, f.total(BABY))
        assertEquals(1, jarsOnGround())
        assertEquals(1, freed.size)
    }

    @Test
    fun `a crystal impling is never freed and a defender stops after one theft`() {
        thieving(1)
        f.player.inv.set(0, InvObj(CRYSTAL, 1))
        val npc = defender()
        script.defend(npc)
        assertEquals(1L, f.total(CRYSTAL))
        verify(exactly = 0) { npc.aiTimer(any()) }
        f.player.inv.set(1, InvObj(BABY, 1))
        script.defend(npc)
        assertEquals(1L, f.total(CRYSTAL))
        assertEquals(0L, f.total(BABY))
        verify(exactly = 1) { npc.aiTimer(0) }
    }

    @Test
    fun `thieving and a repellent each lower the chance`() {
        thieving(1)
        assertTrue(steals(81))
        assertTrue(!steals(80))
        thieving(99)
        assertTrue(steals(231))
        assertTrue(!steals(230))
        f.player.inv.set(1, InvObj(ImpDefenderScript.REPELLENT, 1))
        assertTrue(steals(251))
        assertTrue(!steals(250))
        thieving(1)
        assertTrue(steals(128))
        assertTrue(!steals(127))
        assertEquals(1L, f.total(ImpDefenderScript.REPELLENT))
    }

    companion object {
        private const val BABY = "obj.ii_captured_impling_1"
        private const val GOURMET = "obj.ii_captured_impling_3"
        private const val CRYSTAL = "obj.ii_captured_impling_12"

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
