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
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ImpBoxTest {
    private val areas = mockk<AreaChecker> { every { inArea(any(), any()) } returns false }
    private val script = ImpBoxScript(areas)

    @Test
    fun `two uses bank two stacks and leave a magic box`() {
        val f = fixture()
        f.player.inv.set(1, InvObj(COINS, 500))
        f.player.inv.set(2, InvObj(DAGGER, 1))
        f.player.inv.set(3, InvObj(BONES, 1))
        f.run(script, "send", 0, 1)
        assertBoxes(f, half = 1)
        f.run(script, "send", 0, 2)
        assertBoxes(f, empty = 1)
        f.run(script, "send", 0, 3)
        assertEquals(500, f.bank.count(COINS))
        assertEquals(1, f.bank.count(DAGGER))
        assertEquals(1, f.player.inv.count(BONES))
    }

    @Test
    fun `a full bank keeps the item and the charge`() {
        val f = fixture()
        f.fill(f.bank, BONES)
        f.player.inv.set(1, InvObj(COINS, 500))
        f.run(script, "send", 0, 1)
        assertBoxes(f, full = 1)
        assertEquals(500, f.player.inv.count(COINS))
        assertEquals(0, f.bank.count(COINS))
    }

    @Test
    fun `a banked stack takes all of the items or none`() {
        val f = fixture()
        f.player.inv.set(1, InvObj(COINS, 500))
        f.bank.set(0, InvObj(COINS, Int.MAX_VALUE - 499))
        f.run(script, "send", 0, 1)
        assertBoxes(f, full = 1)
        assertEquals(500, f.player.inv.count(COINS))
        assertEquals(Int.MAX_VALUE - 499, f.bank.count(COINS))
        f.bank.set(0, InvObj(COINS, Int.MAX_VALUE - 500))
        f.run(script, "send", 0, 1)
        assertBoxes(f, half = 1)
        assertEquals(0, f.player.inv.count(COINS))
        assertEquals(Int.MAX_VALUE, f.bank.count(COINS))
    }

    @Test
    fun `a noted stack is banked as its items`() {
        val f = fixture()
        f.player.inv.set(1, InvObj(NOTED_DAGGER, 5))
        f.bank.set(0, InvObj(DAGGER, 2))
        f.run(script, "send", 0, 1)
        assertBoxes(f, half = 1)
        assertEquals(0L, f.total(NOTED_DAGGER))
        assertEquals(7, f.bank[0]?.count)
        assertEquals(7L, f.total(DAGGER))
    }

    @Test
    fun `with two boxes held one item costs one charge`() {
        val f = fixture()
        f.player.inv.set(1, InvObj(ImpBoxScript.HALF_BOX, 1))
        f.player.inv.set(2, InvObj(COINS, 500))
        f.run(script, "sendFromForm", 2)
        assertBoxes(f, full = 1, empty = 1)
        assertEquals(500, f.bank.count(COINS))
    }

    @Test
    fun `a refused item stays with its charge`() {
        val f = fixture()
        f.player.inv.set(1, InvObj("obj.looting_bag", 1))
        f.run(script, "send", 0, 1)
        assertBoxes(f, full = 1)
        assertEquals(1, f.player.inv.count("obj.looting_bag"))
        assertTrue(f.bank.objs.all { it == null })
    }

    private fun fixture() =
        HunterFixture().apply {
            player.bankCapacity = bank.size
            player.inv.set(0, InvObj(ImpBoxScript.FULL_BOX, 1))
        }

    private fun assertBoxes(f: HunterFixture, full: Long = 0, half: Long = 0, empty: Long = 0) {
        assertEquals(full, f.total(ImpBoxScript.FULL_BOX))
        assertEquals(half, f.total(ImpBoxScript.HALF_BOX))
        assertEquals(empty, f.total(ImpBoxScript.EMPTY_BOX))
    }

    companion object {
        private const val COINS = "obj.coins"
        private const val BONES = "obj.bones"
        private const val DAGGER = "obj.rune_dagger"
        private const val NOTED_DAGGER = "obj.cert_rune_dagger"

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
