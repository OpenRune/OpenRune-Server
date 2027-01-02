package org.rsmod.content.areas.city.falador.npcs

import dev.openrune.ServerCacheManager
import java.nio.file.Path
import kotlin.io.path.useLines
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.invtx.InvTransactions
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.objtx.TransactionResult
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class RisingSunBuybackTest {
    @Test
    fun `coin overflow preserves the glass and existing coins`() {
        val player = playerWithGlass(Int.MAX_VALUE - 1)

        assertEquals(TransactionResult.NotEnoughSpace, player.sellBeerGlasses(1))

        assertEquals(Int.MAX_VALUE - 1, player.inv.physicalCount(COINS))
        assertEquals(1, player.inv.physicalCount(GLASS))
    }

    @Test
    fun `the payment can fill the coin stack exactly`() {
        val player = playerWithGlass(Int.MAX_VALUE - 2)

        assertNull(player.sellBeerGlasses(1))

        assertEquals(Int.MAX_VALUE, player.inv.physicalCount(COINS))
        assertEquals(0, player.inv.physicalCount(GLASS))
    }

    @Test
    fun `a full inventory uses the glass slot for payment`() {
        val player = playerWithGlass()
        for (slot in 1 until player.inv.size) {
            player.inv.set(slot, InvObj("obj.spade"))
        }

        assertNull(player.sellBeerGlasses(1))

        assertEquals(InvObj(COINS, 2), player.inv[0])
        assertEquals(0, player.inv.physicalCount(GLASS))
        assertEquals(player.inv.size - 1, player.inv.physicalCount("obj.spade"))
    }

    @Test
    fun `a shortfall in the quoted count takes no glasses and pays nothing`() {
        val player = playerWithGlass(5)

        assertEquals(TransactionResult.NotEnoughObjCount, player.sellBeerGlasses(2))

        assertEquals(5, player.inv.physicalCount(COINS))
        assertEquals(1, player.inv.physicalCount(GLASS))
    }

    @OptIn(InternalApi::class)
    private fun playerWithGlass(coins: Int = 0): Player = Player().apply {
        inv = Inventory("inv.inv")
        inv.set(0, InvObj(GLASS))
        if (coins > 0) inv.set(1, InvObj(COINS, coins))
    }

    private companion object {
        const val COINS = "obj.coins"
        const val GLASS = "obj.beer_glass"
        val TRANSACTIONS =
            Class.forName("org.rsmod.api.invtx.InvTransactionsScriptKt")
                .getDeclaredField("cachedInventoryTransactions")
                .apply { isAccessible = true }
        var previousTransactions: Any? = null

        @JvmStatic
        @BeforeAll
        fun loadCache() {
            previousTransactions = TRANSACTIONS.get(null)
            val revision = Path.of("game.example.yml").useLines { lines ->
                lines.first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            }
            ServerCacheManager.init(revision).close()
            TRANSACTIONS.set(null, InvTransactions.from())
        }

        @JvmStatic
        @AfterAll
        fun restoreTransactions() {
            TRANSACTIONS.set(null, previousTransactions)
        }
    }
}
