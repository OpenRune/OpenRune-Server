package org.rsmod.content.skills.hunter

import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.MapClock
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class DeadfallTest {
    private val f = HunterFixture()
    private val script =
        DeadfallScript(
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            f.random,
            MapClock(100),
            mockk(relaxed = true),
            mockk(relaxed = true),
        )
    private val traps: HashMap<CoordGrid, DeadfallScript.Deadfall> by lazy { f.field(script, "traps") }
    private val creature by lazy { f.field<List<DeadfallScript.Creature>>(script, "creatures").first() }
    private val boulder = LocInfo(0, CoordGrid(3223, 3222, 0), LocEntity(0))

    private fun place() =
        DeadfallScript.Deadfall(f.player.uid, boulder, 1, 1).also {
            it.state = DeadfallScript.State.Full
            it.caught = creature
            traps[boulder.coords] = it
        }

    private fun loot() = creature.loot.sumOf { f.total(it) }

    @Test
    fun `a full deadfall checked twice gives its loot once`() {
        val trap = place()
        f.run(script, "check", trap)
        f.run(script, "check", trap)
        assertEquals(creature.loot.size.toLong(), loot())
        assertEquals(0, traps.size)
    }

    @Test
    fun `meat goes into an open pouch when the inventory holds only the rest`() {
        val meat = creature.loot.single { HunterPouch.of(it) != null }
        f.player.inv[0] = InvObj("obj.hg_meatpouch_small_open", 1)
        f.fill()
        for (slot in 1 until creature.loot.size) f.player.inv[slot] = null
        val trap = place()
        f.run(script, "check", trap)
        f.run(script, "check", trap)
        assertEquals(creature.loot.size.toLong(), loot())
        assertEquals(1, HunterPouch.of(meat)!!.stored(f.player))
        assertEquals(0, f.player.inv.count(meat))
        assertEquals(0, traps.size)
    }

    @Test
    fun `a full inventory keeps the catch`() {
        val trap = place()
        f.fill()
        f.run(script, "check", trap)
        assertEquals(0L, loot())
        assertEquals(1, traps.size)
    }

    @Test
    fun `an inventory filled during the check keeps the catch`() {
        val trap = place()
        f.call(script, "check", trap)
        f.fill()
        f.finish()
        assertEquals(0L, loot())
        assertEquals(1, traps.size)
    }

    @Test
    fun `a log dropped while setting lays no trap, and a second set takes no second log`() {
        val bound = BoundLocInfo(boulder.coords, boulder.entity, boulder.layer, 1, 1, 0)
        f.player.inv[0] = InvObj(DeadfallScript.KNIVES.first(), 1)
        f.player.inv[1] = InvObj(LOG, 1)
        f.call(script, "set", bound)
        f.player.inv[1] = null
        f.finish()
        assertEquals(0, traps.size)
        f.player.inv[1] = InvObj(LOG, 1)
        f.run(script, "set", bound)
        f.run(script, "set", bound)
        assertEquals(1, traps.size)
        assertEquals(true, f.total(LOG) <= 1L)
        assertEquals(1L, f.total(DeadfallScript.KNIVES.first()))
    }

    companion object {
        const val LOG = "obj.logs"

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
