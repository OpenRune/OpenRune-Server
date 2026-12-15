package org.rsmod.content.bosses.yama

import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.random.DefaultGameRandom
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class YamaLockboxTest {
    private val l = YamaLockbox

    @Test
    fun `opening swaps exactly one lockbox for the whole reward`() {
        val f = YamaInvFixture()
        f.give(l.LOCKBOX, 2)
        f.give(SHARDS, 5)
        assertTrue(l.open(f.access) { InvObj(SHARDS, 14) })
        assertEquals(1, f.count(l.LOCKBOX))
        assertEquals(19, f.count(SHARDS))
    }

    @Test
    fun `a full inventory still fits a non-stackable reward in the lockbox slot`() {
        val f = YamaInvFixture()
        f.fill()
        f.player.inv[27] = InvObj(l.LOCKBOX)
        assertTrue(l.open(f.access) { InvObj(PLATELEGS) })
        assertEquals(0, f.count(l.LOCKBOX))
        assertEquals(1, f.count(PLATELEGS))
    }

    @Test
    fun `stack overflow rolls back and keeps the lockbox`() {
        val f = YamaInvFixture()
        f.give(l.LOCKBOX)
        f.give(COINS, Int.MAX_VALUE - 10)
        val before = f.snapshot()
        assertFalse(l.open(f.access) { InvObj(COINS, 233_333) })
        assertEquals(before, f.snapshot())
    }

    @Test
    fun `no lockbox or a second click on the last one changes nothing`() {
        val f = YamaInvFixture()
        assertFalse(l.open(f.access) { InvObj(SHARDS, 14) })
        assertEquals(0, f.count(SHARDS))
        f.give(l.LOCKBOX)
        assertTrue(l.open(f.access) { InvObj(SHARDS, 14) })
        val after = f.snapshot()
        assertFalse(l.open(f.access) { InvObj(SHARDS, 14) })
        assertEquals(after, f.snapshot())
    }

    @Test
    fun `rolls always give one positive reward`() {
        val f = YamaInvFixture()
        val random = DefaultGameRandom(3L)
        repeat(500) { assertTrue(l.roll(f.player, random).count > 0) }
    }

    companion object {
        private const val SHARDS = "obj.oathplate_shards"
        private const val COINS = "obj.coins"
        private const val PLATELEGS = "obj.dragon_platelegs"

        @JvmStatic @BeforeAll fun cache() = YamaInvFixture.installCache()

        @JvmStatic @AfterAll fun restore() = YamaInvFixture.restoreCache()
    }
}
