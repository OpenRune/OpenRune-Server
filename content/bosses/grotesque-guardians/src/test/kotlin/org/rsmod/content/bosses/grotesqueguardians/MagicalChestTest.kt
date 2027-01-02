package org.rsmod.content.bosses.grotesqueguardians

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import io.mockk.every
import io.mockk.mockk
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
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.invtx.set
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.content.other.gravestones.ItemRetrieval
import org.rsmod.content.other.gravestones.deathCoffer
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class MagicalChestTest {
    @Test
    fun `a death keeps three items and sends every other one to the chest`() {
        val f = Fixture()
        f.carry(SHARK to 1, SHARK to 1, MANTA to 1, CAPE to 1, COINS to 5_000)
        f.player.worn.set(3, InvObj(WHIP, 1))

        f.die()

        assertEquals(3, f.player.inv.count { it != null })
        assertTrue(f.player.worn.isEmpty())
        assertEquals(1, f.player.inv.count(WHIP))
        assertEquals(1, f.storage.count(CAPE), "untradeables aren't kept")
        assertTrue(f.service.isLocked(f.player))
        f.assertTotals(SHARK to 2, MANTA to 1, CAPE to 1, COINS to 5_000, WHIP to 1)
    }

    @Test
    fun `an ultimate ironman's items all go to the chest`() {
        val f = Fixture()
        f.carry(SHARK to 1, COINS to 5_000)
        f.player.worn.set(3, InvObj(WHIP, 1))

        f.die(gamemode = PlayerGamemode.ULTIMATE_IRONMAN)

        assertTrue(f.player.inv.isEmpty())
        f.assertStored(SHARK to 1, COINS to 5_000, WHIP to 1)
    }

    @Test
    fun `another death loses the stored items and stores only the new ones`() {
        val f = Fixture()
        f.storage.set(0, InvObj(MANTA, 4))
        f.carry(WHIP to 1, WHIP to 1, WHIP to 1, SHARK to 1)

        f.service.beforeDrops(f.player)
        f.die()

        f.assertStored(SHARK to 1)
    }

    @Test
    fun `nothing can be taken before the fee is paid`() {
        val f = Fixture()
        f.lock(SHARK to 2)

        f.itemOp(slot = 0)
        f.pay()

        assertTrue(f.service.isLocked(f.player))
        f.assertStored(SHARK to 2)
        assertEquals(0, f.player.inv.count(SHARK))
    }

    @Test
    fun `the fee is split over the coffer, carried, stored and banked coins`() {
        val f = Fixture()
        f.lock(SHARK to 1, COINS to 5_000)
        f.player.deathCoffer = 20_000
        f.player.inv.set(0, InvObj(COINS, 20_000))
        f.bank.set(0, InvObj(COINS, 25_000))

        f.pay()
        f.pay()

        assertFalse(f.service.isLocked(f.player))
        assertEquals(0, f.player.deathCoffer)
        assertEquals(0, f.player.inv.count(COINS))
        assertEquals(20_000, f.bank.count(COINS))
        f.assertStored(SHARK to 1)
    }

    @Test
    fun `a fee that is a coin short takes nothing`() {
        val f = Fixture()
        f.lock(SHARK to 1, COINS to 5_000)
        f.player.deathCoffer = 20_000
        f.player.inv.set(0, InvObj(COINS, 24_999))

        f.pay()

        assertTrue(f.service.isLocked(f.player))
        assertEquals(20_000, f.player.deathCoffer)
        assertEquals(24_999, f.player.inv.count(COINS))
        f.assertStored(SHARK to 1, COINS to 5_000)
    }

    @Test
    fun `a stack of unstackables is taken as far as it fits and only once`() {
        val f = Fixture()
        f.storage.set(0, InvObj(SHARK, 5))
        for (slot in 0 until 25) f.player.inv.set(slot, InvObj(MANTA, 1))

        f.takeAll()
        f.takeAll()

        assertEquals(3, f.player.inv.count(SHARK))
        f.assertStored(SHARK to 2)

        f.player.inv.fillNulls()
        f.itemOp(slot = 0)
        f.itemOp(slot = 0)
        f.takeAll()

        assertEquals(2, f.player.inv.count(SHARK))
        assertTrue(f.storage.isEmpty())
    }

    @Test
    fun `a stack that would overflow the inventory leaves its remainder stored`() {
        val f = Fixture()
        f.storage.set(0, InvObj(COINS, 100))
        f.player.inv.set(0, InvObj(COINS, Int.MAX_VALUE - 40))

        f.takeAll()

        val total = f.player.inv.count(COINS).toLong() + f.storage.count(COINS)
        assertEquals(Int.MAX_VALUE.toLong() + 60, total)
    }

    @Test
    fun `the brittle key is spent once and opens the roof for good`() {
        val f = Fixture()
        f.carry(KEY to 1, KEY to 1)

        assertTrue(f.spendKey())
        assertFalse(f.spendKey())

        assertEquals(1, f.player.inv.count(KEY))
        assertEquals(1, f.player.vars["varbit.gargboss_unlocked_roof"])
    }

    @Test
    fun `without a key the roof stays locked`() {
        val f = Fixture()

        assertFalse(f.spendKey())

        assertEquals(0, f.player.vars["varbit.gargboss_unlocked_roof"])
    }

    private class Fixture {
        private val prices =
            object : MarketPrices {
                override fun get(type: ItemServerType): Int? =
                    PRICES[type.internalName]
            }
        private val retrieval = ItemRetrieval(prices)
        private val events = EventBus()

        val service = MagicalChestRetrieval(WorldQueueList())

        @OptIn(InternalApi::class)
        val player =
            Player().apply {
                uuid = 43L
                slotId = 1
                assignUid()
                coords = CoordGrid(1697, 4575, 0)
                currentMapClock = 100
                processedMapClock = 100
                inv = Inventory(inventoryType("inv.inv"), arrayOfNulls(28))
                worn = Inventory(inventoryType("inv.worn"), arrayOfNulls(14))
            }

        val storage: Inventory
            get() = service.storage(player)

        val bank: Inventory
            get() = player.invMap.getOrPut("inv.bank")

        fun carry(vararg objs: Pair<String, Int>) {
            for ((slot, obj) in objs.withIndex()) {
                player.inv.set(slot, InvObj(obj.first, obj.second))
            }
        }

        fun lock(vararg objs: Pair<String, Int>) {
            for ((slot, obj) in objs.withIndex()) storage.set(slot, InvObj(obj.first, obj.second))
            service.setLocked(player, true)
        }

        fun die(gamemode: Int = PlayerGamemode.NORMAL) {
            player.gamemode = gamemode
            val instances = mockk<InstanceManager>()
            every { instances.sessionForPlayer(player) } returns
                mockk { every { key } returns "grotesque_guardians" }
            val context =
                PlayerDeathContext(
                    player = player,
                    coords = player.coords,
                    inWilderness = false,
                    wildernessLevel = -1,
                    inRevenantCaves = false,
                    inInstance = true,
                    isSkulled = false,
                    hasProtectItem = false,
                    recentPvpDamage = false,
                    gamemode = gamemode,
                    killer = null,
                )
            val handling = checkNotNull(RoofDeathHook(instances, service).handleDeath(context))
            // Any drop to the floor would hit one of the strict mocks.
            val drops = PlayerDeathDrops(mockk(), mockk(), prices, mockk(), emptySet(), mockk())
            val result = drops.selectDrops(player, context, handling)
            drops.applyDrops(player, result, handling, player.coords)
        }

        private fun access() =
            ProtectedAccess(
                player,
                GameCoroutine("magical-chest-test"),
                ProtectedAccessContextFactory.empty().copy(getEventBus = { events }),
            )

        fun spendKey(): Boolean =
            with(SlayerRoof(BossInstanceRegistry(), service)) { access().spendKey() }

        fun pay() = with(retrieval) { access().pay(service) }

        fun takeAll() = with(retrieval) { access().takeAll(service) }

        fun itemOp(slot: Int) = with(retrieval) { access().itemOp(service, slot, IfButtonOp.Op2) }

        fun assertStored(vararg expected: Pair<String, Int>) {
            val stored = storage.filterNotNull { true }.associate { it.id to it.count }
            assertEquals(expected.associate { InvObj(it.first, 1).id to it.second }, stored)
        }

        fun assertTotals(vararg expected: Pair<String, Int>) {
            for ((obj, count) in expected) {
                val total = player.inv.count(obj) + player.worn.count(obj) + storage.count(obj)
                assertEquals(count, total, obj)
            }
        }
    }

    companion object {
        private const val KEY = "obj.slayer_roof_key"
        private const val SHARK = "obj.shark"
        private const val MANTA = "obj.mantaray"
        private const val COINS = "obj.coins"
        private const val WHIP = "obj.abyssal_whip"
        private const val CAPE = "obj.tzhaar_cape_fire"
        private val PRICES = mapOf(WHIP to 1_000_000, MANTA to 2_000, SHARK to 900, CAPE to 1)

        private val restored = mutableListOf<() -> Unit>()

        private fun inventoryType(name: String) =
            checkNotNull(ServerCacheManager.getInventory(name))

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(243).close()
            for ((owner, name) in
                listOf(
                    "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                    "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
                )) {
                val field =
                    Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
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
