package org.rsmod.content.areas.city.draynor.npcs

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import io.mockk.every
import io.mockk.mockk
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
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
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.shops.Shops
import org.rsmod.content.quest.area.alkharid.princealirescue.DisguiseMakers
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class DraynorTradesTest {
    @Test
    fun `full packs preserve every input when payment stacks remain`() {
        for (blue in listOf(false, true)) {
            val f = Fixture(blue, coins = 100, leaves = 3, freeSlots = 0)
            val before = f.snapshot()
            f.finish()
            assertEquals(before, f.snapshot(), "blue=$blue")
        }
    }

    @Test
    fun `one free slot exchanges exactly the price and ingredients`() {
        for (blue in listOf(false, true)) {
            val f = Fixture(blue, coins = 100, leaves = 3, freeSlots = 1)
            f.finish()
            assertEquals(if (blue) 95 else 85, f.player.inv.count("obj.coins"))
            assertEquals(if (blue) 1 else 0, f.player.inv.count("obj.woadleaf"))
            assertEquals(1, f.player.inv.count(if (blue) "obj.bluedye" else "obj.rope"))
            assertEquals(if (blue) 25 else 26, f.player.inv.count("obj.beer"))
        }
    }

    @Test
    fun `consuming an input stack frees space in a full pack`() {
        for ((blue, coins, leaves) in listOf(Triple(false, 15, 0), Triple(true, 5, 3), Triple(true, 100, 2))) {
            val f = Fixture(blue, coins, leaves, freeSlots = 0)
            f.finish()
            assertEquals(coins - if (blue) 5 else 15, f.player.inv.count("obj.coins"))
            assertEquals(leaves - if (blue) 2 else 0, f.player.inv.count("obj.woadleaf"))
            assertEquals(1, f.player.inv.count(if (blue) "obj.bluedye" else "obj.rope"))
        }
    }

    @Test
    fun `missing payment or ingredients changes nothing`() {
        for ((blue, coins, leaves) in listOf(Triple(false, 14, 0), Triple(true, 4, 3), Triple(true, 100, 1))) {
            val f = Fixture(blue, coins, leaves, freeSlots = 1)
            val before = f.snapshot()
            f.finish()
            assertEquals(before, f.snapshot())
        }
    }

    @Test
    fun `closing before exchange preserves inputs`() {
        for (blue in listOf(false, true)) {
            val f = Fixture(blue, coins = 100, leaves = 3, freeSlots = 1)
            f.beforeExchange()
            val before = f.snapshot()
            f.coroutine.cancel()
            assertEquals(before, f.snapshot())
        }
    }

    @Test
    fun `rope receipt waits for final continue and cancellation preserves payment`() {
        val f = Fixture(blue = false, coins = 100, leaves = 0, freeSlots = 1)
        val before = f.snapshot()
        f.beforeReceipt()
        assertEquals(before, f.snapshot())
        f.coroutine.cancel()
        assertEquals(before, f.snapshot())
    }

    @Test
    fun `payment disappearing at final messagebox cannot grant rope`() {
        val f = Fixture(blue = false, coins = 100, leaves = 0, freeSlots = 1)
        f.beforeReceipt()
        f.player.inv[0] = null
        val before = f.snapshot()
        f.finish()
        assertEquals(before, f.snapshot())
    }

    @Test
    fun `space disappearing at final messagebox preserves payment`() {
        val f = Fixture(blue = false, coins = 100, leaves = 0, freeSlots = 1)
        f.beforeReceipt()
        f.player.inv[27] = InvObj("obj.beer", 1)
        val before = f.snapshot()
        f.finish()
        assertEquals(before, f.snapshot())
    }

    @Test
    fun `payment disappearing during dialogue cannot grant a free rope`() {
        val f = Fixture(blue = false, coins = 100, leaves = 0, freeSlots = 1)
        f.beforeExchange()
        f.player.inv[0] = null
        val before = f.snapshot()
        f.finish()
        assertEquals(before, f.snapshot())
    }

    @Test
    fun `repeating a trade without its inputs grants no second product`() {
        for (blue in listOf(false, true)) {
            val f = Fixture(blue, coins = if (blue) 5 else 15, leaves = 2, freeSlots = 1)
            f.finish()
            val before = f.snapshot()
            f.start()
            f.finish()
            assertEquals(before, f.snapshot())
        }
    }

    private class Fixture(val blue: Boolean, coins: Int, leaves: Int, freeSlots: Int) {
        private val events = EventBus()
        private val client = RecordingClient()
        val coroutine = GameCoroutine("draynor-trade-test")
        private var result: Result<Unit>? = null
        private var options = emptyList<Int>().iterator()
        private val context = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events },
            getAlignment = { TextAlignment() },
            getNpcInteractions = { NpcInteractions(events) },
        )

        @OptIn(InternalApi::class)
        val player = Player().apply {
            this.client = this@Fixture.client
            uuid = 795L
            observerUUID = 795L
            slotId = 1
            assignUid()
            coords = CoordGrid(3098, 3257, 0)
            currentMapClock = 100
            processedMapClock = 100
            inv = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())), arrayOfNulls(28))
            worn = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())), arrayOfNulls(14))
        }

        init {
            val disguises = mockk<DisguiseMakers> { every { offers(any()) } returns false }
            val dragonSlayer = mockk<DragonSlayerQuest> {
                every { stage(any()) } returns DragonSlayerQuest.STAGE_COMPLETE
            }
            with(DraynorVillageNpcs(Shops(events), disguises, mockk(), dragonSlayer, mockk())) {
                ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
            }
            player.inv[0] = InvObj("obj.coins", coins)
            if (blue) player.inv[1] = InvObj("obj.woadleaf", leaves)
            for (slot in (if (blue) 2 else 1) until 28 - freeSlots) {
                player.inv[slot] = InvObj("obj.beer", 1)
            }
            start()
        }

        fun snapshot() = player.inv.objs.toList()

        fun start() {
            while (player.isDelayed) {
                player.currentMapClock++
                player.processedMapClock = player.currentMapClock
            }
            result = null
            options = (if (blue) listOf(3, 1) else listOf(2, 1)).iterator()
            player.activeCoroutine = coroutine
            val npc = Npc(if (blue) "npc.aggie" else "npc.ned", player.coords.translateZ(1))
            val block: suspend () -> Unit = {
                val access = ProtectedAccess(player, coroutine, context)
                assertTrue(if (blue) events.publish(access, NpcEvents.Op3(npc)) else events.publish(access, NpcEvents.Op1(npc)))
            }
            block.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) { this@Fixture.result = result }
            })
            result?.getOrThrow()
        }

        fun beforeExchange() {
            val text = if (blue) "Okay, make me some blue dye please." else "There you go, finest rope in Gielinor."
            repeat(100) {
                if (client.messages.any { text in it.toString() } &&
                    !player.ui.containsModal("interface.chatmenu")) return
                advance()
            }
            fail<Unit>("Did not reach exchange: ${client.messages}")
        }

        fun beforeReceipt() {
            repeat(100) {
                if (player.ui.containsModal("interface.messagebox")) return
                advance()
            }
            fail<Unit>("Did not reach final messagebox: ${client.messages}")
        }

        fun finish() {
            repeat(150) {
                if (coroutine.isIdle) return
                advance()
            }
            fail<Unit>("Dialogue did not finish: ${client.messages}")
        }

        private fun advance() {
            if (coroutine.isAwaiting(ResumePauseButtonInput::class)) {
                val component = when {
                    player.ui.containsModal("interface.chatmenu") -> "component.chatmenu:options"
                    player.ui.containsModal("interface.objectbox") -> "component.objectbox:universe"
                    player.ui.containsModal("interface.chat_left") -> "component.chat_left:continue"
                    player.ui.containsModal("interface.chat_right") -> "component.chat_right:continue"
                    player.ui.containsModal("interface.messagebox") -> "component.messagebox:continue"
                    else -> error("Unknown dialogue: ${client.messages}")
                }
                val sub = if (component == "component.chatmenu:options") options.next() else -1
                coroutine.resumeWith(ResumePauseButtonInput(component, sub))
            } else {
                player.currentMapClock++
                player.processedMapClock = player.currentMapClock
                coroutine.advance()
            }
            result?.getOrThrow()
        }
    }

    private class RecordingClient : Client<Any, Any> {
        val messages = mutableListOf<Any>()
        override fun write(message: Any) { messages += message }
        override fun close() {}
        override fun read(player: Player) {}
        override fun flush() {}
        override fun flushHighPriority() {}
        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private val RESTORED = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
            val policy = QuestRequirements.activePolicy()
            RESTORED += { QuestRequirements.install(policy) }
            QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.VirtualCompletions, setOf("quest_dragonslayer1")))
            for ((owner, name) in listOf(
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
