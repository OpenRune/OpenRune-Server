package org.rsmod.content.quest.area.morytania

import dev.openrune.ServerCacheManager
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
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.clearPendingAction
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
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
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class HisFaithfulServantsInteractionTest {
    @Test
    fun `icon hand-in with one slot completes with lamp and reclaims map later`() {
        val f = Fixture()
        for (slot in 0 until 27) f.player.inv.set(slot, InvObj("obj.bones"))
        f.player.inv.set(27, InvObj("obj.barrows_icon"))

        f.talk()
        f.finish()
        assertEquals(0, f.player.inv.count("obj.barrows_icon"))
        assertEquals(27, f.player.inv.count("obj.bones"))
        assertEquals(10, f.player.vars["varbit.hfs"])
        assertEquals(1, f.player.vars["varbit.miniquests_completed_count"])
        assertEquals(1, f.player.inv.count("obj.hfs_reward_lamp"))
        assertEquals(0, f.player.inv.count("obj.barrows_map"))

        f.player.inv.set(0, null)
        f.talk()
        f.finish()
        f.assertRewards()
        assertEquals(26, f.player.inv.count("obj.bones"))
    }

    @Test
    fun `icon hand-in with two slots grants both rewards`() {
        val f = Fixture()
        for (slot in 0 until 26) f.player.inv.set(slot, InvObj("obj.bones"))
        f.player.inv.set(26, InvObj("obj.barrows_icon"))

        f.talk()
        f.finish()
        f.assertRewards()
        assertEquals(0, f.player.inv.count("obj.barrows_icon"))
        assertEquals(26, f.player.inv.count("obj.bones"))
    }

    @Test
    fun `dusty lamp grants Prayer experience only once`() {
        val f = Fixture()
        f.player.inv.set(0, InvObj("obj.barrows_icon"))
        f.talk()
        f.finish()
        f.assertRewards()

        f.rubLamp(0)
        f.finish()
        assertEquals(0, f.player.statMap.getXP("stat.prayer"))
        assertEquals(1, f.player.inv.count("obj.hfs_reward_lamp"))

        f.rubLamp(0)
        f.finish(menuOption = 1)
        assertEquals(20_000, f.player.statMap.getXP("stat.prayer"))
        assertEquals(0, f.player.inv.count("obj.hfs_reward_lamp"))

        f.player.inv.set(0, InvObj("obj.hfs_reward_lamp"))
        f.rubLamp(0)
        f.finish(menuOption = 1)
        assertEquals(20_000, f.player.statMap.getXP("stat.prayer"))
        assertEquals(1, f.player.inv.count("obj.hfs_reward_lamp"))
    }

    private class Fixture {
        private val events = EventBus()
        private val coroutine = GameCoroutine("hfs-reward-test")
        private var result: Result<Unit>? = null
        private val context = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events }, getAlignment = { TextAlignment() },
            getNpcInteractions = { NpcInteractions(events) },
        )

        @OptIn(InternalApi::class)
        val player = Player().apply {
            client = RecordingClient()
            uuid = 791L
            slotId = 1
            assignUid()
            coords = CoordGrid(3565, 3305, 0)
            currentMapClock = 100
            processedMapClock = 100
            inv = Inventory("inv.inv", 28)
            worn = Inventory("inv.worn", 14)
        }

        init {
            with(HisFaithfulServants()) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }
            VarPlayerIntMapSetter.set(player, "varbit.hfs", 2)
        }

        fun talk() = start {
            val npc = Npc("npc.barrows_oldman", player.coords.translateZ(1))
            assertTrue(events.publish(this, NpcEvents.Op1(npc)))
        }

        fun rubLamp(slot: Int) = start {
            val lamp = checkNotNull(inv[slot])
            val type = checkNotNull(ServerCacheManager.getItem("obj.hfs_reward_lamp"))
            assertTrue(events.publish(this, HeldObjEvents.Op1(slot, lamp, type, inv)))
        }

        private fun start(action: suspend ProtectedAccess.() -> Unit) {
            while (player.isDelayed) {
                player.currentMapClock++
                player.processedMapClock = player.currentMapClock
            }
            player.clearPendingAction(events)
            result = null
            player.activeCoroutine = coroutine
            val block: suspend () -> Unit = { ProtectedAccess(player, coroutine, context).action() }
            block.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) { this@Fixture.result = result }
            })
            result?.getOrThrow()
        }

        fun finish(menuOption: Int = 2) {
            repeat(150) {
                if (coroutine.isIdle) return
                if (coroutine.isAwaiting(ResumePauseButtonInput::class)) {
                    val input = when {
                        player.ui.containsModal("interface.chat_left") ->
                            ResumePauseButtonInput("component.chat_left:continue", -1)
                        player.ui.containsModal("interface.chat_right") ->
                            ResumePauseButtonInput("component.chat_right:continue", -1)
                        player.ui.containsModal("interface.messagebox") ->
                            ResumePauseButtonInput("component.messagebox:continue", -1)
                        player.ui.containsModal("interface.objectbox") ->
                            ResumePauseButtonInput("component.objectbox:universe", -1)
                        player.ui.containsModal("interface.objectbox_double") ->
                            ResumePauseButtonInput("component.objectbox_double:pausebutton", -1)
                        player.ui.containsModal("interface.chatmenu") ->
                            ResumePauseButtonInput("component.chatmenu:options", menuOption)
                        else -> error("Unknown dialogue")
                    }
                    coroutine.resumeWith(input)
                } else {
                    player.currentMapClock++
                    player.processedMapClock = player.currentMapClock
                    coroutine.advance()
                }
                result?.getOrThrow()
            }
            error("Interaction did not finish")
        }

        fun assertRewards() {
            assertEquals(10, player.vars["varbit.hfs"])
            assertEquals(1, player.vars["varbit.miniquests_completed_count"])
            assertEquals(1, player.inv.count("obj.hfs_reward_lamp"))
            assertEquals(1, player.inv.count("obj.barrows_map"))
        }
    }

    private class RecordingClient : Client<Any, Any> {
        override fun write(message: Any) {}
        override fun close() {}
        override fun read(player: Player) {}
        override fun flush() {}
        override fun flushHighPriority() {}
        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private val restored = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic @BeforeAll fun cache() {
            ServerCacheManager.init(242).close()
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

        @JvmStatic @AfterAll fun restore() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}
