package org.rsmod.content.quest.area.draynor

import dev.openrune.ServerCacheManager
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.startCoroutine
import net.rsprot.protocol.game.outgoing.interfaces.IfSetText
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.*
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
import org.rsmod.api.registry.npc.NpcRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.content.quest.manager.QUEST_STAGE_MAP_ATTR
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ErnestTheChickenInteractionTest {
    @Test fun `resuming with a full inventory keeps the reward pending until space is freed`() {
        val f = Fixture(partsReceived = true)
        f.fillInventory()
        f.talk()
        f.finish()
        f.assertPending()
        assertEquals(0, f.player.inv.count("obj.coins"))
        assertEquals(28, f.player.inv.count("obj.bronze_dagger"))

        f.player.inv.set(0, null)
        f.talk()
        f.finish()
        f.assertPending()
        assertEquals(0, f.player.inv.count("obj.coins"))

        f.player.inv.set(1, null)
        f.talk()
        f.finish()
        f.assertReward(500)
        assertEquals(26, f.player.inv.count("obj.bronze_dagger"))

        f.talk()
        f.finish()
        f.assertReward(500)
    }

    @Test fun `an overflowing coin stack refuses the reward without partial payment and allows retry`() {
        val f = Fixture(partsReceived = true)
        f.player.inv.set(0, InvObj("obj.coins", Int.MAX_VALUE - 499))
        f.talk()
        f.finish()
        f.assertPending()
        assertEquals(Int.MAX_VALUE - 499, f.player.inv.count("obj.coins"))

        f.fillInventory()
        f.player.inv.set(0, InvObj("obj.coins", 1))
        f.player.inv.set(1, null)
        f.talk()
        f.finish()
        f.assertReward(501)
        assertEquals(InvObj("obj.coins", 501), f.player.inv[0])
        assertEquals(InvObj(LAMP, 1), f.player.inv[1])
        assertEquals(0, f.player.inv.freeSpace())

        f.talk()
        f.finish()
        f.assertReward(501)
    }

    @Test fun `handing in all parts frees slots for coins then lamp without changing the scroll`() {
        val f = Fixture(partsReceived = false)
        f.fillInventory()
        for ((slot, part) in listOf(3, 5, 6).zip(Parts)) {
            f.player.inv.set(slot, InvObj(part, 1))
        }
        f.talk()
        f.finish()
        f.assertReward(500)
        assertEquals(InvObj("obj.coins", 500), f.player.inv[3])
        assertEquals(InvObj(LAMP, 1), f.player.inv[5])
        f.assertScrollText("component.questscroll:quest_reward2", "An Antique Lamp")
        f.assertScrollText("component.questscroll:quest_reward3", "500 Coins")
        assertEquals(25, f.player.inv.count("obj.bronze_dagger"))
        Parts.forEach { assertEquals(0, f.player.inv.count(it)) }

        f.talk()
        f.finish()
        f.assertReward(500)
    }

    @Test fun `filling the inventory during the final dialogue keeps rewards pending on finish or cancellation`() {
        for (cancel in listOf(false, true)) {
            val f = Fixture(partsReceived = true)
            f.talk()
            f.untilFinalDialogue()
            f.fillInventory()
            if (cancel) f.cancel() else f.finish()
            f.assertPending()
            assertEquals(0, f.player.inv.count("obj.coins"))
            assertEquals(28, f.player.inv.count("obj.bronze_dagger"))

            f.player.inv.set(0, null)
            f.player.inv.set(1, null)
            f.talk()
            f.finish()
            f.assertReward(500)
            f.talk()
            f.finish()
            f.assertReward(500)
        }
    }

    @Test fun `cancelling the final dialogue with capacity still grants the reward only once`() {
        val f = Fixture(partsReceived = true)
        f.talk()
        f.untilFinalDialogue()
        f.cancel()
        f.assertReward(500)
        f.talk()
        f.finish()
        f.assertReward(500)
    }

    @Test fun `Veronica replaces a destroyed but not a carried or spent lamp`() {
        val f = Fixture(partsReceived = true)
        f.talk()
        f.finish()
        f.assertReward(500)

        f.talk("npc.veronica")
        f.finish()
        f.assertReward(500)

        f.fillInventory()
        f.talk("npc.veronica")
        f.finish()
        assertEquals(0, f.player.inv.count(LAMP))
        assertEquals(28, f.player.inv.count("obj.bronze_dagger"))

        f.player.inv.set(0, null)
        f.talk("npc.veronica")
        f.finish()
        assertEquals(1, f.player.inv.count(LAMP))

        f.rubLamp(0)
        assertEquals(1, f.player.vars["varbit.busy"])
        f.cancel()
        assertEquals(0, f.player.vars["varbit.busy"])
        assertEquals(0, f.player.statMap.getXP("stat.runecrafting"))
        assertEquals(1, f.player.inv.count(LAMP))

        f.rubLamp(0)
        f.advance()
        assertTrue(f.player.ui.containsModal("interface.messagebox"))
        assertEquals(1, f.player.vars["varbit.busy"])
        f.finish()
        assertEquals(0, f.player.vars["varbit.busy"])
        f.assertMessageBox(
            "<col=0000ff>Your wish has been granted!</col><br>" +
                "You have been awarded 500 Runecraft experience!"
        )
        assertEquals(500, f.player.statMap.getXP("stat.runecrafting"))
        assertEquals(0, f.player.inv.count(LAMP))
        assertEquals(1, f.player.vars["varbit.ernest_chicken_lamp_used"])

        f.talk("npc.veronica")
        f.finish()
        assertEquals(0, f.player.inv.count(LAMP))
        assertEquals(500, f.player.statMap.getXP("stat.runecrafting"))
    }

    private class Fixture(partsReceived: Boolean) {
        private val events = EventBus()
        private val client = RecordingClient()
        private val coroutine = GameCoroutine("ernest-reward-test")
        private var result: Result<Unit>? = null
        private val collision = CollisionFlagMap()
        private val npcs = NpcList()
        private val npcRepo = NpcRepository(MapClock(100), NpcRegistry(npcs, collision, events), npcs)
        private val context = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events }, getAlignment = { TextAlignment() },
            getNpcInteractions = { NpcInteractions(events) },
        )

        @OptIn(InternalApi::class)
        val player = Player().apply {
            this.client = this@Fixture.client
            uuid = 793L
            slotId = 1
            assignUid()
            coords = CoordGrid(3110, 3367, 2)
            currentMapClock = 100
            processedMapClock = 100
            inv = Inventory("inv.inv", 28)
            worn = Inventory("inv.worn", 14)
        }

        val script = ErnestTheChicken(WorldRepository(ZoneUpdateMap()), npcRepo, collision)

        init {
            for (x in 3104..3119 step 8) for (z in 3360..3375 step 8) {
                collision.allocateIfAbsent(x, z, 2)
            }
            with(script) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }
            player.attr.getOrPut(QUEST_STAGE_MAP_ATTR) { mutableMapOf() }[script.quest.key] = 1
            VarPlayerIntMapSetter.set(player, "varp.haunted", 1)
            VarPlayerIntMapSetter.set(player, "varbit.ernesthandin_complete", if (partsReceived) 1 else 0)
            ErnestProgress(script.quest).foundErnest.set(player, true)
        }

        fun fillInventory() {
            for (slot in 0 until 28) player.inv.set(slot, InvObj("obj.bronze_dagger", 1))
        }

        fun talk(npcType: String = "npc.professor_oddenstein") = start {
            val npc = Npc(npcType, player.coords.translateX(1))
            assertTrue(events.publish(this, NpcEvents.Op1(npc)))
        }

        fun rubLamp(slot: Int) = start {
            val lamp = checkNotNull(inv[slot])
            val type = checkNotNull(ServerCacheManager.getItem(LAMP))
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

        fun finish() {
            repeat(150) {
                if (coroutine.isIdle) return
                advance()
            }
            fail<Unit>("Interaction did not finish: ${output()}")
        }

        fun untilFinalDialogue() {
            repeat(150) {
                if (output().contains("Of course, of course.")) return
                advance()
            }
            fail<Unit>("Final dialogue was not reached: ${output()}")
        }

        fun cancel() {
            coroutine.cancel()
            assertInstanceOf(CancellationException::class.java, result?.exceptionOrNull())
            result = null
            player.activeCoroutine = null
        }

        fun advance() {
            if (coroutine.isAwaiting(ResumePauseButtonInput::class)) {
                val input = when {
                    player.ui.containsModal("interface.chat_left") ->
                        ResumePauseButtonInput("component.chat_left:continue", -1)
                    player.ui.containsModal("interface.chat_right") ->
                        ResumePauseButtonInput("component.chat_right:continue", -1)
                    player.ui.containsModal("interface.messagebox") ->
                        ResumePauseButtonInput("component.messagebox:continue", -1)
                    player.ui.containsModal("interface.chatmenu") ->
                        ResumePauseButtonInput("component.chatmenu:options", 1)
                    player.ui.containsModal("interface.xpreward") ->
                        ResumePauseButtonInput("component.xpreward:universe", 11)
                    else -> error("Unknown dialogue: ${output()}")
                }
                coroutine.resumeWith(input)
            } else {
                player.currentMapClock++
                player.processedMapClock = player.currentMapClock
                coroutine.advance()
            }
            result?.getOrThrow()
        }

        fun assertPending() {
            assertEquals(1, script.quest.getQuestStage(player))
            assertEquals(1, player.vars["varp.haunted"])
            assertEquals(1, player.vars["varbit.ernesthandin_complete"])
            assertEquals(0, player.vars["varp.qp"])
            assertEquals(0, player.vars["varbit.quests_completed_count"])
            assertFalse(player.ui.containsModal("interface.questscroll"))
            assertEquals(0, player.inv.count(LAMP))
        }

        fun assertReward(coins: Int) {
            assertEquals(script.quest.maxSteps, script.quest.getQuestStage(player))
            assertEquals(script.quest.maxSteps, player.vars["varp.haunted"])
            assertEquals(script.quest.questPoints, player.vars["varp.qp"])
            assertEquals(1, player.vars["varbit.quests_completed_count"])
            assertEquals(coins, player.inv.count("obj.coins"))
            assertEquals(1, player.inv.count(LAMP))
        }

        fun assertScrollText(component: String, text: String) {
            val target = ServerCacheManager.fromComponent(component)
            val packet = client.messages.filterIsInstance<IfSetText>().lastOrNull {
                it.interfaceId == target.interfaceId && it.componentId == target.component
            }
            assertEquals(text, packet?.text)
        }

        fun assertMessageBox(text: String) {
            assertTrue(client.messages.any { it is IfSetText && it.text == text }, output())
        }

        private fun output() = client.messages.joinToString("\n")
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
        private const val LAMP = "obj.ernest_chicken_lamp"
        private val Parts = listOf("obj.rubber_tube", "obj.pressure_gauge", "obj.oil_can")
        private val restored = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic @BeforeAll fun cache() {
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

        @JvmStatic @AfterAll fun restore() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}
