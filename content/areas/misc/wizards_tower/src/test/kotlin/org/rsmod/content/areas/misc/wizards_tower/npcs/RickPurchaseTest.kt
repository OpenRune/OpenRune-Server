package org.rsmod.content.areas.misc.wizards_tower.npcs

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import java.nio.file.Path
import kotlin.io.path.readLines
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

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class RickPurchaseTest {
    @Test
    fun `one crystal costs ten thousand coins and is not the Gauntlet item`() {
        val player = playerWithCoins(15_000)

        assertNull(player.buyRickCrystals(1))

        assertEquals(5_000, player.inv.physicalCount("obj.coins"))
        assertEquals(1, player.inv.physicalCount("obj.tob_teleport"))
        assertEquals(0, player.inv.physicalCount("obj.gauntlet_escape_crystal"))
        assertEquals(2, player.inv.objs.count { it != null })
    }

    @Test
    fun `a full pack can buy several into an existing stack`() {
        val player = playerWithCoins(35_000)
        player.inv[1] = InvObj("obj.tob_teleport", 1)
        fillPack(player)

        assertNull(player.buyRickCrystals(3))

        assertEquals(5_000, player.inv.physicalCount("obj.coins"))
        assertEquals(4, player.inv.physicalCount("obj.tob_teleport"))
        assertEquals(26, player.inv.physicalCount("obj.spade"))
    }

    @Test
    fun `exact payment frees the slot for a new crystal stack`() {
        val player = playerWithCoins(20_000)
        fillPack(player)

        assertNull(player.buyRickCrystals(Int.MAX_VALUE))

        assertEquals(0, player.inv.physicalCount("obj.coins"))
        assertEquals(2, player.inv.physicalCount("obj.tob_teleport"))
        assertEquals(27, player.inv.physicalCount("obj.spade"))
    }

    @Test
    fun `no slot for a new stack leaves the pack unchanged`() {
        val player = playerWithCoins(25_000)
        fillPack(player)
        val before = player.inv.objs.toList()

        assertEquals(TransactionResult.NotEnoughSpace, player.buyRickCrystals(2))

        assertEquals(before, player.inv.objs.toList())
    }

    @Test
    fun `overflow leaves the entire payment and crystal stack unchanged`() {
        val player = playerWithCoins(20_000)
        player.inv[1] = InvObj("obj.tob_teleport", Int.MAX_VALUE - 1)
        val before = player.inv.objs.toList()

        assertEquals(TransactionResult.NotEnoughSpace, player.buyRickCrystals(2))

        assertEquals(before, player.inv.objs.toList())
    }

    @Test
    fun `cancelling or confirming after spending the coins grants nothing`() {
        val player = playerWithCoins(10_000)
        assertEquals(TransactionResult.InvalidCountRequest, player.buyRickCrystals(0))
        assertEquals(TransactionResult.InvalidCountRequest, player.buyRickCrystals(Int.MIN_VALUE))
        assertEquals(10_000, player.inv.physicalCount("obj.coins"))
        player.inv[0] = null

        assertEquals(TransactionResult.NotEnoughObjCount, player.buyRickCrystals(1))

        assertEquals(0, player.inv.physicalCount("obj.tob_teleport"))
    }

    @OptIn(InternalApi::class)
    private fun playerWithCoins(coins: Int): Player = Player().apply {
        val type = checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM()))
        inv = Inventory(type, arrayOfNulls(type.size))
        inv[0] = InvObj("obj.coins", coins)
    }

    private fun fillPack(player: Player) {
        for (slot in player.inv.indices) {
            if (player.inv[slot] == null) player.inv[slot] = InvObj("obj.spade")
        }
    }

    private companion object {
        val TRANSACTIONS =
            Class.forName("org.rsmod.api.invtx.InvTransactionsScriptKt")
                .getDeclaredField("cachedInventoryTransactions")
                .apply { isAccessible = true }
        var previousTransactions: Any? = null

        @JvmStatic
        @BeforeAll
        fun loadCache() {
            val revision = Path.of("game.yml").readLines().first { it.startsWith("revision:") }
                .substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
            previousTransactions = TRANSACTIONS.get(null)
            TRANSACTIONS.set(null, InvTransactions.from())
        }

        @JvmStatic
        @AfterAll
        fun restoreTransactions() {
            TRANSACTIONS.set(null, previousTransactions)
        }
    }
}
