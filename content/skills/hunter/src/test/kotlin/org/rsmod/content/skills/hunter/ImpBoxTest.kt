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
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.content.interfaces.bank.bankCapacity
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ImpBoxTest {
    private val areas = mockk<AreaChecker> { every { inArea(any(), any()) } returns false }
    private val script = ImpBoxScript(areas)

    @Test
    fun `two uses bank two stacks and leave a magic box`() {
        val f = fixture()
        f.player.inv[1] = InvObj(COINS, 500)
        f.player.inv[2] = InvObj(DAGGER, 1)
        f.run(script, "send", 0, 1)
        f.run(script, "send", 0, 1)
        assertBoxes(f, half = 1)
        f.run(script, "send", 0, 2)
        f.run(script, "send", 0, 2)
        assertBoxes(f, empty = 1)
        assertEquals(500, f.bank.count(COINS))
        assertEquals(1, f.bank.count(DAGGER))
        assertEquals(1, f.player.inv.objs.count { it != null })
    }

    @Test
    fun `a full bank keeps the item and the charge`() {
        val f = fixture()
        f.fill(f.bank, "obj.bones")
        f.player.inv[1] = InvObj(COINS, 500)
        f.run(script, "send", 0, 1)
        assertBoxes(f, full = 1)
        assertEquals(500, f.player.inv.count(COINS))
        assertEquals(0, f.bank.count(COINS))
    }

    @Test
    fun `a banked stack takes all of the items or none`() {
        val f = fixture()
        f.player.inv[1] = InvObj(COINS, 500)
        f.bank[0] = InvObj(COINS, Int.MAX_VALUE - 499)
        f.run(script, "send", 0, 1)
        assertBoxes(f, full = 1)
        assertEquals(500, f.player.inv.count(COINS))
        assertEquals(Int.MAX_VALUE - 499, f.bank.count(COINS))
        f.bank[0] = InvObj(COINS, Int.MAX_VALUE - 500)
        f.run(script, "send", 0, 1)
        assertBoxes(f, half = 1)
        assertEquals(0, f.player.inv.count(COINS))
        assertEquals(Int.MAX_VALUE, f.bank.count(COINS))
    }

    @Test
    fun `a noted stack is banked as its items`() {
        val f = fixture()
        f.player.inv[1] = InvObj(NOTED_DAGGER, 5)
        f.bank[0] = InvObj(DAGGER, 2)
        f.run(script, "send", 0, 1)
        assertBoxes(f, half = 1)
        assertEquals(0L, f.total(NOTED_DAGGER))
        assertEquals(7, f.bank[0]?.count)
        assertEquals(7L, f.total(DAGGER))
    }

    @Test
    fun `an item gone before it is sent costs no charge`() {
        val f = fixture()
        f.run(script, "send", 0, 1)
        assertBoxes(f, full = 1)
        assertTrue(f.bank.objs.all { it == null })
    }

    @Test
    fun `a form left open after the last charge banks nothing`() {
        val f = fixture(ImpBoxScript.EMPTY_BOX)
        f.player.inv[1] = InvObj(COINS, 500)
        f.run(script, "sendFromForm", 1)
        assertEquals(500, f.player.inv.count(COINS))
        assertEquals(0, f.bank.count(COINS))
    }

    @Test
    fun `with two boxes held one item costs one charge`() {
        val f = fixture()
        f.player.inv[1] = InvObj(ImpBoxScript.HALF_BOX, 1)
        f.player.inv[2] = InvObj(COINS, 500)
        f.run(script, "sendFromForm", 2)
        assertBoxes(f, full = 1, empty = 1)
        assertEquals(500, f.bank.count(COINS))
        f.run(script, "sendFromForm", 0)
        assertBoxes(f, full = 1, empty = 1)
    }

    @Test
    fun `a refused item stays with its charge`() {
        val f = fixture()
        f.player.inv[1] = InvObj("obj.looting_bag", 1)
        f.run(script, "send", 0, 1)
        assertBoxes(f, full = 1)
        assertEquals(1, f.player.inv.count("obj.looting_bag"))
        assertTrue(f.bank.objs.all { it == null })
    }

    private fun fixture(box: String = ImpBoxScript.FULL_BOX) =
        HunterFixture().apply {
            player.bankCapacity = bank.size
            player.inv[0] = InvObj(box, 1)
        }

    private fun assertBoxes(f: HunterFixture, full: Long = 0, half: Long = 0, empty: Long = 0) {
        assertEquals(full, f.total(ImpBoxScript.FULL_BOX))
        assertEquals(half, f.total(ImpBoxScript.HALF_BOX))
        assertEquals(empty, f.total(ImpBoxScript.EMPTY_BOX))
    }

    companion object {
        private const val COINS = "obj.coins"
        private const val DAGGER = "obj.rune_dagger"
        private const val NOTED_DAGGER = "obj.cert_rune_dagger"

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
