package org.rsmod.content.skills.hunter

import dev.openrune.util.Wearpos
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
import org.rsmod.api.table.hunter.HunterTrackingRulesRow
import org.rsmod.game.MapClock
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class KebbitTrackingTest {
    private val registry = ObjRegistry(ZoneUpdateMap())
    private val f = HunterFixture()
    private val script =
        KebbitTrackingScript(
            mockk(relaxed = true),
            ObjRepository(MapClock(100), registry),
            f.random,
            HunterBones(emptySet(), mockk()),
            HunterLootTracker(),
            mockk(relaxed = true),
        )
    private val area = f.field<List<KebbitTrackingScript.Area>>(script, "areas").single { it.name == "polar kebbit" }
    private val trails: HashMap<PlayerUid, KebbitTrackingScript.Trail> = f.field(script, "trails")

    private fun attackTwice() {
        f.player.statMap.setBaseLevel(KebbitTrackingScript.HUNTER, 99)
        f.player.statMap.setCurrentLevel(KebbitTrackingScript.HUNTER, 99)
        f.player.worn.set(Wearpos.RightHand.slot, InvObj(KebbitTrackingScript.NOOSE_WAND, 1))
        val segment = area.segments.first { it.a in area.spotCoords }
        val step = KebbitTrackingScript.Step(segment, segment.b, segment.a)
        trails[f.player.uid] = KebbitTrackingScript.Trail(area, listOf(step)).also { it.revealed = 1 }
        repeat(2) { f.call(script, "attack", area, area.spotCoords.getValue(segment.a)) }
    }

    private fun count(obj: String): Long = f.total(obj) + onGround(obj)

    private fun onGround(obj: String): Long =
        registry.findAll(f.player.coords).filter { it.type == InvObj(obj, 1).id }.sumOf { it.count.toLong() }

    private fun assertOneCatch() {
        val boots = count(BOOT)
        assertTrue(boots <= 1L)
        for (obj in area.loot) assertEquals(1L - boots, count(obj))
    }

    @Test
    fun `a kebbit noosed twice gives its loot once`() {
        attackTwice()
        assertOneCatch()
    }

    @Test
    fun `a full inventory drops the meat once, discards the rest and keeps what it held`() {
        f.fill()
        attackTwice()
        val caught = if ("an old boot" in f.output()) 0L else 1L
        assertEquals(caught, onGround(KebbitTrackingScript.RAW_MEAT))
        assertEquals(caught, registry.findAll(f.player.coords).count().toLong())
        for (obj in area.loot + BOOT) assertEquals(0L, f.total(obj))
        assertTrue(registry.findAll(f.player.coords).all { it.neverBecomesPublic })
        assertEquals(28L, count("obj.bronze_dagger"))
    }

    @Test
    fun `a ring of pursuit is used up once after ten charges`() {
        f.player.worn.set(Wearpos.Ring.slot, InvObj(RING, 1))
        f.player.inv.set(0, InvObj(RING, 1))
        repeat(HunterTrackingRulesRow.getRow("dbrow.hunter_tracking_rules").pursuitCharges - 1) { f.call(script, "useRingCharge") }
        assertEquals(2L, f.total(RING))
        f.call(script, "useRingCharge")
        f.call(script, "useRingCharge")
        assertEquals(1L, f.total(RING))
        assertEquals(0, f.player.vars[KebbitTrackingScript.PURSUIT_USES])
    }

    @Test
    fun `a ring broken twice destroys one ring`() {
        f.player.inv.set(0, InvObj(RING, 1))
        f.player.inv.set(1, InvObj(RING, 1))
        f.call(script, "shatterRing", 0)
        f.call(script, "shatterRing", 0)
        assertEquals(1L, f.total(RING))
    }

    companion object {
        private const val BOOT = "obj.old_boot"
        private const val RING = KebbitTrackingScript.RING_OF_PURSUIT

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
