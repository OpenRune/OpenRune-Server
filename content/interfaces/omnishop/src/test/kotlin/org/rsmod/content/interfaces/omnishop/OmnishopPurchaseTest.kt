package org.rsmod.content.interfaces.omnishop

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import java.nio.file.Files
import java.nio.file.Path
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import net.rsprot.protocol.game.outgoing.varp.VarpSmall
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class OmnishopPurchaseTest {
    @Test
    fun `repeated purchases only spend what is owned across every currency`() {
        val f = Fixture()
        f.player.inv.set(0, InvObj("obj.forestry_currency", 40))
        f.player.inv.set(1, InvObj("obj.cert_oak_logs", 20))
        f.player.inv.set(2, InvObj("obj.cert_willow_logs", 10))
        f.buy(BLADE, 4)
        assertEquals(2, f.count("obj.forestry_secateurs_blade"))
        assertEquals(0, f.count("obj.forestry_currency"))
        assertEquals(0, f.count("obj.cert_oak_logs"))
        assertEquals(0, f.count("obj.cert_willow_logs"))
        f.buy(BLADE, 4)
        assertEquals(2, f.count("obj.forestry_secateurs_blade"))
    }

    @Test
    fun `full inventory keeps every item and partial space buys only what fits`() {
        val f = Fixture()
        f.player.inv.set(0, InvObj("obj.forestry_currency", 10000))
        f.fill(28)
        val before = f.player.inv.objs.toList()
        f.buy(CAPE_POUCH, 3)
        assertEquals(before, f.player.inv.objs.toList())
        f.player.inv.set(26, null)
        f.player.inv.set(27, null)
        f.buy(CAPE_POUCH, 3)
        assertEquals(2, f.count("obj.forestry_cape_pouch"))
        assertEquals(5000, f.count("obj.forestry_currency"))
    }

    @Test
    fun `object currency can be paid with noted and unnoted logs in one purchase`() {
        val f = Fixture()
        f.player.inv.set(0, InvObj("obj.forestry_currency", 20))
        f.player.inv.set(1, InvObj("obj.cert_oak_logs", 8))
        f.player.inv.set(2, InvObj("obj.oak_logs"))
        f.player.inv.set(3, InvObj("obj.oak_logs"))
        f.player.inv.set(4, InvObj("obj.cert_willow_logs", 5))
        f.fill(28)
        f.buy(BLADE, 1)
        assertEquals(1, f.count("obj.forestry_secateurs_blade"))
        assertEquals(0, f.count("obj.forestry_currency"))
        assertEquals(0, f.count("obj.cert_oak_logs"))
        assertEquals(0, f.count("obj.oak_logs"))
        assertEquals(0, f.count("obj.cert_willow_logs"))
        assertEquals(23, f.count("obj.spade"))
    }

    @Test
    fun `noted output merges into a full inventory without replacing other items`() {
        val f = Fixture()
        val coins = f.type("obj.coins")
        val logs = f.type("obj.oak_logs")
        f.player.inv.set(0, InvObj(checkNotNull(ServerCacheManager.getItem(logs.certlink)), 4))
        f.player.inv.set(1, InvObj(coins, 30))
        f.fill(28)
        assertEquals(3, f.purchase(listOf(OmnishopPayment(listOf(coins), 10)), logs, requested = 3, cert = true))
        assertEquals(7, f.player.inv[0]?.count)
        assertEquals(logs.certlink, f.player.inv[0]?.id)
        assertEquals(0, f.count("obj.oak_logs"))
        assertEquals(26, f.count("obj.spade"))
    }

    @Test
    fun `wrong shop closed shop invalid index and unavailable option cannot spend anything`() {
        val f = Fixture()
        f.player.inv.set(0, InvObj("obj.forestry_currency", 300))
        f.player.inv.set(1, InvObj("obj.cert_oak_logs", 300))
        f.player.inv.set(2, InvObj("obj.cert_willow_logs", 300))
        val before = f.player.inv.objs.toList()
        f.buy(-1, 1)
        f.buy(100, 1)
        f.buy(BLADE, 0)
        f.buy(BLADE, 5)
        f.buy(BLADE, Int.MAX_VALUE)
        f.buy(PHEASANT_FEATHERS, 1)
        f.buy(BLADE, 1, shop = -1)
        f.player.omnishopLastShop = -1
        f.buy(BLADE, 1)
        assertEquals(before, f.player.inv.objs.toList())
    }

    @Test
    fun `inventory currency payment frees a slot and a failed payment rolls back every deletion`() {
        val f = Fixture()
        val coins = f.type("obj.coins")
        val spade = f.type("obj.spade")
        val payments = listOf(OmnishopPayment(listOf(coins), 25))
        f.player.inv.set(0, InvObj(coins, 100))
        f.fill(28)
        val before = f.player.inv.objs.toList()
        assertEquals(0, f.purchase(payments, spade))
        assertEquals(before, f.player.inv.objs.toList())
        f.player.inv.set(0, InvObj(coins, 25))
        assertEquals(1, f.purchase(payments, spade))
        assertEquals(0, f.count("obj.coins"))
        assertEquals(28, f.count("obj.spade"))
    }

    @Test
    fun `unaffordable second payment leaves the first currency untouched`() {
        val f = Fixture()
        val coins = f.type("obj.coins")
        f.player.inv.set(0, InvObj(coins, 100))
        val payments = listOf(
            OmnishopPayment(listOf(coins), 25),
            OmnishopPayment(listOf(f.type("obj.oak_logs")), 1),
        )
        assertEquals(0, f.purchase(payments, f.type("obj.spade")))
        assertEquals(100, f.count("obj.coins"))
        assertEquals(0, f.count("obj.spade"))
    }

    @Test
    fun `stack overflow and oversized prices cannot spend or wrap the output count`() {
        val f = Fixture()
        val coins = f.type("obj.coins")
        val logs = f.type("obj.oak_logs")
        f.player.inv.set(0, InvObj(coins, Int.MAX_VALUE - 2))
        f.player.inv.set(1, InvObj(logs, 5))
        assertEquals(0, f.purchase(listOf(OmnishopPayment(listOf(logs), 1)), coins, multiplier = 3))
        assertEquals(Int.MAX_VALUE - 2, f.count("obj.coins"))
        assertEquals(5, f.count("obj.oak_logs"))
        assertEquals(0, f.purchase(listOf(OmnishopPayment(listOf(logs), Int.MAX_VALUE.toLong() + 1)), coins))
        assertEquals(5, f.count("obj.oak_logs"))
        f.player.inv.set(0, InvObj(coins, Int.MAX_VALUE - 3))
        assertEquals(1, f.purchase(listOf(OmnishopPayment(listOf(logs), 1)), coins, multiplier = 3, requested = 50))
        assertEquals(Int.MAX_VALUE, f.count("obj.coins"))
        assertEquals(4, f.count("obj.oak_logs"))
        assertEquals(0, f.purchase(listOf(OmnishopPayment(listOf(logs), 1)), coins, multiplier = Int.MAX_VALUE))
        assertEquals(4, f.count("obj.oak_logs"))
    }

    @Test
    fun `sale rolls back without output space and can use its freed source slot`() {
        val f = Fixture()
        f.player.inv.set(0, InvObj("obj.forestry_pheasant_feathers", 2))
        f.fill(28)
        f.sell("obj.forestry_pheasant_feathers", 1)
        assertEquals(2, f.count("obj.forestry_pheasant_feathers"))
        assertEquals(0, f.count("obj.forestry_currency"))
        f.player.inv.set(0, InvObj("obj.forestry_pheasant_feathers"))
        f.sell("obj.forestry_pheasant_feathers", 1)
        assertEquals(0, f.count("obj.forestry_pheasant_feathers"))
        assertEquals(5, f.count("obj.forestry_currency"))
        assertEquals(27, f.count("obj.spade"))
    }

    @Test
    fun `sale cannot overflow the currency stack or sell an item the shop does not take`() {
        val f = Fixture()
        f.player.inv.set(0, InvObj("obj.forestry_currency", Int.MAX_VALUE - 4))
        f.player.inv.set(1, InvObj("obj.forestry_pheasant_feathers", 3))
        f.player.inv.set(2, InvObj("obj.forestry_kit"))
        f.sell("obj.forestry_pheasant_feathers", 3)
        assertEquals(Int.MAX_VALUE - 4, f.count("obj.forestry_currency"))
        assertEquals(3, f.count("obj.forestry_pheasant_feathers"))
        f.sell("obj.forestry_kit", 1)
        assertEquals(1, f.count("obj.forestry_kit"))
        f.sell("obj.forestry_pheasant_feathers", 0)
        assertEquals(3, f.count("obj.forestry_pheasant_feathers"))
    }

    @Test
    fun `asking again for the selected item only repeats its text`() {
        val f = Fixture()
        f.requestInfo(BLADE)
        assertEquals(1, f.sent<VarpSmall>())
        assertEquals(1, f.sent<RunClientScript>())
        f.requestInfo(BLADE)
        assertEquals(1, f.sent<VarpSmall>())
        assertEquals(2, f.sent<RunClientScript>())
        f.requestInfo(CAPE_POUCH)
        assertEquals(2, f.sent<VarpSmall>())
    }

    @Test
    fun `stock without its own shop text shows the examine text`() {
        val stock = OmnishopStock.all("dbrow.ent_totems_shop".asRSCM(RSCMType.DBROW))
        val knife = stock.single { it.obj.isType("obj.fletching_knife") }
        assertEquals("A crafty looking knife.", knife.description())
        assertEquals(emptyList<String>(), stock.filter { it.description().isBlank() }.map { it.obj.internalName })
    }

    @Test
    fun `varp purchase with the exact balance spends every currency and grants the item`() {
        val f = Fixture(shopName = MIXOLOGY_SHOP)
        f.setVar(MOX, 420)
        f.setVar(AGA, 70)
        f.setVar(LYE, 30)
        f.buy(LOW_PACK, 1)
        assertEquals(1, f.count("obj.mm_potion_pack_low"))
        assertEquals(0, f.varOf(MOX))
        assertEquals(0, f.varOf(AGA))
        assertEquals(0, f.varOf(LYE))
    }

    @Test
    fun `varp purchase one short of a single currency spends nothing`() {
        val f = Fixture(shopName = MIXOLOGY_SHOP)
        f.setVar(MOX, 420)
        f.setVar(AGA, 70)
        f.setVar(LYE, 29)
        f.buy(LOW_PACK, 1)
        assertEquals(0, f.count("obj.mm_potion_pack_low"))
        assertEquals(420, f.varOf(MOX))
        assertEquals(70, f.varOf(AGA))
        assertEquals(29, f.varOf(LYE))
    }

    @Test
    fun `mixed object and varp cost with a full inventory spends no varp`() {
        val f = Fixture()
        val coins = f.type("obj.coins")
        val logs = f.type("obj.oak_logs")
        val payments = listOf(OmnishopPayment(listOf(coins), 25))
        val varPayments = listOf(OmnishopVarPayment(MOX, 100))
        f.setVar(MOX, 100)
        f.player.inv.set(0, InvObj(coins, 100))
        f.fill(28)
        f.player.inv.set(1, InvObj("obj.spade"))
        val before = f.player.inv.objs.toList()
        assertEquals(0, f.purchase(payments, logs, varPayments = varPayments))
        assertEquals(before, f.player.inv.objs.toList())
        assertEquals(100, f.varOf(MOX))
        f.player.inv.set(1, null)
        assertEquals(1, f.purchase(payments, logs, varPayments = varPayments))
        assertEquals(75, f.count("obj.coins"))
        assertEquals(1, f.count("obj.oak_logs"))
        assertEquals(0, f.varOf(MOX))
    }

    @Test
    fun `varp quantity is bounded by the balance and an overflowing grant spends nothing`() {
        val f = Fixture()
        val coins = f.type("obj.coins")
        val logs = f.type("obj.oak_logs")
        f.setVar(MOX, 250)
        assertEquals(2, f.purchase(emptyList(), logs, requested = 50,
            varPayments = listOf(OmnishopVarPayment(MOX, 100))))
        assertEquals(50, f.varOf(MOX))
        assertEquals(2, f.count("obj.oak_logs"))
        f.player.inv.set(5, InvObj(coins, Int.MAX_VALUE - 2))
        assertEquals(0, f.purchase(emptyList(), coins, multiplier = 3,
            varPayments = listOf(OmnishopVarPayment(MOX, 10))))
        assertEquals(50, f.varOf(MOX))
        assertEquals(Int.MAX_VALUE - 2, f.count("obj.coins"))
        f.setVar(MOX, Int.MAX_VALUE)
        assertEquals(1, f.purchase(emptyList(), logs, requested = 50,
            varPayments = listOf(OmnishopVarPayment(MOX, Int.MAX_VALUE.toLong()))))
        assertEquals(0, f.varOf(MOX))
        assertEquals(0, f.purchase(emptyList(), logs,
            varPayments = listOf(OmnishopVarPayment(MOX, Int.MAX_VALUE.toLong() + 1))))
    }

    @Test
    fun `varp sale refunds forty percent of the buy price and rolls back when it cannot be credited`() {
        val f = Fixture(shopName = MIXOLOGY_SHOP)
        f.player.inv.set(0, InvObj("obj.mm_potion_pack_low"))
        f.sell("obj.mm_potion_pack_low", 1)
        assertEquals(0, f.count("obj.mm_potion_pack_low"))
        assertEquals(168, f.varOf(MOX))
        assertEquals(28, f.varOf(AGA))
        assertEquals(12, f.varOf(LYE))
        f.player.inv.set(0, InvObj("obj.mm_potion_pack_low"))
        f.setVar(MOX, Int.MAX_VALUE - 100)
        f.sell("obj.mm_potion_pack_low", 1)
        assertEquals(1, f.count("obj.mm_potion_pack_low"))
        assertEquals(Int.MAX_VALUE - 100, f.varOf(MOX))
        assertEquals(28, f.varOf(AGA))
    }

    @OptIn(InternalApi::class)
    @Test
    fun `a buy hook can gate a purchase and a failed gate spends nothing`() {
        val gate = object : OmnishopBuyHook {
            override fun denial(player: Player, stockRow: Int) =
                if (player.statBase("stat.herblore") < 60) "gated" else null
        }
        val f = Fixture(setOf(gate), MIXOLOGY_SHOP)
        for (stat in listOf(MOX, AGA, LYE)) f.setVar(stat, 1000)
        f.player.statMap.setBaseLevel("stat.herblore", 59)
        f.buy(LOW_PACK, 1)
        assertEquals(0, f.count("obj.mm_potion_pack_low"))
        assertEquals(1000, f.varOf(MOX))
        f.player.statMap.setBaseLevel("stat.herblore", 60)
        f.buy(LOW_PACK, 1)
        assertEquals(1, f.count("obj.mm_potion_pack_low"))
        assertEquals(580, f.varOf(MOX))
    }

    @Test
    fun `a zero multiplier row replaced by a hook grants no item and the hook can refuse repeats`() {
        val storage = "dbrow.mixology_stock_potion_storage".asRSCM(RSCMType.DBROW)
        val unlocked = "varbit.mm_potion_storage_unlocked"
        val hook = object : OmnishopBuyHook {
            override fun denial(player: Player, stockRow: Int) =
                if (stockRow == storage && player.vars[unlocked] == 1) "already" else null

            override fun replacesObj(stockRow: Int) = stockRow == storage

            override fun purchased(
                player: Player,
                shopRow: Int,
                stockRow: Int,
                obj: Int,
                quantity: Int,
            ) {
                if (stockRow == storage) VarPlayerIntMapSetter.set(player, unlocked, 1)
            }
        }
        val f = Fixture(setOf(hook), MIXOLOGY_SHOP)
        for (stat in listOf(MOX, AGA, LYE)) f.setVar(stat, 10000)
        f.buy(POTION_STORAGE, 1)
        assertEquals(1, f.player.vars[unlocked])
        assertEquals(0, f.count("obj.mm_potion_storage_unlock_dummy"))
        assertEquals(2250, f.varOf(MOX))
        f.buy(POTION_STORAGE, 1)
        assertEquals(2250, f.varOf(MOX))
        assertEquals(0, f.count("obj.mm_potion_storage_unlock_dummy"))
    }

    @Test
    fun `purchase caps refuse a quantity above the row restriction`() {
        val f = Fixture(shopName = MIXOLOGY_SHOP)
        for (stat in listOf(MOX, AGA, LYE)) f.setVar(stat, 100000)
        f.buy(ALCHEMIST_BODY, 2)
        assertEquals(0, f.count("obj.mm_alchemist_body"))
        assertEquals(100000, f.varOf(MOX))
        f.buy(ALCHEMIST_BODY, 1)
        assertEquals(1, f.count("obj.mm_alchemist_body"))
    }

    private class Fixture(
        hooks: Set<OmnishopBuyHook> = emptySet(),
        shopName: String = "dbrow.forestry_shop",
    ) {
        private val events = EventBus()
        private val coroutine = GameCoroutine("omnishop-test")
        private val script = OmnishopScript(hooks)
        private val shop = shopName.asRSCM(RSCMType.DBROW)
        val messages = mutableListOf<Any>()

        @OptIn(InternalApi::class)
        val player = Player().apply {
            client = RecordingClient(messages)
            uuid = 798L
            slotId = 1
            assignUid()
            inv = Inventory("inv.inv", 28)
            activeCoroutine = coroutine
            omnishopLastShop = shop
            processedMapClock = 1
        }
        private val access = ProtectedAccess(player, coroutine,
            ProtectedAccessContextFactory.empty().copy(getEventBus = { events }))

        fun buy(index: Int, option: Int, shop: Int = this.shop) {
            with(script) { access.buy(shop, index, option) }
        }
        fun sell(obj: String, quantity: Int) {
            with(script) { access.sell(type(obj), quantity) }
        }
        fun requestInfo(index: Int) {
            with(script) { access.sendInfo(shop, index) }
        }
        inline fun <reified T> sent() = messages.count { it is T }
        fun type(obj: String) = checkNotNull(ServerCacheManager.getItem(obj))
        fun count(obj: String) = player.inv.physicalCount(obj)
        fun fill(count: Int) {
            for (slot in 0 until count) if (player.inv[slot] == null) player.inv.set(slot, InvObj("obj.spade"))
        }
        fun setVar(variable: String, value: Int) = VarPlayerIntMapSetter.set(player, variable, value)
        fun varOf(variable: String) = player.vars[variable]
        fun purchase(payments: List<OmnishopPayment>, output: ItemServerType, multiplier: Int = 1,
            requested: Int = 1, cert: Boolean = false,
            varPayments: List<OmnishopVarPayment> = emptyList()) =
            buyOmnishopStock(player, payments, output, multiplier, requested, cert, varPayments)
    }

    private class RecordingClient(private val messages: MutableList<Any>) : Client<Any, Any> {
        override fun write(message: Any) {
            messages += message
        }
        override fun close() {}
        override fun read(player: Player) {}
        override fun flush() {}
        override fun flushHighPriority() {}
        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private const val BLADE = 1
        private const val CAPE_POUCH = 6
        private const val PHEASANT_FEATHERS = 3
        private const val MIXOLOGY_SHOP = "dbrow.mixology_rewards"
        private const val LOW_PACK = 0
        private const val ALCHEMIST_BODY = 4
        private const val POTION_STORAGE = 8
        private const val MOX = "varp.mixology_mox_points"
        private const val AGA = "varp.mixology_aga_points"
        private const val LYE = "varp.mixology_lye_points"
        private val RESTORED = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic @BeforeAll fun cache() {
            val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision = Files.readAllLines(root.resolve("game.yml"))
                .first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                RESTORED += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            RESTORED += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic @AfterAll fun restore() {
            RESTORED.asReversed().forEach { it() }
            RESTORED.clear()
        }
    }
}
