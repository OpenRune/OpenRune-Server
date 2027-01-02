package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.content.interfaces.bank.bankCapacity
import org.rsmod.content.skills.hunter.HunterPouch.Companion.pouchHunted
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.type.placeholder
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

private var Player.bankMainTab by intVarBit("varbit.bank_tab_main")

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class HunterPouchTest {
    private val areas = mockk<AreaChecker> { every { inArea(any(), any()) } answers { secondArg<Int>() == GUILD_TOP_FLOOR.packed } }
    private val pouch = checkNotNull(HunterPouch.of(MEAT))
    private val script = HunterPouchScript(mockk(relaxed = true), mockk(relaxed = true), areas)

    @Test
    fun `filling and emptying again and again keeps every meat`() {
        val f = HunterFixture(GUILD_TOP_FLOOR)
        f.player.inv.set(0, InvObj(POUCH, 1))
        for (slot in 1..5) f.player.inv.set(slot, InvObj(MEAT, 1))
        repeat(2) {
            f.call(script, "fill", pouch)
            f.call(script, "fill", pouch)
            assertEquals(5, pouch.stored(f.player))
            assertEquals(0, f.player.inv.count(MEAT))
            f.call(script, "empty", pouch)
            f.call(script, "empty", pouch)
            assertEquals(5L, f.total(MEAT))
            assertEquals(5, f.player.inv.count(MEAT))
        }
    }

    @Test
    fun `a full pouch takes only up to its size`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(POUCH, 1))
        f.fill(obj = MEAT)
        f.call(script, "fill", pouch)
        assertEquals(14, pouch.stored(f.player))
        assertEquals(27L, f.total(MEAT))
    }

    @Test
    fun `emptying into a full inventory moves only what fits`() {
        val f = HunterFixture(GUILD_TOP_FLOOR)
        f.player.inv.set(0, InvObj(POUCH, 1))
        for (slot in 1..5) f.player.inv.set(slot, InvObj(MEAT, 1))
        f.call(script, "fill", pouch)
        f.fill()
        f.player.inv.set(1, null)
        f.player.inv.set(2, null)
        f.call(script, "empty", pouch)
        assertEquals(2, f.player.inv.count(MEAT))
        assertEquals(3, pouch.stored(f.player))
        assertEquals(5L, f.total(MEAT))
    }

    private fun emptyIntoBank(f: HunterFixture) {
        val method = script.javaClass.declaredMethods.single { it.name == "emptyIntoBank" }
        method.isAccessible = true
        method.invoke(script, f.player, pouch)
    }

    private fun withMeats(capacity: Int, vararg meats: String): HunterFixture {
        val f = HunterFixture()
        f.player.bankCapacity = capacity
        f.player.inv.set(0, InvObj(POUCH, 1))
        meats.forEachIndexed { i, meat -> f.player.inv.set(i + 1, InvObj(meat, 1))}
        f.call(script, "fill", pouch)
        assertEquals(meats.size, pouch.stored(f.player))
        return f
    }

    @Test
    fun `a bank stack takes all of the meat or none`() {
        val f = withMeats(BANK_SIZE, MEAT, MEAT, MEAT)
        f.bank.set(0, InvObj(MEAT, Int.MAX_VALUE - 2))
        repeat(2) { emptyIntoBank(f) }
        assertEquals(3, pouch.stored(f.player))
        assertEquals(Int.MAX_VALUE - 2, f.bank.count(MEAT))
        f.bank.set(0, InvObj(MEAT, Int.MAX_VALUE - 3))
        repeat(2) { emptyIntoBank(f) }
        assertEquals(0, pouch.stored(f.player))
        assertEquals(Int.MAX_VALUE, f.bank.count(MEAT))
    }

    @Test
    fun `each new kind grows the bank's main tab and leaves room for the next`() {
        val f = withMeats(BANK_SIZE, MEAT, OTHER_MEAT)
        repeat(2) { emptyIntoBank(f) }
        assertEquals(2, f.player.bankMainTab)
        f.player.inv.set(1, InvObj(THIRD_MEAT, 1))
        f.call(script, "fill", pouch)
        emptyIntoBank(f)
        assertEquals(3, f.player.bankMainTab)
        assertEquals(0, pouch.stored(f.player))
        for (meat in listOf(MEAT, OTHER_MEAT, THIRD_MEAT)) {
            assertEquals(1, f.bank.count(meat))
            assertEquals(1L, f.total(meat))
        }
    }

    @Test
    fun `a full bank keeps the meat in the pouch and says so`() {
        val f = withMeats(0, MEAT, OTHER_MEAT)
        repeat(2) { emptyIntoBank(f) }
        assertEquals(2, pouch.stored(f.player))
        assertEquals(1L, f.total(MEAT))
        assertEquals(1L, f.total(OTHER_MEAT))
        assertTrue("enough space in your bank" in f.output())
        assertFalse("You deposit" in f.output())
    }

    @Test
    fun `a bank with one place takes one kind and leaves the other in the pouch`() {
        val f = withMeats(1, MEAT, OTHER_MEAT)
        repeat(2) { emptyIntoBank(f) }
        assertEquals(1, f.bank.count(MEAT))
        assertEquals(0, f.bank.count(OTHER_MEAT))
        assertEquals(1, pouch.stored(f.player))
        assertEquals(1L, f.total(MEAT))
        assertEquals(1L, f.total(OTHER_MEAT))
        assertFalse("You deposit" in f.output())
    }

    @Test
    fun `a full bank still takes a kind it has or keeps a placeholder of`() {
        val f = withMeats(2, MEAT, MEAT, OTHER_MEAT)
        f.bank.set(0, InvObj(MEAT, 5))
        f.bank.set(1, InvObj(placeholder(checkNotNull(ServerCacheManager.getItem(OTHER_MEAT.asRSCM()))).internalName, 0))
        f.player.bankMainTab = 2
        emptyIntoBank(f)
        assertEquals(InvObj(MEAT, 7), f.bank[0])
        assertEquals(InvObj(OTHER_MEAT, 1), f.bank[1])
        assertEquals(2, f.player.bankMainTab)
        assertEquals(0, pouch.stored(f.player))
        assertEquals(7L, f.total(MEAT))
    }

    @Test
    fun `catches into an open pouch stop at its size`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(POUCH, 1))
        val stored = (1..20).count { f.access.pouchHunted(MEAT) }
        assertEquals(14, stored)
        assertEquals(14, pouch.stored(f.player))
        assertEquals(14L, f.total(MEAT))
    }

    @Test
    fun `a catch after the pouch is closed or gone stores nothing`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(CLOSED_POUCH, 1))
        assertFalse(f.access.pouchHunted(MEAT))
        f.player.inv.set(0, null)
        assertFalse(f.access.pouchHunted(MEAT))
        assertEquals(0L, f.total(MEAT))
    }

    private fun destroy(f: HunterFixture, slot: Int = 0) {
        val type = checkNotNull(ServerCacheManager.getItem(POUCH.asRSCM()))
        f.call(script, "destroy", pouch, POUCH, HeldObjEvents.Op5(slot, InvObj(POUCH, 1), type, f.player.inv))
    }

    private fun confirm(f: HunterFixture) {
        f.coroutine.resumeWith(ResumePauseButtonInput("component.confirmdestroy:universe", 1))
        f.finish()
    }

    @Test
    fun `a pouch destroyed twice destroys one pouch and its contents`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(POUCH, 1))
        f.player.inv.set(1, InvObj(POUCH, 1))
        repeat(3) { f.access.pouchHunted(MEAT) }
        destroy(f)
        confirm(f)
        destroy(f)
        confirm(f)
        assertEquals(1L, f.total(POUCH))
        assertEquals(0L, f.total(MEAT))
    }

    @Test
    fun `a pouch moved during the prompt keeps its contents`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(POUCH, 1))
        repeat(3) { f.access.pouchHunted(MEAT) }
        destroy(f)
        f.player.inv.set(0, null)
        f.player.inv.set(5, InvObj(POUCH, 1))
        confirm(f)
        assertEquals(1L, f.total(POUCH))
        assertEquals(3L, f.total(MEAT))
    }

    companion object {
        private const val POUCH = "obj.hg_meatpouch_small_open"
        private const val CLOSED_POUCH = "obj.hg_meatpouch_small"
        private const val MEAT = "obj.huntingbeast_wild_meat"
        private const val OTHER_MEAT = "obj.huntingbeast_barbed_meat"
        private const val THIRD_MEAT = "obj.hunting_larupia_meat"
        private const val BANK_SIZE = 800
        private val GUILD_TOP_FLOOR = CoordGrid(1556, 3036, 1)

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
