package org.rsmod.content.skills.hunter

import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class PellemArmourTest {
    private val f = HunterFixture()
    private val script = PellemScript(mockk(relaxed = true))
    private val piece = script.legs
    private val fur = piece.furs.single().first
    private val count = piece.furs.single().second

    private fun hold(furs: Int, coins: Int) {
        for (slot in 0 until furs) f.player.inv[slot] = InvObj(fur, 1)
        f.player.inv[27] = InvObj(COINS, coins)
    }

    private fun assertTotals(pieces: Long, furs: Int, coins: Int) {
        assertEquals(pieces, f.total(piece.product))
        assertEquals(furs.toLong(), f.total(fur))
        assertEquals(coins.toLong(), f.total(COINS))
    }

    @Test
    fun `a piece asked for twice with furs for one is made once`() {
        hold(count, piece.fee * 2)
        repeat(2) { f.call(script, "make", piece) }
        assertTotals(1, 0, piece.fee)
    }

    @Test
    fun `too few coins keep every fur`() {
        hold(count, piece.fee - 1)
        f.call(script, "make", piece)
        assertTotals(0, count, piece.fee - 1)
    }

    @Test
    fun `too few furs keep every coin`() {
        hold(count - 1, piece.fee)
        f.call(script, "make", piece)
        assertTotals(0, count - 1, piece.fee)
    }

    @Test
    fun `a full inventory takes the piece in the furs' place`() {
        hold(count, Int.MAX_VALUE)
        f.fill()
        val daggers = f.total(DAGGER)
        f.call(script, "make", piece)
        assertTotals(1, 0, Int.MAX_VALUE - piece.fee)
        assertEquals(daggers, f.total(DAGGER))
    }

    companion object {
        private const val COINS = "obj.coins"
        private const val DAGGER = "obj.bronze_dagger"

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
