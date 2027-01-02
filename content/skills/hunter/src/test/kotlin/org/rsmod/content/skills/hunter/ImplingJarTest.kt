package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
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
import org.rsmod.content.interfaces.collectionlog.collectionTransmit
import org.rsmod.game.MapClock
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ImplingJarTest {
    private val registry = ObjRegistry(ZoneUpdateMap())
    private val script = ImplingLootScript(ObjRepository(MapClock(100), registry), HunterLootTracker())

    @Test
    fun `one jar looted twice gives loot once`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(JAR, 1))
        f.run(script, "loot", 0, JAR)
        val after = f.player.inv.objs.toList()
        f.run(script, "loot", 0, JAR)
        assertEquals(0L, f.total(JAR))
        assertEquals(after, f.player.inv.objs.toList())
    }

    @Test
    fun `a full inventory keeps the jar`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(JAR, 1))
        f.fill()
        f.run(script, "loot", 0, JAR)
        assertEquals(1L, f.total(JAR))
    }

    @Test
    fun `one lucky jar looted twice gives one casket roll once`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(LUCKY_JAR, 1))
        f.run(script, "loot", 0, LUCKY_JAR)
        val after = f.player.inv.objs.toList()
        assertEquals(0L, f.total(LUCKY_JAR))
        assertTrue(after.any { it != null && it.id != ImplingScript.IMPLING_JAR.asRSCM(RSCMType.OBJ) })
        f.run(script, "loot", 0, LUCKY_JAR)
        assertEquals(after, f.player.inv.objs.toList())
        assertEquals(0, registry.findAll(f.player.coords).count())
    }

    @Test
    fun `lucky jars log each casket reward they give once`() {
        val f = HunterFixture()
        val given = mutableMapOf<Int, Int>()
        repeat(500) {
            f.player.inv.indices.forEach { slot -> f.player.inv.set(slot, null)}
            f.player.inv.set(0, InvObj(LUCKY_JAR, 1))
            f.run(script, "loot", 0, LUCKY_JAR)
            f.player.inv.objs.filterNotNull().forEach { given.merge(it.id, it.count, Int::plus) }
        }
        val logged = f.player.collectionTransmit.objs.filterNotNull()
        assertTrue(logged.isNotEmpty())
        logged.forEach { assertEquals(given[it.id], it.count) }
    }

    @Test
    fun `crystal jars log each elven signet they give and nothing else`() {
        val f = HunterFixture()
        var signets = 0
        repeat(3_000) {
            f.player.inv.indices.forEach { slot -> f.player.inv.set(slot, null)}
            f.player.inv.set(0, InvObj(CRYSTAL_JAR, 1))
            f.run(script, "loot", 0, CRYSTAL_JAR)
            signets += f.player.inv.count(SIGNET)
        }
        val logged = f.player.collectionTransmit.objs.filterNotNull()
        assertTrue(signets > 0)
        assertEquals(listOf(SIGNET.asRSCM(RSCMType.OBJ) to signets), logged.map { it.id to it.count })
    }

    @Test
    fun `a full inventory keeps the lucky jar and drops nothing`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(LUCKY_JAR, 1))
        f.fill()
        val before = f.player.inv.objs.toList()
        f.run(script, "loot", 0, LUCKY_JAR)
        assertEquals(before, f.player.inv.objs.toList())
        assertEquals(0, registry.findAll(f.player.coords).count())
    }

    @Test
    fun `a cancelled clue warning keeps the jar and the clues`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(JAR, 1))
        f.player.inv.set(1, InvObj(EASY_CLUE, 1))
        f.player.inv.set(2, InvObj(EASY_CLUE, 1))
        f.call(script, "loot", 0, JAR)
        f.finish(choice = 2)
        assertEquals(1L, f.total(JAR))
        assertEquals(2L, f.total(EASY_CLUE))
        assertEquals(3, f.player.inv.objs.count { it != null })
    }

    @Test
    fun `a jar gone while the clue warning is open gives no loot`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(JAR, 1))
        f.player.inv.set(1, InvObj(EASY_CLUE, 1))
        f.player.inv.set(2, InvObj(EASY_CLUE, 1))
        f.call(script, "loot", 0, JAR)
        f.player.inv.set(0, null)
        f.finish()
        assertEquals(2, f.player.inv.objs.count { it != null })
        assertEquals(0, registry.findAll(f.player.coords).count())
    }

    @Test
    fun `stack overflow drops the loot instead of losing it`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(COINS, Int.MAX_VALUE))
        f.call(script, "give", listOf(ImplingDrop(COINS, 5)), ServerCacheManager.getNpc("npc.ii_impling_type_1"))
        assertEquals(Int.MAX_VALUE, f.player.inv.count(COINS))
        assertEquals(5, registry.findAll(f.player.coords).sumOf { it.count })
    }

    companion object {
        private const val JAR = "obj.ii_captured_impling_1"
        private const val LUCKY_JAR = "obj.ii_captured_impling_11"
        private const val CRYSTAL_JAR = "obj.ii_captured_impling_12"
        private const val SIGNET = ImplingLootScript.ELVEN_SIGNET
        private const val EASY_CLUE = "obj.trail_clue_easy_simple001"
        private const val COINS = "obj.coins"

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
