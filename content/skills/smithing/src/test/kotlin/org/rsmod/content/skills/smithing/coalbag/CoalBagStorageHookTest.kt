package org.rsmod.content.skills.smithing.coalbag

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invConsumeAndAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.objtx.TransactionResult
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Isolated
class CoalBagStorageHookTest {
    @Test
    fun `closed bag supplies coal but cannot receive incoming coal`() {
        val player = playerWithBag("obj.coal_bag")
        assertEquals(3, player.inv.count(COAL))
        assertEquals(0, player.inv.physicalCount(COAL))

        assertEquals(1, player.invAdd(player.inv, COAL).completed())
        assertEquals(1, player.inv.physicalCount(COAL))
        assertEquals(3, CoalBag.storedAmount(player))

        assertEquals(TransactionResult.Ok(1, 1), player.invDel(player.inv, COAL).single())
        assertEquals(3, CoalBag.storedAmount(player))
        assertEquals(TransactionResult.Ok(2, 2), player.invDel(player.inv, COAL, 2).single())
        assertEquals(1, player.inv.count(COAL))
    }

    @Test
    fun `open bag receives incoming coal but loose coal is still spent first`() {
        val player = playerWithBag("obj.coal_bag_open")
        assertEquals(1, player.invAdd(player.inv, COAL).completed())
        assertEquals(0, player.inv.physicalCount(COAL))
        assertEquals(4, CoalBag.storedAmount(player))

        player.inv.set(1, InvObj(COAL))
        assertEquals(TransactionResult.Ok(2, 2), player.invDel(player.inv, COAL, 2).single())
        assertEquals(0, player.inv.physicalCount(COAL))
        assertEquals(3, CoalBag.storedAmount(player))
    }

    @Test
    fun `discarding a deferred delete leaves loose and bagged coal untouched`() {
        val player = playerWithBag("obj.coal_bag")
        player.inv.set(1, InvObj(COAL))

        val result = player.invDel(player.inv, COAL, 2, autoCommit = false)

        assertEquals(TransactionResult.Ok(2, 2), result.single())
        assertEquals(1, player.inv.physicalCount(COAL))
        assertEquals(3, CoalBag.storedAmount(player))
    }

    @Test
    fun `only the first of two prepared deletes can spend the same loose coal`() {
        val player = playerWithBag("obj.coal_bag")
        player.inv.set(1, InvObj(COAL))

        val first = player.invDel(player.inv, COAL, 2, autoCommit = false)
        val second = player.invDel(player.inv, COAL, 2, autoCommit = false)
        first.commitAll()

        assertThrows(IllegalStateException::class.java) { second.commitAll() }
        assertEquals(0, player.inv.physicalCount(COAL))
        assertEquals(2, CoalBag.storedAmount(player))
    }

    @Test
    fun `a deferred bag only delete cannot spend a partial amount if the bag changed`() {
        val player = playerWithBag("obj.coal_bag")
        val deferred = player.invDel(player.inv, COAL, 2, autoCommit = false)
        assertTrue(player.invDel(player.inv, COAL, 2).success)

        assertThrows(IllegalStateException::class.java) { deferred.commitAll() }
        assertEquals(1, CoalBag.storedAmount(player))
    }

    @Test
    fun `a slot delete cannot cover a shortfall with bagged coal`() {
        val player = playerWithBag("obj.coal_bag")
        player.inv.set(1, InvObj(COAL))

        assertTrue(player.invDel(player.inv, COAL, 2, slot = 1).failure)
        assertEquals(1, player.inv.physicalCount(COAL))
        assertEquals(3, CoalBag.storedAmount(player))
    }

    @Test
    fun `a shortfall preserves strict inputs and reports all non-strict removals`() {
        val player = playerWithBag("obj.coal_bag")
        player.inv.set(1, InvObj(COAL))

        assertTrue(player.invDel(player.inv, COAL, 5).failure)
        assertEquals(1, player.inv.physicalCount(COAL))
        assertEquals(3, CoalBag.storedAmount(player))

        assertEquals(
            TransactionResult.Ok(5, 4),
            player.invDel(player.inv, COAL, 5, strict = false).single(),
        )
        assertEquals(0, player.inv.count(COAL))

        CoalBag.addStored(player, 3)
        assertEquals(
            TransactionResult.Ok(5, 3),
            player.invDel(player.inv, COAL, 5, strict = false).single(),
        )
        assertEquals(0, player.inv.count(COAL))
    }

    @Test
    fun `open bag does not supply or intercept coal in other inventories`() {
        val player = playerWithBag("obj.coal_bag_open")
        val bank = player.inventory("inv.bank")
        assertEquals(0, bank.count(COAL))
        assertTrue(player.invDel(bank, COAL).failure)
        assertEquals(1, player.invAdd(bank, COAL).completed())
        assertEquals(1, bank.physicalCount(COAL))
        assertEquals(3, CoalBag.storedAmount(player))

        bank.set(1, player.inv[0])
        player.inv.set(0, null)
        assertEquals(0, player.inv.count(COAL))
        assertTrue(player.invDel(player.inv, COAL).failure)
        assertEquals(3, CoalBag.storedAmount(player))
    }

    @Test
    fun `a failed product leaves loose and stored coal untouched`() {
        val player = playerWithBag("obj.coal_bag")
        player.inv.set(1, InvObj(COAL))
        val output = player.inventory("inv.worn")
        for (slot in output.indices) output.set(slot, InvObj(COAL))
        val coal = COAL.asRSCM()
        val steelBar = "obj.steel_bar".asRSCM()
        val cost = listOf(InvCost(coal, 2, COAL))

        assertTrue(player.invConsumeAndAdd(player.inv, cost, steelBar, 1, into = output).failure)
        assertEquals(1, player.inv.physicalCount(COAL))
        assertEquals(3, CoalBag.storedAmount(player))

        assertTrue(player.invConsumeAndAdd(player.inv, cost, steelBar, 1).success)
        assertEquals(0, player.inv.physicalCount(COAL))
        assertEquals(2, CoalBag.storedAmount(player))
        assertEquals(1, player.inv.physicalCount("obj.steel_bar"))
    }

    private fun playerWithBag(bag: String): Player = Player().apply {
        inv = inventory("inv.inv")
        worn = inventory("inv.worn")
        inv.set(0, InvObj(bag))
        CoalBag.addStored(this, 3)
    }

    private fun Player.inventory(name: String): Inventory {
                return Inventory(name).also { it.owner = this }
    }

    companion object {
        private const val COAL = "obj.coal"
        private val RESTORE = mutableListOf<() -> Unit>()

        @JvmStatic
        @BeforeAll
        @OptIn(InternalApi::class)
        fun installStorage() {
            ServerCacheManager.init(240).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                RESTORE += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            RESTORE += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(setOf(CoalBagStorageHook())))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restoreStorage() {
            RESTORE.asReversed().forEach { it() }
            RESTORE.clear()
        }
    }
}
