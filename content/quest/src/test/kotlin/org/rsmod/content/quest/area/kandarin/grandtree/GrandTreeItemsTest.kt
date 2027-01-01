package org.rsmod.content.quest.area.kandarin.grandtree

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
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.BARK
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.COINS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.PLANS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.ROCK
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.SCROLL
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TWIGS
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
class GrandTreeItemsTest {
    @Test
    fun `bark becomes one scroll per sample even with a full inventory`() {
        val player = fullPlayer(BARK to 1)
        assertTrue(GrandTreeItems.swapBarkForScroll(player))
        assertFalse(GrandTreeItems.swapBarkForScroll(player))
        assertEquals(0, player.inv.count(BARK))
        assertEquals(1, player.inv.count(SCROLL))
        assertEquals(27, player.inv.count(BONES))
    }

    @Test
    fun `the plans are kept until all four twigs fit`() {
        val player = fullPlayer(PLANS to 1)
        assertFalse(GrandTreeItems.swapPlansForTwigs(player))
        assertEquals(1, player.inv.count(PLANS))
        assertTwigs(player, 0)

        for (slot in 1..3) player.inv[slot] = null
        assertTrue(GrandTreeItems.swapPlansForTwigs(player))
        assertFalse(GrandTreeItems.swapPlansForTwigs(player))
        assertEquals(0, player.inv.count(PLANS))
        assertTwigs(player, 1)
        assertEquals(24, player.inv.count(BONES))
    }

    @Test
    fun `lost twigs are replaced together or not at all`() {
        val player = fullPlayer()
        player.inv[0] = null
        assertFalse(GrandTreeItems.replaceTwigs(player, TWIGS))
        assertTwigs(player, 0)
        for (slot in 1..3) player.inv[slot] = null
        assertTrue(GrandTreeItems.replaceTwigs(player, TWIGS))
        assertTwigs(player, 1)
        assertFalse(GrandTreeItems.replaceTwigs(player, emptyList()))
    }

    @Test
    fun `femi takes a thousand coins or nothing`() {
        val player = player(COINS to 1500)
        assertTrue(GrandTreeItems.payFemi(player))
        assertEquals(500, player.inv.count(COINS))
        assertFalse(GrandTreeItems.payFemi(player))
        assertEquals(500, player.inv.count(COINS))
    }

    @Test
    fun `a find is refused without space and a rock is handed in once`() {
        val full = fullPlayer()
        assertFalse(GrandTreeItems.give(full, ROCK))
        assertEquals(28, full.inv.count(BONES))

        val player = player(ROCK to 1)
        assertTrue(GrandTreeItems.take(player, ROCK))
        assertFalse(GrandTreeItems.take(player, ROCK))
        assertEquals(0, player.inv.count(ROCK))
    }

    private fun assertTwigs(player: Player, each: Int) {
        for (twig in TWIGS) assertEquals(each, player.inv.count(twig), twig)
    }

    private fun fullPlayer(vararg items: Pair<String, Int>) =
        player(*items).apply {
            for (slot in items.size until 28) inv[slot] = InvObj(BONES, 1)
        }

    @OptIn(InternalApi::class)
    private fun player(vararg items: Pair<String, Int>) =
        Player().apply {
            inv = Inventory("inv.inv", 28)
            worn = Inventory("inv.worn", 14)
            items.forEachIndexed { slot, (item, count) -> inv[slot] = InvObj(item, count) }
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
