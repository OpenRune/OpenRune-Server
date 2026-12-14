package org.rsmod.content.skills.woodcutting.forestry

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.InvScope
import dev.openrune.types.aconverted.interf.IfButtonOp
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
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
import org.rsmod.api.player.back
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.events.interact.WornObjEvents
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.input.ResumePCountDialogInput
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.ui.IfModalDrag
import org.rsmod.api.player.ui.ifCloseModal
import org.rsmod.api.player.ui.ifOpenMainSidePair
import org.rsmod.api.player.ui.ifOpenTop
import org.rsmod.content.interfaces.bank.scripts.BankInvScript
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.events.SuspendEvent
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.ui.Component
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ForestryKitTest {
    @Test
    fun `held fill accepts only base kit stacks and worn view uses the same permanent inventory`() {
        val f = Fixture()
        val items = listOf(
            BARK, RATION, "obj.nature_offerings", "obj.forestry_secateurs_attachment",
            "obj.leaves", OAK, "obj.leaves_willow", "obj.leaves_maple", "obj.leaves_yew", "obj.leaves_magic",
        )
        items.forEachIndexed { i, item -> f.inv[i + 1] = InvObj(item, i + 2) }
        f.inv[11] = InvObj("obj.ramble_lumberjack_top")
        f.inv[12] = InvObj("obj.logs")
        f.inv[13] = InvObj("obj.forestry_secateurs_blade")
        val original = f.inv.toList()
        repeat(2) { f.fill() }
        assertEquals(InvScope.Perm, f.kit.type.scope)
        assertEquals(items.size, f.kit.occupiedSpace())
        items.forEachIndexed { i, item -> f.assertCounts(item, 0, i + 2) }
        assertEquals(original.drop(11), f.inv.toList().drop(11))

        f.wear()
        f.publish(WornObjEvents.Op2(f.type(KIT).wearpos1, f.player.back!!))
        assertTrue(f.player.ui.containsModal("interface.forestry_kit_main"))
        assertTrue(f.player.ui.containsModal("interface.forestry_kit_side"))
        assertTrue(f.player.transmittedInvAddQueue.contains(f.kit.type.id))
        val list = ServerCacheManager.fromComponent(LIST)
        assertTrue(f.player.ui.hasEvent(list, 24, IfEvent.Op1))
        assertFalse(f.player.ui.hasEvent(list, 25, IfEvent.Op1))
        f.button(LIST, 24)
        f.button("component.forestry_kit_main:1")
        f.assertCounts(RATION, 1, 2)
        f.button(LIST, 24, op = IfButtonOp.Op6)
        f.assertCounts(RATION, 3, 0)
        f.button(EMPTY)
        f.button(EMPTY)
        items.forEachIndexed { i, item -> f.assertCounts(item, i + 2, 0) }
        f.player.ifCloseModal("interface.forestry_kit_main", f.events)
        assertFalse(f.player.transmittedInvAddQueue.contains(f.kit.type.id))
        f.publish(WornObjEvents.Op3(f.type(KIT).wearpos1, f.player.back!!))
        items.forEachIndexed { i, item -> f.assertCounts(item, 0, i + 2) }
    }

    @Test
    fun `deposit quantities and withdraw X use real slots and reject stale clicks and prompts`() {
        val f = Fixture()
        f.inv[7] = InvObj(BARK, 17)
        f.open()
        f.button(BAG, 7, OAK)
        f.button(BAG, 7, BARK, IfButtonOp.Op3)
        f.assertCounts(BARK, 12, 5)
        f.button(BAG, 7, BARK, IfButtonOp.Op4)
        f.inv[7] = InvObj(OAK, 12)
        f.respond(7)
        f.assertCounts(BARK, 0, 5)
        f.assertCounts(OAK, 12, 0)
        f.button(BAG, 7, OAK, IfButtonOp.Op4)
        f.respond(8)
        f.assertCounts(OAK, 4, 8)
        repeat(2) { f.button(BAG, 7, OAK, IfButtonOp.Op5) }
        f.assertCounts(OAK, 0, 12)
        f.button(LIST, 61, op = IfButtonOp.Op6)
        f.button(LIST, 60, op = IfButtonOp.Op5)
        f.respond(4)
        f.assertCounts(OAK, 4, 8)
        f.button(LIST, 60, op = IfButtonOp.Op5)
        f.inv[0] = null
        f.respond(8)
        f.button(EMPTY)
        f.assertCounts(OAK, 4, 8)
        f.assertCounts(BARK, 0, 5)
        f.inv[0] = InvObj(KIT)
        f.player.ifCloseModal("interface.forestry_kit_main", f.events)
        f.button(BAG, 1, OAK, IfButtonOp.Op5)
        f.button(EMPTY)
        f.assertCounts(OAK, 4, 8)
    }

    @Test
    fun `side swaps require both live slots and cannot redirect an old deposit click`() {
        val f = Fixture()
        f.inv[1] = InvObj(OAK, 3)
        f.inv[2] = InvObj(BARK, 7)
        f.open()
        val bag = Component(BAG.asRSCM())
        val swap = IfModalDrag(1, OAK.asRSCM(), 2, BARK.asRSCM(), bag, bag)
        repeat(2) { f.publish(swap) }
        f.button(BAG, 1, OAK, IfButtonOp.Op5)
        assertEquals(InvObj(BARK, 7), f.inv[1])
        assertEquals(InvObj(OAK, 3), f.inv[2])
        assertTrue(f.kit.isEmpty())
        f.button(BAG, 2, OAK, IfButtonOp.Op5)
        f.assertCounts(OAK, 0, 3)
    }

    @Test
    fun `full inventory and overflow roll back whole sweeps and single stack transfers`() {
        val f = Fixture()
        f.inv[1] = InvObj(OAK, 2)
        f.inv[2] = InvObj(BARK, 3)
        f.kit[0] = InvObj(BARK, Int.MAX_VALUE - 2)
        f.open()
        val before = f.snapshot()
        f.button("component.forestry_kit_main:fill")
        f.button(BAG, 2, BARK, IfButtonOp.Op5)
        assertEquals(before, f.snapshot())
        f.button(BAG, 2, BARK)
        f.assertCounts(BARK, 2, Int.MAX_VALUE - 1)
        f.button(LIST, 0, op = IfButtonOp.Op6)
        f.assertCounts(BARK, 2, Int.MAX_VALUE - 1)
        f.inv[2] = InvObj(BARK, 1)
        f.kit[1] = InvObj(RATION, 3)
        f.blockSlots()
        val full = f.snapshot()
        repeat(2) { f.button(EMPTY) }
        f.button(LIST, 24, op = IfButtonOp.Op6)
        assertEquals(full, f.snapshot())
        f.button(LIST, 0, op = IfButtonOp.Op6)
        f.assertCounts(BARK, Int.MAX_VALUE, 0)
        f.assertCounts(RATION, 0, 3)
    }

    @Test
    fun `only an accessible kit can pay skilling costs and failed awards consume nothing`() {
        val f = Fixture()
        f.inv[1] = InvObj(RATION, 5)
        val use = HeldUEvents.Type(f.type(KIT), 0, f.type(RATION), 1)
        f.publish(use)
        f.inv[1] = InvObj(OAK, 5)
        f.publish(use)
        f.assertCounts(RATION, 0, 5)
        f.assertCounts(OAK, 5, 0)
        assertEquals(5, f.inv.count(RATION))
        assertEquals(5, f.kit.count(RATION))
        f.wear()
        f.blockSlots()
        assertEquals(SkillingAwardResult.InventoryFull, f.award("obj.logs", cost = 1))
        f.assertCounts(RATION, 0, 5)
        f.inv[0] = null
        assertEquals(SkillingAwardResult.Success, f.award("obj.logs", cost = 1))
        f.assertCounts(RATION, 0, 4)
        f.assertCounts("obj.logs", 1, 0)
        f.inv[2] = InvObj(RATION, 1)
        assertEquals(SkillingAwardResult.Success, f.award("obj.logs", cost = 3))
        f.assertCounts(RATION, 0, 2)
        f.player.back = null
        f.player.invMap.getOrPut("inv.bank")[0] = InvObj(KIT)
        f.inv[3] = null
        assertEquals(0, f.inv.count(RATION))
        assertEquals(SkillingAwardResult.Cancelled, f.award("obj.logs", cost = 1))
        f.assertCounts(RATION, 0, 2)
        f.assertCounts("obj.logs", 2, 0)
        f.inv[3] = InvObj("obj.forestry_basket_closed")
        assertEquals(2, f.inv.count(RATION))
        f.inv[4] = InvObj(RATION, Int.MAX_VALUE)
        assertEquals(Int.MAX_VALUE, f.inv.count(RATION))
    }

    @Test
    fun `woodcutting leaves route before capacity checks without capturing unrelated rewards`() {
        val f = Fixture()
        f.blockSlots()
        assertEquals(SkillingAwardResult.Success, f.award(OAK))
        f.assertCounts(OAK, 0, 1)
        assertEquals(SkillingAwardResult.InventoryFull, f.award(RATION))
        f.wear()
        f.blockSlots()
        assertEquals(SkillingAwardResult.Success, f.award(OAK))
        f.assertCounts(OAK, 0, 2)
        f.player.back = null
        f.inv[3] = null
        assertEquals(SkillingAwardResult.Success, f.award(OAK))
        f.assertCounts(OAK, 1, 2)
        f.inv[0] = InvObj(KIT)
        f.kit[0] = InvObj(OAK, Int.MAX_VALUE)
        assertEquals(SkillingAwardResult.InventoryFull, f.award(OAK))
        f.assertCounts(OAK, 1, Int.MAX_VALUE)
    }

    @Test
    fun `bank Use empties a held kit to inventory without equipping it or spending stored bark`() {
        val f = Fixture()
        with(BankInvScript(f.events, mockk(), mockk())) { f.context.startup() }
        f.player.ifOpenMainSidePair("interface.bankmain", "interface.bankside", -1, -2, f.events)
        f.kit[0] = InvObj(BARK, 50)
        val side = "component.bankside:items"
        f.button(side, 0, OAK, IfButtonOp.Op9)
        f.button(side, 0, op = IfButtonOp.Op9)
        f.assertCounts(BARK, 0, 50)
        repeat(2) { f.button(side, 0, KIT, IfButtonOp.Op9) }
        f.assertCounts(BARK, 50, 0)
        assertEquals(InvObj(KIT), f.inv[0])
        assertEquals(null, f.player.back)
    }

    @Test
    fun `destroying the last kit clears contents but banked or worn copies preserve them`() {
        val f = Fixture()
        f.kit[0] = InvObj(OAK, 12)
        val bank = f.player.invMap.getOrPut("inv.bank")
        bank[0] = InvObj(KIT)
        f.destroy()
        assertEquals(null, f.inv[0])
        f.assertCounts(OAK, 0, 12)
        f.inv[0] = bank[0]
        bank[0] = null
        f.player.back = InvObj("obj.forestry_basket_open")
        f.destroy()
        assertEquals(null, f.inv[0])
        f.assertCounts(OAK, 0, 12)
        f.player.back = null
        f.inv[0] = InvObj(KIT)
        f.player.invMap.getOrPut("inv.gravestone_layout")[0] = InvObj(KIT)
        f.destroy()
        assertEquals(null, f.inv[0])
        f.assertCounts(OAK, 0, 0)
    }

    @Test
    fun `cancelling or losing the spare kit during confirmation cannot destroy the last contents`() {
        val f = Fixture()
        f.kit[0] = InvObj(RATION, 4)
        f.destroy(confirm = false)
        f.inv[1] = InvObj(KIT)
        f.destroy { f.inv[1] = null }
        assertEquals(InvObj(KIT), f.inv[0])
        f.destroy { f.inv[0] = InvObj(OAK) }
        assertEquals(InvObj(OAK), f.inv[0])
        f.assertCounts(RATION, 0, 4)
    }

    private class Fixture {
        val events = EventBus()
        val context = ScriptContext(events, CheatCommandMap(), EngineQueueCache())
        private val coroutine = GameCoroutine("forestry-kit")

        @OptIn(InternalApi::class)
        val player = Player().apply {
            client = mockk<Client<Any, Any>>(relaxed = true)
            uuid = 896L
            slotId = 1
            assignUid()
            inv = invMap.getOrPut("inv.inv").also { it.owner = this }
            worn = invMap.getOrPut("inv.worn").also { it.owner = this }
            activeCoroutine = coroutine
            ifOpenTop("interface.toplevel_osrs_stretch")
        }
        val inv = player.inv
        val kit get() = player.invMap.getOrPut("inv.forestry_kit")

        init {
            inv[0] = InvObj(KIT)
            with(ForestryKitScript()) { context.startup() }
        }

        fun type(name: String) = checkNotNull(ServerCacheManager.getItem(name.asRSCM()))
        fun fill() = publish(HeldObjEvents.Op3(0, inv.getValue(0), type(KIT), inv))
        fun open() = publish(HeldObjEvents.Op1(0, inv.getValue(0), type(KIT), inv))
        fun snapshot() = inv.toList() to kit.toList()
        fun wear() {
            player.back = inv.getValue(0)
            inv[0] = null
        }
        fun blockSlots() {
            for (slot in inv.indices) if (inv[slot] == null) inv[slot] = InvObj("obj.spade")
        }
        fun assertCounts(item: String, held: Int, stored: Int) {
            assertEquals(held, inv.physicalCount(item), "held $item")
            assertEquals(stored, kit.physicalCount(item), "stored $item")
        }
        fun award(item: String, cost: Int = 0): SkillingAwardResult =
            player.awardSkillingProduct(events, SkillingProduct(
                player, "stat.woodcutting", item,
                source = SkillingProductSource.Woodcutting(mockk(), type(item)),
                inputs = if (cost == 0) emptyList() else listOf(SkillingInput(RATION, cost)),
            ))
        fun button(component: String, sub: Int = -1, item: String? = null, op: IfButtonOp = IfButtonOp.Op1) {
            val target = ServerCacheManager.fromComponent(component)
            if (sub == -1) check(target.hasEvent(IfEvent.Op1))
            publish(IfModalButton(target, sub, item?.let(::type), op))
        }
        fun publish(event: SuspendEvent<ProtectedAccess>) {
            check(coroutine.isIdle)
            val access = ProtectedAccess(player, coroutine,
                ProtectedAccessContextFactory.empty().copy(getEventBus = { events }))
            val action: suspend () -> Unit = { check(events.publish(access, event)) }
            action.startCoroutine(Continuation(EmptyCoroutineContext) { it.getOrThrow() })
        }
        fun respond(count: Int) {
            check(coroutine.isAwaiting(ResumePCountDialogInput::class))
            coroutine.resumeWith(ResumePCountDialogInput(count))
            check(coroutine.isIdle)
        }
        fun destroy(confirm: Boolean = true, beforeAnswer: () -> Unit = {}) {
            publish(HeldObjEvents.Op5(0, inv.getValue(0), type(KIT), inv))
            check(coroutine.isAwaiting(ResumePauseButtonInput::class))
            beforeAnswer()
            coroutine.resumeWith(ResumePauseButtonInput("component.confirmdestroy:universe", if (confirm) 1 else 0))
            check(coroutine.isIdle)
        }
    }

    companion object {
        private const val KIT = "obj.forestry_kit"
        private const val RATION = "obj.forestry_ration"
        private const val BARK = "obj.forestry_currency"
        private const val OAK = "obj.leaves_oak"
        private const val BAG = "component.forestry_kit_side:items"
        private const val LIST = "component.forestry_kit_main:list"
        private const val EMPTY = "component.forestry_kit_main:empty"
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
            with(InvTransactionsScript(PlayerItemStorage(setOf(ForestryKitStorageHook())))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic @AfterAll fun restore() {
            RESTORED.asReversed().forEach { it() }
            RESTORED.clear()
        }
    }
}
