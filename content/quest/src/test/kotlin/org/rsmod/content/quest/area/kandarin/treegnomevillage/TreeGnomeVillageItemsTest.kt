package org.rsmod.content.quest.area.kandarin.treegnomevillage

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.invtx.set
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.AMULET
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.LOGS
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.ORB
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.ORBS
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class TreeGnomeVillageItemsTest {
    @Test
    fun `montai takes exactly six logs or none`() {
        val player = player(*Array(8) { LOGS to 1 })
        assertTrue(TreeGnomeVillageItems.giveLogs(player))
        assertEquals(2, player.inv.count(LOGS))
        assertFalse(TreeGnomeVillageItems.giveLogs(player))
        assertEquals(2, player.inv.count(LOGS))
    }

    @Test
    fun `quest items are refused when they don't fit`() {
        for (item in listOf(ORB, AMULET)) {
            val player = fullPlayer()
            assertFalse(TreeGnomeVillageItems.give(player, item))
            assertEquals(28, player.inv.count(BONES))
            assertEquals(0, player.inv.count(item))
        }
    }

    @Test
    fun `the king takes every orb at once and nothing else`() {
        val player = player(ORB to 1, ORBS to 1, ORB to 1)
        assertTrue(TreeGnomeVillageItems.handInOrb(player))
        assertFalse(TreeGnomeVillageItems.handInOrb(player))
        assertEquals(0, player.inv.count(ORB))
        assertEquals(1, player.inv.count(ORBS))
        assertTrue(TreeGnomeVillageItems.handInOrbs(player))
        assertFalse(TreeGnomeVillageItems.handInOrbs(player))
    }

    private fun fullPlayer(vararg items: Pair<String, Int>) =
        player(*items).apply {
            for (slot in items.size until 28) inv.set(slot, InvObj(BONES, 1))
        }

    @OptIn(InternalApi::class)
    private fun player(vararg items: Pair<String, Int>) =
        Player().apply {
            inv = Inventory("inv.inv", 28)
            worn = Inventory("inv.worn", 14)
            items.forEachIndexed { slot, (item, count) -> inv.set(slot, InvObj(item, count)) }
        }

    companion object {
        private const val BONES = "obj.bones"
        private val restored = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                restored += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            restored += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}
