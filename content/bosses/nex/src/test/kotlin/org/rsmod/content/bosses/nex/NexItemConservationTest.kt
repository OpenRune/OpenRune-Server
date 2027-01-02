package org.rsmod.content.bosses.nex

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class NexItemConservationTest {

    @Test
    fun `zaryte crossbow consumes exactly its parts`() {
        val f = Fixture()
        f.give(CROSSBOW to 1, HORN to 1, SHARD to 300)
        f.heldU(HORN, CROSSBOW)
        assertEquals(mapOf(ZARYTE to 1, SHARD to 50), f.counts())
    }

    @Test
    fun `zaryte crossbow keeps every part when one vanishes mid-craft`() {
        val f = Fixture()
        f.give(CROSSBOW to 1, HORN to 1, SHARD to 250)
        f.heldU(HORN, CROSSBOW, finish = false)
        f.remove(SHARD, 1)
        val before = f.counts()
        f.finish()
        assertEquals(before, f.counts())
    }

    @Test
    fun `zaryte crossbow repeated without parts makes no second crossbow`() {
        val f = Fixture()
        f.give(CROSSBOW to 1, HORN to 1, SHARD to 250)
        f.heldU(HORN, CROSSBOW)
        f.give(CROSSBOW to 1, HORN to 1)
        val before = f.counts()
        f.heldU(HORN, CROSSBOW)
        assertEquals(before, f.counts())
    }

    @Test
    fun `key shards combine into one key per fifty`() {
        val f = Fixture()
        f.give(KEY_SHARD to 120)
        f.op1(KEY_SHARD)
        assertEquals(mapOf(KEY_SHARD to 70, KEY to 1), f.counts())
    }

    @Test
    fun `key shards in a full pack only combine when the stack empties`() {
        val f = Fixture()
        f.give(KEY_SHARD to 60)
        f.fill()
        val before = f.counts()
        f.op1(KEY_SHARD)
        assertEquals(before, f.counts())

        val g = Fixture()
        g.give(KEY_SHARD to 50)
        g.fill()
        g.op1(KEY_SHARD)
        assertEquals(1, g.counts()[KEY])
        assertEquals(null, g.counts()[KEY_SHARD])
    }

    @Test
    fun `key shards stop at the key limit`() {
        val f = Fixture()
        f.give(KEY_SHARD to 200, KEY to 3)
        val before = f.counts()
        f.op1(KEY_SHARD)
        assertEquals(before, f.counts())
    }

    @Test
    fun `nihil shard crushes one shard into one dust`() {
        val f = Fixture()
        f.give(SHARD to 10, MORTAR to 1)
        f.heldU(SHARD, MORTAR)
        f.heldU(SHARD, MORTAR)
        assertEquals(mapOf(SHARD to 8, DUST to 2, MORTAR to 1), f.counts())
    }

    @Test
    fun `nihil shard in a full pack crushes nothing`() {
        val f = Fixture()
        f.give(SHARD to 10, MORTAR to 1)
        f.fill()
        val before = f.counts()
        f.heldU(SHARD, MORTAR)
        assertEquals(before, f.counts())
    }

    @Test
    fun `forge melts one chestplate into three components`() {
        val f = Fixture()
        f.give(CHESTPLATE to 1)
        f.melt()
        assertEquals(mapOf(COMPONENT to 3), f.counts())
    }

    @Test
    fun `forge keeps the armour when it vanishes before melting`() {
        val f = Fixture()
        f.give(CHESTPLATE to 1, COMPONENT to 1)
        f.melt(finish = false)
        f.remove(CHESTPLATE, 1)
        val before = f.counts()
        f.finish()
        assertEquals(before, f.counts())
    }

    @Test
    fun `torva repair consumes the broken piece and its components`() {
        val f = Fixture()
        f.give(BROKEN_CHEST to 1, COMPONENT to 5, HAMMER to 1)
        f.repair()
        assertEquals(mapOf(TORVA_CHEST to 1, COMPONENT to 3, HAMMER to 1), f.counts())
    }

    @Test
    fun `torva repair keeps everything when components vanish mid-repair`() {
        val f = Fixture()
        f.give(BROKEN_CHEST to 1, COMPONENT to 2, HAMMER to 1)
        f.repair(finish = false)
        f.remove(COMPONENT, 1)
        val before = f.counts()
        f.finish()
        assertEquals(before, f.counts())
    }

    @Test
    fun `torva repair repeated without a broken piece repairs nothing`() {
        val f = Fixture()
        f.give(BROKEN_CHEST to 1, COMPONENT to 4, HAMMER to 1)
        f.repair()
        val before = f.counts()
        f.repair()
        assertEquals(before, f.counts())
    }

    @OptIn(InternalApi::class)
    private class Fixture {
        private val events = EventBus()
        private val coroutine = GameCoroutine("nex-item-test")
        private var result: Result<Unit>? = null
        private val context =
            ProtectedAccessContextFactory.empty().copy(
                getEventBus = { events },
                getAlignment = { TextAlignment() },
            )

        val player =
            Player().apply {
                client = SilentClient
                uuid = 565L
                observerUUID = 565L
                slotId = 1
                assignUid()
                coords = CoordGrid(2900, 5200, 0)
                currentMapClock = 100
                processedMapClock = 100
                inv = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())), arrayOfNulls(28))
                worn = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())), arrayOfNulls(14))
                statMap.setBaseLevel("stat.smithing", 99)
                statMap.setCurrentLevel("stat.smithing", 99)
            }

        init {
            with(NexItems()) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }
            with(NexForge()) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }
        }

        fun give(vararg objs: Pair<String, Int>) {
            for ((obj, count) in objs) {
                if (type(obj).isStackable) {
                    player.inv.set(player.inv.indexOfFirst { it == null }, InvObj(obj, count))
                } else {
                    repeat(count) { player.inv.set(player.inv.indexOfFirst { it == null }, InvObj(obj, 1))}
                }
            }
        }

        fun fill() {
            while (player.inv.any { it == null }) give(FILLER to 1)
        }

        fun remove(obj: String, count: Int) {
            val slot = slotOf(obj)
            val left = player.inv[slot]!!.count - count
            player.inv.set(slot, if (left > 0) InvObj(obj, left) else null)
        }

        fun counts(): Map<String, Int> =
            TRACKED.associateWith { obj -> player.inv.filterNotNull().filter { it.id == obj.asRSCM(RSCMType.OBJ) }.sumOf { it.count } }
                .filterValues { it > 0 }

        fun heldU(first: String, second: String, finish: Boolean = true) {
            start {
                events.publish(this, HeldUEvents.Type(type(first), slotOf(first), type(second), slotOf(second)))
            }
            if (finish) finish()
        }

        fun op1(obj: String) {
            val slot = slotOf(obj)
            start { events.publish(this, HeldObjEvents.Op1(slot, player.inv[slot]!!, type(obj), player.inv)) }
            finish()
        }

        fun melt(finish: Boolean = true) {
            val type = checkNotNull(ServerCacheManager.getObject(NexForgeData.FORGE.asRSCM(RSCMType.LOC)))
            val loc = BoundLocInfo(player.coords.translateZ(1), LocEntity(type.id, 10, 0), 0, 1, 1, 0)
            start { events.publish(this, LocEvents.Op1(loc, loc, type)) }
            if (finish) finish() else untilDelayed()
        }

        fun repair(finish: Boolean = true) {
            val anvil =
                BoundLocInfo(CoordGrid(2900, 5200, 0), LocEntity(NexForgeData.ANVIL.asRSCM(RSCMType.LOC), 10, 0), 0, 1, 1, 0)
            start { with(NexAnvil()) { use(anvil) } }
            if (finish) finish() else untilDelayed()
        }

        fun finish() {
            repeat(200) {
                if (coroutine.isIdle) return
                advance()
            }
            fail<Unit>("Action did not finish")
        }

        private fun untilDelayed() {
            repeat(50) {
                if (coroutine.isIdle) fail<Unit>("Action finished before its delay")
                if (!coroutine.isAwaiting(ResumePauseButtonInput::class)) return
                advance()
            }
            fail<Unit>("Action never reached its delay")
        }

        private fun start(block: suspend ProtectedAccess.() -> Unit) {
            while (player.isDelayed) tick()
            result = null
            player.activeCoroutine = coroutine
            val body: suspend () -> Unit = { ProtectedAccess(player, coroutine, context).block() }
            body.startCoroutine(
                object : Continuation<Unit> {
                    override val context = EmptyCoroutineContext

                    override fun resumeWith(result: Result<Unit>) {
                        this@Fixture.result = result
                    }
                }
            )
            result?.getOrThrow()
        }

        private fun advance() {
            if (coroutine.isAwaiting(ResumePauseButtonInput::class)) {
                val component =
                    when {
                        player.ui.containsModal("interface.chatmenu") -> "component.chatmenu:options"
                        player.ui.containsModal("interface.objectbox") -> "component.objectbox:universe"
                        else -> "component.messagebox:continue"
                    }
                val sub = if (component == "component.chatmenu:options") 1 else -1
                coroutine.resumeWith(ResumePauseButtonInput(component, sub))
            } else {
                tick()
                coroutine.advance()
            }
            result?.getOrThrow()
        }

        private fun tick() {
            player.currentMapClock++
            player.processedMapClock = player.currentMapClock
        }

        private fun slotOf(obj: String): Int =
            player.inv.indexOfFirst { it?.id == obj.asRSCM(RSCMType.OBJ) }.also { check(it >= 0) { "No $obj" } }

        private fun type(obj: String) = checkNotNull(ServerCacheManager.getItem(obj.asRSCM(RSCMType.OBJ)))
    }

    private object SilentClient : Client<Any, Any> {
        override fun write(message: Any) {}

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private const val CROSSBOW = "obj.acb"
        private const val HORN = "obj.nihil_horn"
        private const val SHARD = "obj.nihil_shard"
        private const val ZARYTE = "obj.zaryte_xbow"
        private const val DUST = "obj.nihil_dust"
        private const val MORTAR = "obj.pestle_and_mortar"
        private const val KEY_SHARD = "obj.ecumenical_key_shard"
        private const val KEY = "obj.ecumenical_key"
        private const val CHESTPLATE = "obj.bandos_chestplate"
        private const val COMPONENT = "obj.bandosian_component"
        private const val BROKEN_CHEST = "obj.broken_torva_chest"
        private const val TORVA_CHEST = "obj.torva_chest"
        private const val HAMMER = "obj.hammer"
        private const val FILLER = "obj.beer"

        private val TRACKED =
            listOf(
                CROSSBOW,
                HORN,
                SHARD,
                ZARYTE,
                DUST,
                MORTAR,
                KEY_SHARD,
                KEY,
                CHESTPLATE,
                COMPONENT,
                BROKEN_CHEST,
                TORVA_CHEST,
                HAMMER,
            )

        private val RESTORED = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
            for ((owner, name) in
                listOf(
                    "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                    "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
                )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                RESTORED += { field.set(null, old) }
            }
            val storage = InvVirtualStorageHolder.instance
            RESTORED += { InvVirtualStorageHolder.instance = storage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            RESTORED.asReversed().forEach { it() }
            RESTORED.clear()
        }
    }
}
