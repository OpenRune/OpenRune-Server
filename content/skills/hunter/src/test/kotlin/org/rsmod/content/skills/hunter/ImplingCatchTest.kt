package org.rsmod.content.skills.hunter

import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.table.ImplingTypesRow
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.inv.InvObj
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ImplingCatchTest {
    private val registry = ObjRegistry(ZoneUpdateMap())
    private val f = HunterFixture()
    private val script =
        ImplingScript(mockk(relaxed = true), ImplingLootScript(ObjRepository(MapClock(100), registry), HunterLootTracker()), WorldQueueList(), mockk(), mockk())
    private var caught = false
    private val npc =
        mockk<Npc>(relaxed = true) {
            every { isSlotAssigned } returns true
            every { isVisible } returns true
            every { isNotDelayed } answers { !caught }
            every { delay(any()) } answers { caught = true }
        }
    private val always = 256 to 256

    private fun catch() = f.call(script, "catch", npc, 1, JAR, 20, always, always, false, {})

    private fun hunter() {
        f.player.statMap.setBaseLevel("stat.hunter", 99)
        f.player.statMap.setCurrentLevel("stat.hunter", 99)
    }

    @Test
    fun `one impling caught twice fills one jar`() {
        hunter()
        f.player.inv.set(0, InvObj(ImplingScript.IMPLING_JAR, 1))
        f.player.inv.set(1, InvObj(ImplingScript.IMPLING_JAR, 1))
        catch()
        f.finish()
        f.player.actionDelay = 0
        catch()
        f.finish()
        assertEquals(1L, f.total(JAR))
        assertEquals(1L, f.total(ImplingScript.IMPLING_JAR))
        assertEquals(InvObj(JAR, 1).id, f.player.inv[0]?.id)
    }

    @Test
    fun `a full inventory with a jar keeps the jarred impling in the jar's slot`() {
        hunter()
        f.player.inv.set(0, InvObj(ImplingScript.IMPLING_JAR, 1))
        f.fill()
        catch()
        f.finish()
        assertEquals(1L, f.total(JAR))
        assertEquals(0L, f.total(ImplingScript.IMPLING_JAR))
    }

    @Test
    fun `an inventory filled before the swing catches nothing without a jar`() {
        hunter()
        f.player.lastMovement = f.player.processedMapClock
        catch()
        f.fill()
        f.finish()
        assertTrue(f.player.inv.all { it?.id == f.player.inv[0]?.id })
        assertEquals(0, registry.findAll(f.player.coords).count())
    }

    @Test
    fun `an impling freed from one player's jar is not caught by another`() {
        hunter()
        val row = ImplingTypesRow.getRow("dbrow.impling_type_baby")
        f.player.inv.set(0, InvObj(ImplingScript.IMPLING_JAR, 1))
        every { npc.spawnOwner } returns PlayerUid(slot = 2, uuid = 409L)
        f.run(script, "catch", npc, row, true)
        assertEquals(0L, f.total(JAR))
        assertEquals(1L, f.total(ImplingScript.IMPLING_JAR))
        assertTrue("You can't catch this impling." in f.output())
    }

    companion object {
        private const val JAR = "obj.ii_captured_impling_1"

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
