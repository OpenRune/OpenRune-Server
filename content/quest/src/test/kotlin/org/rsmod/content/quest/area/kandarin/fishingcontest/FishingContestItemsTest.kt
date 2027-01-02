package org.rsmod.content.quest.area.kandarin.fishingcontest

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
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.CARP
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.COINS
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.GARLIC
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.PASS
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.ROD
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.SARDINE
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.TROPHY
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.WORM
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class FishingContestItemsTest {
    @Test
    fun `the entrance fee is five coins or nothing`() {
        val player = player(COINS to 9)
        assertTrue(FishingContestItems.payEntrance(player))
        assertEquals(4, player.inv.count(COINS))
        assertFalse(FishingContestItems.payEntrance(player))
        assertEquals(4, player.inv.count(COINS))
    }

    @Test
    fun `garlic is used up once per clove`() {
        val player = player(GARLIC to 1)
        assertTrue(FishingContestItems.stashGarlic(player))
        assertFalse(FishingContestItems.stashGarlic(player))
        assertEquals(0, player.inv.count(GARLIC))
    }

    @Test
    fun `every fish costs exactly one worm`() {
        val player = player(WORM to 2)
        assertTrue(FishingContestItems.landFish(player, CARP))
        assertTrue(FishingContestItems.landFish(player, SARDINE))
        assertFalse(FishingContestItems.landFish(player, CARP))
        assertEquals(0, player.inv.count(WORM))
        assertEquals(1, player.inv.count(CARP))
        assertEquals(1, player.inv.count(SARDINE))
    }

    @Test
    fun `a fish that doesn't fit keeps the worm`() {
        val player = fullPlayer(WORM to 2)
        assertFalse(FishingContestItems.landFish(player, CARP))
        assertEquals(2, player.inv.count(WORM))
        assertEquals(0, player.inv.count(CARP))
        assertEquals(27, player.inv.count(BONES))
    }

    @Test
    fun `the last worm makes room for its fish in a full inventory`() {
        val player = fullPlayer(WORM to 1)
        assertTrue(FishingContestItems.landFish(player, CARP))
        assertEquals(1, player.inv.count(CARP))
        assertEquals(27, player.inv.count(BONES))
    }

    @Test
    fun `all carp become a single trophy even with a full inventory`() {
        val player = fullPlayer(CARP to 1, CARP to 1, CARP to 1)
        assertTrue(FishingContestItems.swapCarpForTrophy(player))
        assertFalse(FishingContestItems.swapCarpForTrophy(player))
        assertEquals(0, player.inv.count(CARP))
        assertEquals(1, player.inv.count(TROPHY))
        assertEquals(25, player.inv.count(BONES))
    }

    @Test
    fun `losing takes the contest catch and leaves other sardines`() {
        val player = player(*Array(5) { SARDINE to 1 })
        FishingContestItems.handInSardines(player)
        assertEquals(2, player.inv.count(SARDINE))
        FishingContestItems.handInSardines(player)
        assertEquals(0, player.inv.count(SARDINE))
        FishingContestItems.handInSardines(player)
        assertEquals(0, player.inv.count(SARDINE))
    }

    @Test
    fun `a dwarf takes one trophy at a time`() {
        val player = player(TROPHY to 1, TROPHY to 1)
        assertTrue(FishingContestItems.handInTrophy(player))
        assertEquals(1, player.inv.count(TROPHY))
        assertTrue(FishingContestItems.handInTrophy(player))
        assertFalse(FishingContestItems.handInTrophy(player))
    }

    @Test
    fun `spares and worms are refused when they don't fit`() {
        for (item in listOf(PASS, TROPHY, WORM)) {
            val player = fullPlayer()
            assertFalse(FishingContestItems.give(player, item))
            assertEquals(28, player.inv.count(BONES))
        }
        val stacked = fullPlayer(WORM to 1)
        assertTrue(FishingContestItems.give(stacked, WORM))
        assertEquals(2, stacked.inv.count(WORM))
        val maxed = player(WORM to Int.MAX_VALUE)
        assertFalse(FishingContestItems.give(maxed, WORM))
        assertEquals(Int.MAX_VALUE, maxed.inv.count(WORM))
    }

    @Test
    fun `jack takes five coins only when the rod fits`() {
        val poor = player(COINS to 4)
        assertFalse(FishingContestItems.buyRod(poor))
        assertEquals(4, poor.inv.count(COINS))

        val full = fullPlayer(COINS to 6)
        assertFalse(FishingContestItems.buyRod(full))
        assertEquals(6, full.inv.count(COINS))
        assertEquals(0, full.inv.count(ROD))

        val exact = fullPlayer(COINS to 5)
        assertTrue(FishingContestItems.buyRod(exact))
        assertEquals(0, exact.inv.count(COINS))
        assertEquals(1, exact.inv.count(ROD))
        assertEquals(27, exact.inv.count(BONES))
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
            items.forEachIndexed { slot, (item, count) -> inv.set(slot, InvObj(item, count))}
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
