package org.rsmod.content.skills.woodcutting.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.util.Wearpos
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.back
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.interact.HeldSubOpEvent
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.events.interact.WornObjEvents
import org.rsmod.api.player.events.interact.WornSubOpEvent
import org.rsmod.api.player.events.skilling.SkillingByproduct
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductPrepareEvent
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.righthand
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.skilling.skillingProductCount
import org.rsmod.api.player.stat.PlayerSkillXP
import org.rsmod.api.player.stat.skillNeedsSpace
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.ui.ifCloseChat
import org.rsmod.api.player.ui.ifOpenMainModal
import org.rsmod.api.player.ui.ifOpenTop
import org.rsmod.api.random.GameRandom
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.interfaces.bank.bankAppend
import org.rsmod.content.interfaces.bank.bankCapacity
import org.rsmod.content.interfaces.bank.scripts.BankInvScript
import org.rsmod.content.interfaces.depositbox.scripts.DepositBoxInterfaceScript
import org.rsmod.content.skills.woodcutting.forestry.ForestryKitScript
import org.rsmod.events.EventBus
import org.rsmod.events.SuspendEvent
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.HeldOp
import org.rsmod.game.inv.InvObj
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.stat.PlayerStatMap
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class LogBasketScriptTest {
    private val events = EventBus()
    private val previousBus = PlayerSkillXP.eventBus
    private val player = Player().apply {
        members = true
        client = mockk<Client<Any, Any>>(relaxed = true)
        inv = invMap.getOrPut("inv.inv")
        worn = invMap.getOrPut("inv.worn")
        ifOpenTop("interface.toplevel_osrs_stretch")
    }
    private val inv = player.inv
    private val store = player.invMap.getOrPut("inv.log_basket")
    private val kit = player.invMap.getOrPut("inv.forestry_kit")
    private val bank = player.invMap.getOrPut("inv.bank")
    private val context = ScriptContext(events, CheatCommandMap(), EngineQueueCache())

    init {
        with(ForestryKitScript()) { context.startup() }
        with(LogBasketScript()) { context.startup() }
        PlayerSkillXP.eventBus = events
    }

    @AfterEach
    fun restoreBus() {
        PlayerSkillXP.eventBus = previousBus
    }

    @Test
    fun `fill moves only physical unnoted logs and bark and repeated empty keeps the overflow`() {
        val closed = InvObj(CLOSED)
        inv[0] = closed
        val logs = listOf(LOGS, "obj.hollow_bark", OAK, "obj.juniper_logs", "obj.rosewood_logs")
        val excluded = listOf(
            "obj.cert_logs", "obj.charcoal", "obj.logs_pyre", "obj.wint_bruma_root",
            "obj.fossil_sulliuscep_cap", "obj.sap_treated_logs",
        )
        (logs + excluded).forEachIndexed { i, obj -> inv[i + 1] = InvObj(obj) }
        val fill = HeldObjEvents.Op1(0, closed, getInvObj(closed), inv)
        repeat(2) { click(fill) }
        for (obj in logs) {
            assertEquals(0, inv.count(obj), obj)
            assertEquals(1, store.count(obj), obj)
        }
        for (obj in excluded) assertEquals(1, inv.count(obj), obj)

        inv.indices.filter { inv[it] == null }.forEach { inv[it] = InvObj("obj.shark") }
        val empty = HeldSubOpEvent(0, closed, getInvObj(closed), inv, HeldOp.Op3, 0)
        click(empty)
        assertEquals(5, store.occupiedSpace())
        inv[1] = null
        repeat(2) { click(empty) }
        assertEquals(4, store.occupiedSpace())
        for (obj in logs) assertEquals(1, inv.count(obj) + store.count(obj), obj)
    }

    @Test
    fun `worn fill stops at one shared cap and worn empty returns all 28`() {
        player.back = InvObj(CLOSED)
        val slot = Wearpos.Back.slot
        val fill = WornObjEvents.Op2(slot, InvObj(CLOSED))
        repeat(27) { store[it] = InvObj(OAK) }
        inv[0] = InvObj(LOGS)
        inv[1] = InvObj(LOGS)
        repeat(2) { click(fill) }
        assertEquals(28, store.occupiedSpace())
        assertEquals(1, inv.count(LOGS))
        assertEquals(1, store.count(LOGS))
        click(WornObjEvents.Op4(slot, InvObj(CLOSED)))
        assertEquals(InvObj(OPEN), player.back)
        player.bankCapacity = 1
        assertTrue(player.bankAppend(inv, 1))
        val open = InvObj(OPEN)
        val empty = WornSubOpEvent(slot, open, getInvObj(open), 3, 0)
        repeat(2) { click(empty) }
        assertEquals(27, inv.count(OAK))
        assertEquals(1, inv.count(LOGS))
        assertEquals(1, bank.count(LOGS))
        assertTrue(store.isEmpty())
        assertEquals(open, player.back)
    }

    @Test
    fun `accepting check empties the shared basket without borrowing logs for inventory actions`() {
        val closed = InvObj(CLOSED)
        inv[0] = closed
        player.back = InvObj(OPEN)
        store[0] = InvObj(OAK)
        store[1] = InvObj(LOGS)
        assertEquals(0, inv.count(OAK))
        click(HeldObjEvents.Op3(0, closed, getInvObj(closed), inv))
        player.resumeActiveCoroutine(ResumePauseButtonInput("component.chatmenu:options", 1))
        assertEquals(1, inv.count(OAK))
        assertEquals(1, inv.count(LOGS))
        assertTrue(store.isEmpty())
    }

    @Test
    fun `stale fill toggle and confirmation cannot act on an item in another slot`() {
        val closed = InvObj(CLOSED)
        inv[0] = closed
        inv[1] = closed
        inv[2] = InvObj(LOGS)
        val toggle = HeldObjEvents.Op4(1, closed, getInvObj(closed), inv)
        repeat(2) { click(toggle) }
        assertEquals(closed, inv[0])
        assertEquals(InvObj(OPEN), inv[1])
        click(HeldObjEvents.Op1(1, closed, getInvObj(closed), inv))
        assertTrue(store.isEmpty())
        assertEquals(1, inv.count(LOGS))
        click(HeldObjEvents.Op1(0, closed, getInvObj(closed), inv))
        click(HeldObjEvents.Op3(0, closed, getInvObj(closed), inv))
        assertTrue(player.ui.containsModal("interface.chatmenu"))
        inv[0] = InvObj("obj.shark")
        player.resumeActiveCoroutine(ResumePauseButtonInput("component.chatmenu:options", 1))
        assertEquals(1, store.count(LOGS))
        assertEquals(0, inv.count(LOGS))
        assertEquals(InvObj("obj.shark"), inv[0])
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `only a fitting tree reward bypasses a full inventory and counts once`(worn: Boolean) {
        inv.indices.forEach { inv[it] = InvObj("obj.shark") }
        if (worn) player.back = InvObj(OPEN) else inv[0] = InvObj(OPEN)
        repeat(27) { store[it] = InvObj(OAK) }
        assertTrue(player.skillNeedsSpace(SKILL, "loc.bankbooth"))
        assertTrue(player.skillNeedsSpace(SKILL))
        assertFalse(player.skillNeedsSpace(SKILL, "loc.tree"))
        player.righthand = InvObj("obj.bronze_axe")
        player.statMap.setCurrentLevel(SKILL, 1)
        assertTrue(cutTree())
        assertEquals(1, store.count(LOGS))
        assertTrue(player.skillNeedsSpace(SKILL, "loc.tree"))
        assertFalse(cutTree())
        assertEquals(PlayerStatMap.toFineXP(25.0).toInt(), player.statMap.getFineXP(SKILL))
        assertEquals(1, player.skillingProductCount(LOGS))
        assertEquals(27, store.count(OAK))
        inv[2] = null
        assertTrue(cutTree())
        assertEquals(1, inv.count(LOGS))
        assertEquals(1, store.count(LOGS))
        assertEquals(2, player.skillingProductCount(LOGS))
    }

    @Test
    fun `closed banked and non member baskets never bypass space checks`() {
        inv.indices.forEach { inv[it] = InvObj("obj.shark") }
        inv[0] = InvObj(CLOSED)
        bank[0] = InvObj(OPEN)
        player.back = InvObj(COMBINED_CLOSED)
        assertTrue(player.skillNeedsSpace(SKILL, "loc.tree"))
        assertEquals(SkillingAwardResult.InventoryFull, award(product()))
        player.members = false
        player.back = InvObj(OPEN)
        assertTrue(player.skillNeedsSpace(SKILL, "loc.tree"))
        assertEquals(SkillingAwardResult.InventoryFull, award(product()))
        assertTrue(store.isEmpty())
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `assembly and dismantling conserve components and both stores under repeated clicks`(open: Boolean) {
        val original = InvObj(if (open) OPEN else CLOSED)
        val combined = InvObj(if (open) COMBINED_OPEN else COMBINED_CLOSED)
        inv[0] = original
        inv[1] = InvObj(KIT)
        store[0] = InvObj(LOGS)
        kit[0] = InvObj(LEAVES, 14)
        val assemble = HeldUEvents.Type(getInvObj(original), 0, getInvObj(inv.getValue(1)), 1)
        click(assemble)
        assertEquals(original, inv[0])
        assertEquals(1, inv.count(KIT))
        inv[2] = InvObj(HARNESS)
        for (i in 3 until inv.size) inv[i] = InvObj("obj.shark")
        repeat(2) { click(assemble) }
        assertEquals(combined, inv[0])
        assertEquals(0, inv.count(KIT))
        assertEquals(0, inv.count(HARNESS))
        val dismantle = HeldSubOpEvent(0, combined, getInvObj(combined), inv, HeldOp.Op4, 1)
        inv[1] = InvObj("obj.shark")
        val before = inv.toList()
        click(dismantle)
        assertEquals(before, inv.toList())
        inv[1] = null
        repeat(2) { click(dismantle) }
        assertEquals(original, inv[0])
        assertEquals(1, inv.count(KIT))
        assertEquals(1, inv.count(HARNESS))
        assertEquals(25, inv.count("obj.shark"))
        assertEquals(1, store.count(LOGS))
        assertEquals(14, kit.count(LEAVES))
    }

    @Test
    fun `missing clicked ingredient cannot be replaced by a different copy of the basket`() {
        val harness = InvObj(HARNESS)
        val basket = InvObj(OPEN)
        inv[0] = harness
        inv[1] = basket
        inv[2] = basket
        inv[3] = InvObj(KIT)
        val event = HeldUEvents.Type(getInvObj(basket), 1, getInvObj(harness), 0)
        inv[1] = null
        val before = inv.toList()
        click(event)
        assertEquals(before, inv.toList())
        val fromKit = HeldUEvents.Type(getInvObj(inv.getValue(3)), 3, getInvObj(harness), 0)
        click(fromKit)
        assertEquals(InvObj(COMBINED_OPEN), inv[2])
        assertEquals(1, inv.occupiedSpace())
    }

    @Test
    fun `combined basket submenus fill separate stores and toggle only the selected basket`() {
        val closed = InvObj(COMBINED_CLOSED)
        inv[0] = closed
        inv[1] = InvObj(LEAVES, 2)
        inv[2] = InvObj(OAK)
        fun clickSub(op: HeldOp, choice: Int) =
            click(HeldSubOpEvent(0, closed, getInvObj(closed), inv, op, choice))
        clickSub(HeldOp.Op1, 0)
        assertEquals(2, kit.count(LEAVES))
        assertEquals(1, inv.count(OAK))
        clickSub(HeldOp.Op1, 1)
        assertEquals(0, inv.count(OAK))
        assertEquals(1, store.count(OAK))
        repeat(2) { clickSub(HeldOp.Op4, 0) }
        assertEquals(InvObj(COMBINED_OPEN), inv[0])
        clickSub(HeldOp.Op3, 1)
        assertEquals(1, store.count(OAK))
        player.back = inv[0]
        inv[0] = null
        val open = player.back!!
        val empty = WornSubOpEvent(Wearpos.Back.slot, open, getInvObj(open), 3, 1)
        repeat(2) { click(empty) }
        assertEquals(1, inv.count(OAK))
        assertTrue(store.isEmpty())
        assertEquals(2, kit.count(LEAVES))
        click(WornSubOpEvent(Wearpos.Back.slot, open, getInvObj(open), 3, 0))
        assertTrue(player.ui.containsModal("interface.forestry_kit_main"))
    }

    @Test
    fun `combined basket collects with a full pack and deposits only its logs at the bank`() {
        startBank()
        inv.indices.forEach { inv[it] = InvObj("obj.shark") }
        player.back = InvObj(COMBINED_OPEN)
        player.righthand = InvObj("obj.bronze_axe")
        player.statMap.setCurrentLevel(SKILL, 1)
        kit[0] = InvObj(LEAVES, 2)
        assertTrue(cutTree())
        assertEquals(1, store.count(LOGS))
        player.ifOpenMainModal("interface.bankmain", events)
        player.bankCapacity = 2
        val button = IfModalButton(
            ServerCacheManager.fromComponent("component.bankmain:depositcontainers"), -1, null, IfButtonOp.Op1,
        )
        repeat(2) { click(button) }
        assertTrue(store.isEmpty())
        assertEquals(1, bank.count(LOGS))
        assertEquals(28, inv.count("obj.shark"))
        assertEquals(2, kit.count(LEAVES))
        assertEquals(InvObj(COMBINED_OPEN), player.back)
    }

    @Test
    fun `confirmation rechecks combined contents and keeps only stores with surviving containers`() {
        val basket = InvObj(COMBINED_OPEN)
        inv[0] = basket
        inv[1] = InvObj(CLOSED)
        store[0] = InvObj(OAK)
        kit[0] = InvObj(LEAVES)
        val destroy = HeldObjEvents.Op5(0, basket, getInvObj(basket), inv)
        click(destroy)
        kit[0] = InvObj(LEAVES, 2)
        player.resumeActiveCoroutine(ResumePauseButtonInput("component.confirmdestroy:universe", 1))
        player.ifCloseChat(events)
        assertEquals(basket, inv[0])
        assertEquals(2, kit.count(LEAVES))
        click(destroy)
        player.resumeActiveCoroutine(ResumePauseButtonInput("component.confirmdestroy:universe", 1))
        assertNull(inv[0])
        assertTrue(kit.isEmpty())
        assertEquals(1, store.count(OAK))
    }

    @Test
    fun `larger changed bonus and redirected awards never displace or consume existing logs`() {
        inv[0] = InvObj(OPEN)
        inv[1] = InvObj(LOGS)
        repeat(27) { store[it] = InvObj(OAK) }
        assertEquals(SkillingAwardResult.Success, award(product().apply { count = 2 }))
        assertEquals(SkillingAwardResult.Success, award(product(bonus = true)))
        assertEquals(SkillingAwardResult.Success, award(product().apply { item = "obj.charcoal" }))
        assertEquals(SkillingAwardResult.Success, award(product().apply { destination = bank }))
        assertEquals(SkillingAwardResult.Success, award(product().apply {
            byproducts = listOf(SkillingByproduct("obj.charcoal"))
        }))
        events.subscribeUnbound(SkillingProductPrepareEvent::class.java) { product.cancelled = true }
        assertEquals(SkillingAwardResult.Cancelled, award(product()))
        assertEquals(5, inv.count(LOGS))
        assertEquals(2, inv.count("obj.charcoal"))
        assertEquals(1, bank.count(LOGS))
        assertEquals(27, store.count(OAK))
        assertEquals(0, store.count(LOGS))
    }

    @ParameterizedTest
    @ValueSource(strings = ["component.bankside:items", "component.bank_depositbox:inventory"])
    fun `empty at bank or box respects the clicked basket full bank and integer limit`(component: String) {
        startBank()
        val modal = if (component == "component.bankside:items") "interface.bankmain" else "interface.bank_depositbox"
        player.ifOpenMainModal(modal, events)
        player.bankCapacity = 1
        val basket = InvObj(OPEN)
        inv[0] = basket
        store[0] = InvObj(OAK)
        store[1] = InvObj(LOGS)
        store[2] = InvObj(LOGS)
        bank[0] = InvObj(LOGS, Int.MAX_VALUE - 1)
        val empty = IfModalButton(ServerCacheManager.fromComponent(component), 0, getInvObj(basket), IfButtonOp.Op9)
        inv[0] = InvObj(CLOSED)
        click(empty)
        assertEquals(3, store.occupiedSpace())
        inv[0] = basket
        repeat(2) { click(empty) }
        assertEquals(Int.MAX_VALUE, bank.count(LOGS))
        assertEquals(1, store.count(LOGS))
        assertEquals(1, store.count(OAK))
        assertEquals(basket, inv[0])
        assertNull(player.back)
    }

    @Test
    fun `empty containers requires an accessible basket and deposits once without unequipping`() {
        startBank()
        player.ifOpenMainModal("interface.bankmain", events)
        player.bankCapacity = 2
        repeat(28) { store[it] = InvObj(LOGS) }
        val button = IfModalButton(
            ServerCacheManager.fromComponent("component.bankmain:depositcontainers"), -1, null, IfButtonOp.Op1,
        )
        click(button)
        assertTrue(bank.isEmpty())
        player.back = InvObj(CLOSED)
        repeat(2) { click(button) }
        assertEquals(28, bank.count(LOGS))
        assertEquals(1, player.vars["varbit.bank_tab_main"])
        assertTrue(store.isEmpty())
        assertEquals(InvObj(CLOSED), player.back)
    }

    @Test
    fun `destroying a duplicate keeps linked logs and only a confirmed last destruction loses them`() {
        val basket = InvObj(CLOSED)
        inv[0] = basket
        bank[0] = InvObj(OPEN)
        store[0] = InvObj(OAK)
        val destroy = HeldObjEvents.Op5(0, basket, getInvObj(basket), inv)
        click(destroy)
        player.resumeActiveCoroutine(ResumePauseButtonInput("component.confirmdestroy:universe", 1))
        player.ifCloseChat(events)
        assertNull(inv[0])
        assertEquals(1, store.count(OAK))
        bank[0] = null
        inv[0] = basket
        click(destroy)
        player.resumeActiveCoroutine(ResumePauseButtonInput("component.confirmdestroy:universe", 0))
        player.ifCloseChat(events)
        assertEquals(basket, inv[0])
        assertEquals(1, store.count(OAK))
        click(destroy)
        store[1] = InvObj(LOGS)
        player.resumeActiveCoroutine(ResumePauseButtonInput("component.confirmdestroy:universe", 1))
        player.ifCloseChat(events)
        assertEquals(basket, inv[0])
        assertEquals(1, store.count(LOGS))
        assertEquals(1, store.count(OAK))
        click(destroy)
        player.resumeActiveCoroutine(ResumePauseButtonInput("component.confirmdestroy:universe", 1))
        assertNull(inv[0])
        assertTrue(store.isEmpty())
    }

    private fun startBank() {
        val bankScript = BankInvScript(events, mockk(), mockk())
        with(bankScript) { context.startup() }
        with(DepositBoxInterfaceScript(events, bankScript)) { context.startup() }
    }

    private fun cutTree(): Boolean {
        player.currentMapClock += 4
        player.processedMapClock = player.currentMapClock
        val tree = checkNotNull(ServerCacheManager.getObject("loc.tree".asRSCM()))
        val cutting = TreeCutting(XpModifiers(emptySet()), InvisibleLevels(emptySet()))
        val random = mockk<GameRandom>()
        every { random.randomDouble() } returns 0.0
        val access = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events }, getRandom = { random },
        )
        player.actionDelay = player.currentMapClock
        var result = false
        player.launch {
            val scope = ProtectedAccess(player, this, access)
            result = with(cutting) { scope.cutTick(mockk(), tree, { false }, {}) }
        }
        return result
    }

    private fun product(bonus: Boolean = false) = SkillingProduct(
        player, SKILL, LOGS, experience = 25.0, isBonus = bonus,
        source = SkillingProductSource.Woodcutting(mockk(), getInvObj(InvObj(LOGS))),
    )

    private fun award(product: SkillingProduct) = player.awardSkillingProduct(events, product)

    private fun click(event: SuspendEvent<ProtectedAccess>) {
        val access = ProtectedAccessContextFactory.empty().copy(getEventBus = { events })
        player.launch { check(events.publish(ProtectedAccess(player, this, access), event)) }
    }

    companion object {
        private const val SKILL = "stat.woodcutting"
        private const val CLOSED = "obj.log_basket_closed"
        private const val OPEN = "obj.log_basket_open"
        private const val COMBINED_CLOSED = "obj.forestry_basket_closed"
        private const val COMBINED_OPEN = "obj.forestry_basket_open"
        private const val HARNESS = "obj.forestry_sturdy_harness"
        private const val KIT = "obj.forestry_kit"
        private const val LEAVES = "obj.leaves_oak"
        private const val LOGS = "obj.logs"
        private const val OAK = "obj.oak_logs"

        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision = Files.readAllLines(Path.of("game.yml"))
                .first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }
    }
}
