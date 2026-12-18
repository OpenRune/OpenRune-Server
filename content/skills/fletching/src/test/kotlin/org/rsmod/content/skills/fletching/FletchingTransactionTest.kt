package org.rsmod.content.skills.fletching

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.events.PlayerQueueEvents
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.skills.validButtons
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.queue.PlayerQueueList
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class FletchingTransactionTest {
    @Test
    fun `a knife on logs cuts fifteen arrow shafts and pays the row's exact xp`() {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, LOGS)
        f.use(0, 1)
        f.drain()

        assertEquals(0, f.count(LOGS))
        assertEquals(15, f.count(SHAFT))
        assertEquals(1, f.count(KNIFE))
        assertEquals(50, f.fineXp(FLETCHING))
    }

    @Test
    fun `a short stack of shafts makes a partial arrow set and pays xp pro rata`() {
        val f = Fixture()
        f.give(0, HEADLESS, 7)
        f.give(7, BRONZE_HEADS, 7)
        f.use(0, 7)
        f.drain()

        assertEquals(7, f.count(BRONZE_ARROW))
        assertEquals(0, f.count(HEADLESS))
        assertEquals(0, f.count(BRONZE_HEADS))
        val paid = f.fineXp(FLETCHING)
        assertTrue(paid in 1 until 125) { "partial set paid $paid fine xp" }
    }

    @Test
    fun `a full inventory with no room for the output leaves every item untouched`() {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, LOGS)
        f.fillRemaining(SPADE)
        val before = f.snapshot()

        f.use(0, 1)
        f.drain()

        assertEquals(before, f.snapshot())
        assertEquals(1, f.count(LOGS))
        assertEquals(0, f.count(SHAFT))
        assertEquals(0, f.fineXp(FLETCHING))
    }

    @Test
    fun `an output stack at the maximum rolls the whole craft back`() {
        val f = Fixture()
        f.give(0, HEADLESS, 15)
        f.give(15, BRONZE_HEADS, 15)
        f.giveStack(20, BRONZE_ARROW, Int.MAX_VALUE)
        val before = f.snapshot()

        f.use(0, 15)
        f.drain()

        assertEquals(before, f.snapshot())
        assertEquals(Int.MAX_VALUE, f.count(BRONZE_ARROW))
        assertEquals(0, f.fineXp(FLETCHING))
    }

    @Test
    fun `a stale clicked slot does nothing`() {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, LOGS)

        f.use(0, 1, slotOfB = 5)
        f.drain()

        assertEquals(1, f.count(LOGS))
        assertEquals(0, f.count(SHAFT))
    }

    @Test
    fun `losing the knife mid batch stops the run before the next craft`() {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, LOGS, 3)
        f.use(0, 1)
        f.step()
        assertEquals(15, f.count(SHAFT))

        f.remove(KNIFE)
        f.drain()

        assertEquals(15, f.count(SHAFT))
        assertEquals(2, f.count(LOGS))
    }

    @Test
    fun `a batch takes exactly one log per craft and never more than it has`() {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, LOGS, 3)
        f.use(0, 1)
        f.drain()

        assertEquals(0, f.count(LOGS))
        assertEquals(45, f.count(SHAFT))
        assertTrue(f.pending().isEmpty())
    }

    @Test
    fun `repeated clicks over one log make one batch of shafts`() {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, LOGS)
        f.use(0, 1)
        f.use(0, 1)
        f.drain()

        assertEquals(0, f.count(LOGS))
        assertEquals(15, f.count(SHAFT))
    }

    @Test
    fun `every packed row loads with a message and a resolvable output`() {
        val all =
            FletchingDefinitions.cutting +
                FletchingDefinitions.stringing +
                FletchingDefinitions.attaching +
                FletchingDefinitions.gemTips +
                FletchingDefinitions.assembly
        assertEquals(214, all.size)
        for (recipe in all) {
            val name = recipe.output.internalName
            assertTrue(recipe.message.isNotEmpty()) { "$name has no message" }
            assertTrue(recipe.inputs.isNotEmpty()) { "$name has no inputs" }
            assertTrue(recipe.outputAmount > 0) { "$name makes nothing" }
            val max = recipe.outputMax
            if (max != null) {
                assertTrue(max >= recipe.outputAmount) { "$name rolls backwards" }
            }
        }
    }

    @Test
    fun `a spool strings bows without the strings passing through the inventory`() {
        val f = Fixture()
        f.give(0, SPOOL)
        f.give(1, UNSTRUNG_SHORTBOW, 3)
        f.spoolStrings(10)
        f.use(0, 1)
        f.drain()

        assertEquals(3, f.count(SHORTBOW))
        assertEquals(0, f.count(UNSTRUNG_SHORTBOW))
        assertEquals(0, f.count(STRING))
        assertEquals(7, f.spoolStrings())
    }

    @Test
    fun `held strings are spent before the spool's`() {
        val f = Fixture()
        f.give(0, SPOOL)
        f.give(1, UNSTRUNG_SHORTBOW)
        f.give(2, STRING)
        f.spoolStrings(5)
        f.use(0, 1)
        f.drain()

        assertEquals(1, f.count(SHORTBOW))
        assertEquals(0, f.count(STRING))
        assertEquals(5, f.spoolStrings())
    }

    @Test
    fun `an empty spool strings nothing and spends nothing`() {
        val f = Fixture()
        f.give(0, SPOOL)
        f.give(1, UNSTRUNG_SHORTBOW)
        f.spoolStrings(0)
        val before = f.snapshot()

        f.use(0, 1)
        f.drain()

        assertEquals(before, f.snapshot())
        assertEquals(0, f.count(SHORTBOW))
        assertEquals(0, f.spoolStrings())
    }

    @OptIn(InternalApi::class)
    private class Fixture {
        private val events = EventBus()
        private val coroutine = GameCoroutine()
        private val context =
            ProtectedAccessContextFactory.empty()
                .copy(getEventBus = { events }, getAlignment = { TextAlignment() })
        private var result: Result<Unit>? = null
        val player =
            Player().apply {
                client = SilentClient()
                uuid = 802L
                slotId = 1
                assignUid()
                currentMapClock = 100
                processedMapClock = 100
                inv =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())),
                        arrayOfNulls(28),
                    )
                worn =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())),
                        arrayOfNulls(14),
                    )
                statMap.setXP(FLETCHING, 14_000_000)
                statMap.setBaseLevel(FLETCHING, 99)
                statMap.setCurrentLevel(FLETCHING, 99)
            }
        private val initialXp = player.statMap.getFineXP(FLETCHING)

        init {
            val scripts = ScriptContext(events, CheatCommandMap(), EngineQueueCache())
            val xpMods = XpModifiers(emptySet())
            with(CuttingEvents(xpMods)) { scripts.startup() }
            with(AttachingEvents(xpMods)) { scripts.startup() }
            with(StringingEvents(xpMods)) { scripts.startup() }
            with(FletchingQueues(xpMods)) { scripts.startup() }
        }

        fun fineXp(stat: String) = player.statMap.getFineXP(stat) - initialXp

        fun spoolStrings() = player.spoolStrings

        fun spoolStrings(count: Int) {
            player.spoolStrings = count
        }

        fun count(obj: String) = player.inv.count(obj)

        fun give(slot: Int, obj: String, count: Int = 1) {
            if (count == 1) {
                player.inv[slot] = InvObj(obj)
            } else {
                repeat(count) { player.inv[slot + it] = InvObj(obj) }
            }
        }

        fun giveStack(slot: Int, obj: String, count: Int) {
            player.inv[slot] = InvObj(obj, count)
        }

        fun fillRemaining(obj: String) {
            for (slot in player.inv.indices) {
                if (player.inv[slot] == null) player.inv[slot] = InvObj(obj)
            }
        }

        fun remove(obj: String) {
            player.inv[player.inv.indices.first { player.inv[it]?.id == obj.asRSCM() }] = null
        }

        fun snapshot() =
            player.inv.indices
                .mapNotNull { slot -> player.inv[slot]?.let { slot to it.id to it.count } }

        fun pending(): List<PlayerQueueList.Queue> {
            val iterator = player.weakQueueList.iterator() ?: return emptyList()
            return buildList { while (iterator.hasNext()) add(iterator.next()) }
        }

        fun use(a: Int, b: Int, slotOfA: Int = a, slotOfB: Int = b) {
            val first = checkNotNull(player.inv[a]).id
            val second = checkNotNull(player.inv[b]).id
            val key = EventBus.composeLongKey(first, second)
            val forward = events.contains(HeldUEvents.Type::class.java, key)
            val (x, xSlot, y, ySlot) =
                if (forward) listOf(first, slotOfA, second, slotOfB)
                else listOf(second, slotOfB, first, slotOfA)
            val xType = checkNotNull(ServerCacheManager.getItem(x))
            val yType = checkNotNull(ServerCacheManager.getItem(y))
            start { events.publish(this, HeldUEvents.Type(xType, xSlot, yType, ySlot)) }
            answer()
        }

        fun step(): Boolean {
            val iterator = player.weakQueueList.iterator() ?: return false
            val queue = iterator.next()
            iterator.remove()
            player.currentMapClock++
            player.processedMapClock = player.currentMapClock
            start { events.publish(this, PlayerQueueEvents.Protected(queue.args, queue.id)) }
            answer()
            return true
        }

        fun drain() {
            repeat(200) { if (!step()) return }
            error("Fletching queue never emptied")
        }

        private fun answer() {
            repeat(20) {
                if (coroutine.isIdle) {
                    result?.getOrThrow()
                    return
                }
                check(coroutine.isAwaiting(ResumePauseButtonInput::class)) {
                    "Unexpected suspension"
                }
                val input =
                    if (player.ui.containsModal("interface.skillmulti")) {
                        ResumePauseButtonInput(validButtons[0], Int.MAX_VALUE)
                    } else {
                        ResumePauseButtonInput("component.messagebox:continue", -1)
                    }
                coroutine.resumeWith(input)
            }
            error("Interaction did not finish")
        }

        private fun start(block: suspend ProtectedAccess.() -> Unit) {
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
    }

    private class SilentClient : Client<Any, Any> {
        override fun write(message: Any) {}

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private const val FLETCHING = "stat.fletching"
        private const val KNIFE = "obj.knife"
        private const val SPADE = "obj.spade"
        private const val LOGS = "obj.logs"
        private const val SHAFT = "obj.arrow_shaft"
        private const val HEADLESS = "obj.headless_arrow"
        private const val BRONZE_HEADS = "obj.bronze_arrowheads"
        private const val BRONZE_ARROW = "obj.bronze_arrow"
        private const val SPOOL = "obj.bowstring_spool"
        private const val STRING = "obj.bow_string"
        private const val UNSTRUNG_SHORTBOW = "obj.unstrung_shortbow"
        private const val SHORTBOW = "obj.shortbow"
        private val restored = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            val root =
                generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                    .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision =
                Files.readAllLines(root.resolve("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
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
