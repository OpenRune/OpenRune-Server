package org.rsmod.content.quest.area.alkharid.princealirescue

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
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
import org.rsmod.api.invtx.invTransfer
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.clearPendingAction
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.BLOND_WIG
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.BRONZE_BAR
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.KEY
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.KEY_PRINT
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.NPC_HASSAN
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.NPC_LEELA
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.NPC_OSMAN
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.NPC_PRINCE_CELL
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.PINK_SKIRT
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.SKIN_PASTE
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.STAGE_ALI_ESCAPED
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.STAGE_BRIEFED
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.STAGE_JOE_DRUNK
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.STAGE_JOE_ONE_BEER
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.STAGE_KELI_TIED
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest.Companion.STAGE_PREPARED
import org.rsmod.content.quest.area.alkharid.princealirescue.npcs.Hassan
import org.rsmod.content.quest.area.alkharid.princealirescue.npcs.Leela
import org.rsmod.content.quest.area.alkharid.princealirescue.npcs.Osman
import org.rsmod.content.quest.area.alkharid.princealirescue.npcs.PrinceAli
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
class PrinceAliRescueTest {
    @Test
    fun `Hassan keeps the key on coin overflow and pays once after banking`() {
        val f = Fixture(STAGE_ALI_ESCAPED)
        val player = f.player
        val coins = Int.MAX_VALUE - 100
        player.inv[0] = InvObj(KEY)
        player.inv[1] = InvObj("obj.coins", coins)

        f.talk(NPC_HASSAN)
        assertEquals(STAGE_ALI_ESCAPED, f.quest.stage(player))
        assertEquals(1, player.inv.count(KEY))
        assertEquals(coins, player.inv.count("obj.coins"))
        assertEquals(0, player.vars["varp.qp"])
        assertFalse(player.ui.containsModal("interface.questscroll"))

        val bank = player.invMap.getOrPut("inv.bank")
        assertTrue(player.invTransfer(player.inv, fromSlot = 1, count = coins, into = bank).success)
        f.talk(NPC_HASSAN)
        assertEquals(STAGE_COMPLETE, f.quest.stage(player))
        assertEquals(0, player.inv.count(KEY))
        assertEquals(700, player.inv.count("obj.coins"))
        assertEquals(coins, bank.count("obj.coins"))
        assertEquals(3, player.vars["varp.qp"])

        f.talk(NPC_HASSAN)
        assertEquals(700, player.inv.count("obj.coins"))
        assertEquals(3, player.vars["varp.qp"])
    }

    @Test fun `the disguise cannot free Ali before Keli is tied up`() {
        for (stage in listOf(STAGE_BRIEFED, STAGE_PREPARED, STAGE_JOE_ONE_BEER, STAGE_JOE_DRUNK)) {
            val f = Fixture(stage, DISGUISE)
            val before = f.player.inv.objs.toList()
            f.talk()
            assertEquals(stage, f.quest.stage(f.player))
            assertEquals(before, f.player.inv.objs.toList())
        }
    }

    @Test fun `tying Keli permits one disguise handover and keeps the key`() {
        val f = Fixture(STAGE_KELI_TIED, DISGUISE)
        f.talk()
        assertEquals(STAGE_ALI_ESCAPED, f.quest.stage(f.player))
        assertEquals(0, f.player.inv.count(BLOND_WIG))
        assertEquals(0, f.player.inv.count(SKIN_PASTE))
        assertEquals(0, f.player.inv.count(PINK_SKIRT))
        assertEquals(1, f.player.inv.count(KEY))
        val after = f.player.inv.objs.toList()
        f.talk()
        assertEquals(STAGE_ALI_ESCAPED, f.quest.stage(f.player))
        assertEquals(after, f.player.inv.objs.toList())
    }

    @Test
    fun `Osman leaves the ingredients for the furnace and Leela supplies no unpaid key`() {
        val f = Fixture()
        f.player.inv[0] = InvObj(KEY_PRINT, 1)
        f.player.inv[1] = InvObj(BRONZE_BAR, 1)
        f.talk(NPC_OSMAN)
        assertEquals(1, f.player.inv.count(KEY_PRINT))
        assertEquals(1, f.player.inv.count(BRONZE_BAR))
        assertFalse(f.quest.keyOrdered(f.player))
        f.talk(NPC_LEELA)
        assertEquals(1, f.player.inv.count(KEY_PRINT))
        assertEquals(1, f.player.inv.count(BRONZE_BAR))
        assertEquals(0, f.player.inv.count(KEY))
        assertEquals(0, f.player.vars["varbit.prince_ali_key_obtained"])
        assertEquals(STAGE_BRIEFED, f.quest.stage(f.player))
    }

    @Test
    fun `furnace uses one print and bar even in a full inventory`() {
        val f = Fixture()
        f.player.inv[0] = InvObj(KEY_PRINT, 1)
        f.player.inv[1] = InvObj(KEY_PRINT, 1)
        f.player.inv[2] = InvObj(BRONZE_BAR, 1)
        f.player.inv[3] = InvObj(BRONZE_BAR, 1)
        for (slot in 4 until 28) f.player.inv[slot] = InvObj(FILLER, 1)
        val xp = f.player.statMap.getFineXP("stat.crafting")
        assertTrue(f.quest.claims(f.player))
        f.run { with(f.quest) { smelt() } }
        assertEquals(1, f.player.inv.count(KEY_PRINT))
        assertEquals(1, f.player.inv.count(BRONZE_BAR))
        assertEquals(1, f.player.inv.count(KEY))
        assertEquals(24, f.player.inv.count(FILLER))
        assertEquals(1, f.player.vars["varbit.prince_ali_key_obtained"])
        assertEquals(20, f.player.statMap.getFineXP("stat.crafting") - xp)
    }

    @Test
    fun `materials removed during the furnace delay grant neither key nor XP`() {
        val f = Fixture()
        f.player.inv[0] = InvObj(KEY_PRINT, 1)
        f.player.inv[1] = InvObj(BRONZE_BAR, 1)
        val xp = f.player.statMap.getFineXP("stat.crafting")
        f.run(beforeFinish = { f.player.inv[1] = null }) { with(f.quest) { smelt() } }
        assertEquals(1, f.player.inv.count(KEY_PRINT))
        assertEquals(0, f.player.inv.count(KEY))
        assertEquals(0, f.player.vars["varbit.prince_ali_key_obtained"])
        assertEquals(xp, f.player.statMap.getFineXP("stat.crafting"))
    }

    @Test
    fun `an old paid order survives a full pack and redeems only once`() {
        val f = Fixture()
        VarPlayerIntMapSetter.set(f.player, "varbit.prince_ali_key_ordered", 1)
        for (slot in 0 until 28) f.player.inv[slot] = InvObj(FILLER, 1)
        f.talk(NPC_LEELA)
        assertTrue(f.quest.keyOrdered(f.player))
        assertEquals(0, f.player.vars["varbit.prince_ali_key_obtained"])
        assertEquals(28, f.player.inv.count(FILLER))
        assertEquals(0, f.player.inv.count(KEY))
        f.player.inv[0] = null
        f.talk(NPC_LEELA)
        assertFalse(f.quest.keyOrdered(f.player))
        assertEquals(1, f.player.vars["varbit.prince_ali_key_obtained"])
        assertEquals(1, f.player.inv.count(KEY))
        f.talk(NPC_LEELA)
        assertEquals(1, f.player.inv.count(KEY))
        assertEquals(27, f.player.inv.count(FILLER))
        assertEquals(0, f.player.statMap.getFineXP("stat.crafting"))
    }
    private class Fixture(
        stage: Int = STAGE_BRIEFED,
        initialInventory: List<String> = emptyList(),
    ) {
        private val events = EventBus()
        private val coroutine = GameCoroutine("prince-ali-test")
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
            coords = CoordGrid(3123, 3243, 0)
            currentMapClock = 100
            processedMapClock = 100
            inv = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())), arrayOfNulls(28))
            worn = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())), arrayOfNulls(14))
            initialInventory.forEachIndexed { slot, obj -> inv[slot] = InvObj(obj) }
        }
        val quest = PrinceAliRescueQuest()

        init {
            with(PrinceAli(quest)) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }
            with(Osman(quest)) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }
            with(Leela(quest)) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }
            with(Hassan(quest)) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }
            VarPlayerIntMapSetter.set(player, "varbit.prince_ali_progress", stage)
        }

        fun talk(symbol: String = NPC_PRINCE_CELL, option: Int = 3) = run(option = option) {
            assertTrue(events.publish(this, NpcEvents.Op1(Npc(symbol, player.coords.translateZ(-1)))))
        }

        fun run(
            option: Int = 3,
            beforeFinish: () -> Unit = {},
            block: suspend ProtectedAccess.() -> Unit,
        ) {
            while (player.isDelayed) {
                player.currentMapClock++
                player.processedMapClock = player.currentMapClock
            }
            player.clearPendingAction(events)
            result = null
            player.activeCoroutine = coroutine
            val body: suspend () -> Unit = { ProtectedAccess(player, coroutine, context).block() }
            body.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) { this@Fixture.result = result }
            })
            result?.getOrThrow()
            beforeFinish()
            repeat(150) {
                if (coroutine.isIdle) return
                if (coroutine.isAwaiting(ResumePauseButtonInput::class)) {
                    val component = when {
                        player.ui.containsModal("interface.chat_left") -> "component.chat_left:continue"
                        player.ui.containsModal("interface.chat_right") -> "component.chat_right:continue"
                        player.ui.containsModal("interface.messagebox") -> "component.messagebox:continue"
                        player.ui.containsModal("interface.objectbox") -> "component.objectbox:universe"
                        player.ui.containsModal("interface.chatmenu") -> "component.chatmenu:options"
                        else -> error("Unknown dialogue")
                    }
                    val input = when (component) {
                        "component.chatmenu:options" -> option
                        "component.objectbox:universe" -> 0
                        else -> -1
                    }
                    coroutine.resumeWith(ResumePauseButtonInput(component, input))
                } else {
                    player.currentMapClock++
                    player.processedMapClock = player.currentMapClock
                    coroutine.advance()
                }
                result?.getOrThrow()
            }
            fail<Unit>("Interaction did not finish")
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
        private const val FILLER = "obj.bronze_dagger"
        private val DISGUISE = listOf(KEY, BLOND_WIG, SKIN_PASTE, PINK_SKIRT)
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
