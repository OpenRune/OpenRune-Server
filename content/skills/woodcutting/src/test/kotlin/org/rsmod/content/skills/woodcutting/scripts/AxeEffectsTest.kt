package org.rsmod.content.skills.woodcutting.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.AfterAll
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
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.events.interact.HeldSubOpEvent
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.events.skilling.SkillingByproduct
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductPrepareEvent
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.righthand
import org.rsmod.api.player.ring
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.skilling.skillingProductCount
import org.rsmod.api.player.ui.ifOpenTop
import org.rsmod.api.random.GameRandom
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.stats.xpmod.XpMod
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.smithing.SmithingCrystalSingingRow
import org.rsmod.content.skills.woodcutting.forestry.ForestryKitScript
import org.rsmod.content.skills.woodcutting.forestry.ForestryKitStorageHook
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.HeldOp
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class AxeEffectsTest {
    @ParameterizedTest
    @ValueSource(strings = ["dbrow.crystal_axe", "dbrow.crystal_felling_axe"])
    fun `singing a crystal axe initializes only the new axe and its first log costs one charge`(
        recipe: String,
    ) {
        val f = Fixture(1)
        with(AxeCharges()) { ScriptContext(f.events, CheatCommandMap(), EngineQueueCache()).startup() }
        val row = SmithingCrystalSingingRow.getRow(recipe)
        val inputs = row.input.zip(row.inputAmount).map { (item, amount) ->
            SkillingInput(item.internalName, amount)
        }
        val existing = InvObj(row.output, vars = 33)
        f.inv[0] = existing
        inputs.forEachIndexed { i, input -> f.inv[i + 1] = InvObj(input.item, input.count) }
        for (slot in inputs.size + 1 until f.inv.size) f.inv[slot] = InvObj("obj.spade")
        fun sing() = f.access.awardSkillingProduct(
            SkillingProduct(
                f.player, "stat.smithing", row.output.internalName,
                source = SkillingProductSource.CrystalSinging(row), inputs = inputs,
            )
        )
        assertEquals(SkillingAwardResult.Success, sing())
        assertEquals(SkillingAwardResult.Cancelled, sing())
        assertEquals(existing, f.inv[0])
        assertEquals(2, f.inv.count(row.output.internalName))
        inputs.forEach { assertEquals(0, f.inv.count(it.item)) }
        val slot = f.inv.indexOfFirst { it?.id == existing.id && it != existing }
        assertEquals(10000, f.inv.getValue(slot).axeCharges)
        assertTrue(f.chop(f.inv.getValue(slot)))
        assertEquals(9999, f.inv.getValue(slot).axeCharges)
        assertEquals(existing, f.inv[0])
    }

    @OptIn(InternalApi::class)
    @Test
    fun `felling axe consumes kit ration and sends log to basket`() {
        val f = Fixture(1)
        f.player.members = true
        val scripts = ScriptContext(f.events, CheatCommandMap(), EngineQueueCache())
        with(ForestryKitScript()) { scripts.startup() }
        with(LogBasketScript()) { scripts.startup() }
        f.inv[0] = InvObj("obj.forestry_kit")
        f.inv[1] = InvObj("obj.log_basket_open")
        f.inv[2] = InvObj("obj.dragon_axe_2h")
        f.kit[0] = InvObj(RATION, 2)
        assertEquals(2, f.inv.count(RATION))
        assertTrue(f.tick())
        assertEquals(1, f.kit.physicalCount(RATION))
        assertEquals(275, f.xp())
        assertEquals(1, f.player.invMap.getOrPut("inv.log_basket").physicalCount(LOGS))
        assertEquals(0, f.inv.physicalCount(LOGS))
    }

    @Test
    fun `regular axe only consumes a ration for a successful low energy roll`() {
        for (roll in 0..9) {
            val f = Fixture(roll)
            f.inv[0] = InvObj("obj.rune_axe")
            f.inv[1] = InvObj(RATION, 2)
            f.player.runEnergy = 9000
            assertTrue(f.chop(f.inv.getValue(0)))
            assertTrue(f.random.bounds.isEmpty())
            assertEquals(2, f.inv.count(RATION))
            f.player.runEnergy = 8999
            assertTrue(f.chop(f.inv.getValue(0)))
            assertEquals(if (roll < 3) 10000 else 8999, f.player.runEnergy)
            assertEquals(if (roll < 3) 1 else 2, f.inv.count(RATION))
            assertEquals(2, f.inv.count(LOGS))
            assertEquals(500, f.xp())
        }
    }

    @Test
    fun `energised clean cut costs one stored ration and cancelled awards restore nothing`() {
        for (cancel in listOf(false, true)) {
            val f = Fixture(0)
            f.inv[0] = InvObj("obj.dragon_axe_2h")
            f.inv[1] = InvObj("obj.forestry_kit")
            f.kit[0] = InvObj(RATION, 2)
            f.player.runEnergy = 3000
            f.events.subscribeUnbound(SkillingProductPrepareEvent::class.java) { product.cancelled = cancel }
            assertEquals(!cancel, f.chop(f.inv.getValue(0)))
            assertEquals(if (cancel) 3000 else 5000, f.player.runEnergy)
            assertEquals(if (cancel) 2 else 1, f.kit.physicalCount(RATION))
            assertEquals(if (cancel) 0 else 275, f.xp())
            assertEquals(0, f.inv.count(LOGS))
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `only a burn spends the selected axe's last charge and preserves the chop`(worn: Boolean) {
        for (roll in 0..2) {
            val f = Fixture(roll, bonus = 0.025)
            val axe = InvObj("obj.infernal_axe", vars = OTHER_BITS + 1)
            f.player.righthand = axe.copy()
            f.inv[0] = axe.copy()
            if (worn) f.player.righthand = axe else f.inv[0] = axe
            assertTrue(f.chop(axe, "obj.mahogany_logs"))

            val burns = roll == 0
            val left = if (burns) InvObj("obj.infernal_axe_empty", vars = OTHER_BITS) else axe
            assertEquals(if (worn) left else axe, f.player.righthand)
            assertEquals(if (worn) axe else left, f.inv[0])
            assertEquals(if (burns) 807 else 0, f.xp("stat.firemaking"))
            assertEquals(listOf(3), f.random.bounds)
            f.assertChop("obj.mahogany_logs", if (burns) 0 else 1, 25.625)
        }
    }

    @Test
    fun `infernal respects burnable logs toggle and empty charges without a firemaking level gate`() {
        val f = Fixture(0)
        f.inv[0] = InvObj("obj.infernal_axe", vars = 2)
        f.chop(f.inv.getValue(0), "obj.celastrus_wood")
        f.chop(f.inv.getValue(0), "obj.hollow_bark")
        f.access.vars[BURN_DISABLED] = 1
        f.chop(f.inv.getValue(0))
        assertTrue(f.random.bounds.isEmpty())
        assertEquals(2, f.inv.getValue(0).axeCharges)
        f.access.vars[BURN_DISABLED] = 0
        f.chop(f.inv.getValue(0), "obj.redwood_logs")
        assertEquals(1, f.inv.getValue(0).axeCharges)
        assertEquals(1750, f.xp("stat.firemaking"))
        assertEquals(0, f.inv.count("obj.redwood_logs"))
        f.inv[0] = InvObj("obj.infernal_axe")
        f.chop(f.inv.getValue(0))
        assertEquals(InvObj("obj.infernal_axe_empty"), f.inv[0])
        assertEquals(2, f.inv.count(LOGS))
        assertEquals(listOf(3), f.random.bounds)
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `one physical or stored ration per success including clean cuts then ordinary chopping`(stored: Boolean) {
        for (roll in 0..4) {
            val f = Fixture(roll, bonus = 0.025)
            val axe = InvObj("obj.dragon_axe_2h")
            if (stored) {
                f.inv[0] = InvObj("obj.forestry_kit")
                f.kit[0] = InvObj(RATION)
                f.player.righthand = axe
            } else {
                f.inv[0] = axe
                f.inv[1] = InvObj(RATION)
            }
            assertTrue(f.chop(axe))
            val logs = if (roll == 0) 0 else 1
            f.assertChop(LOGS, logs, 28.1875)
            assertEquals(1, f.completed.single().inputCount)
            assertEquals(0, f.inv.count(RATION))
            assertEquals(0, f.kit.physicalCount(RATION))
            f.chop(if (stored) f.player.righthand!! else f.inv.getValue(0))
            assertEquals(logs + 1, f.inv.count(LOGS))
            assertEquals(25.625, f.completed.last().experienceGranted, 0.00001)
            assertEquals(listOf(5), f.random.bounds)
        }
    }

    @Test
    fun `crystal felling clean cut drains once and inactive form still uses rations`() {
        val f = Fixture(0)
        f.inv[0] = InvObj("obj.crystal_axe_2h", vars = 1)
        f.inv[1] = InvObj(RATION, 2)
        f.chop(f.inv.getValue(0))
        f.assertChop(LOGS, 0, 27.5)
        assertEquals(InvObj("obj.crystal_axe_2h_inactive"), f.inv[0])
        assertEquals(1, f.inv.count(RATION))
        f.chop(f.inv.getValue(0))
        assertEquals(0, f.inv.count(RATION))
        assertEquals(550, f.xp())
        assertEquals(0, f.inv.count(LOGS))
    }

    @ParameterizedTest
    @ValueSource(strings = ["obj.elven_signet", "obj.celestial_signet", "obj.celestial_signet_charged"])
    fun `worn signets save exactly one roll in ten without spending their own charges`(signet: String) {
        for (roll in 0..9) {
            val f = Fixture(roll)
            val ring = InvObj(signet, vars = 8)
            f.player.ring = ring
            val axe = InvObj("obj.crystal_axe", vars = 1)
            f.player.righthand = axe
            f.chop(axe)
            assertEquals(if (roll == 0) axe else InvObj("obj.crystal_axe_inactive"), f.player.righthand)
            assertEquals(ring, f.player.ring)
            assertEquals(listOf(10), f.random.bounds)
            f.assertChop(LOGS, 1, 25.0)
        }
    }

    @Test
    fun `crystal exceptions and carried signet leave only the normal chop chargeable`() {
        val f = Fixture(0)
        f.inv[0] = InvObj("obj.crystal_axe", vars = 2)
        f.inv[1] = InvObj("obj.elven_signet")
        f.chop(f.inv.getValue(0), "obj.prif_crystal_shard")
        f.chop(f.inv.getValue(0), "obj.celastrus_wood")
        assertEquals(2, f.inv.getValue(0).axeCharges)
        f.chop(f.inv.getValue(0))
        assertEquals(1, f.inv.getValue(0).axeCharges)
        assertTrue(f.random.bounds.isEmpty())
    }

    @Test
    fun `cancellation disappearing inputs and disappearing tool grant nothing`() {
        for (roll in 0..1) {
            for (remove in 0..2) {
                val f = Fixture(roll)
                val axe = InvObj("obj.crystal_axe_2h", vars = 1)
                f.inv[0] = axe
                f.inv[1] = InvObj(RATION)
                f.events.subscribeUnbound(SkillingProductPrepareEvent::class.java) {
                    when (remove) {
                        0 -> product.cancelled = true
                        1 -> f.inv[1] = null
                        2 -> f.inv[0] = InvObj("obj.dragon_axe")
                    }
                }
                assertFalse(f.chop(axe))
                assertEquals(if (remove == 2) InvObj("obj.dragon_axe") else axe, f.inv[0])
                assertEquals(if (remove == 1) 0 else 1, f.inv.count(RATION))
                assertEquals(0, f.inv.count(LOGS))
                assertEquals(0, f.xp())
                assertTrue(f.completed.isEmpty())
            }
        }
    }

    @Test
    fun `destroyed primary keeps subscriber byproducts and destination or rolls back everything`() {
        for (full in listOf(false, true)) {
            val f = Fixture(0)
            val axe = InvObj("obj.crystal_axe_2h", vars = 1)
            f.inv[0] = axe
            f.inv[1] = InvObj("obj.forestry_kit")
            f.kit[0] = InvObj(RATION)
            val bank = inventory("inv.bank")
            if (full) bank[0] = InvObj("obj.coins", Int.MAX_VALUE)
            f.events.subscribeUnbound(SkillingProductPrepareEvent::class.java) {
                product.byproducts = listOf(SkillingByproduct("obj.coins"), SkillingByproduct("obj.oak_logs"))
                product.destination = bank
            }
            assertEquals(!full, f.chop(axe))
            assertEquals(if (full) 1 else 0, f.kit.physicalCount(RATION))
            assertEquals(if (full) axe else InvObj("obj.crystal_axe_2h_inactive"), f.inv[0])
            assertEquals(if (full) Int.MAX_VALUE else 1, bank.count("obj.coins"))
            assertEquals(if (full) 0 else 1, bank.count("obj.oak_logs"))
            assertEquals(0, bank.count(LOGS))
            assertEquals(if (full) 0 else 275, f.xp())
        }
    }

    @Test
    fun `changed log yield costs one charge and ration or nothing if the last slot fills`() {
        for (fits in listOf(false, true)) {
            val f = Fixture(1)
            val axe = InvObj("obj.crystal_axe_2h", vars = 3)
            f.inv[0] = axe
            f.inv[1] = InvObj(RATION, Int.MAX_VALUE)
            for (i in 2 until f.inv.size - 2) f.inv[i] = InvObj("obj.oak_logs")
            f.events.subscribeUnbound(SkillingProductPrepareEvent::class.java) {
                product.count = 2
                product.grantsExperience = false
                if (!fits) f.inv[f.inv.size - 1] = InvObj("obj.coins")
            }

            assertEquals(fits, f.chop(axe))
            assertEquals(if (fits) 2 else 3, f.inv.getValue(0).axeCharges)
            assertEquals(if (fits) Int.MAX_VALUE - 1 else Int.MAX_VALUE, f.inv.count(RATION))
            assertEquals(if (fits) 2 else 0, f.inv.count(LOGS))
            assertEquals(0, f.xp())
            if (fits) f.assertChop(LOGS, 2, 0.0) else assertTrue(f.completed.isEmpty())
        }
    }

    @Test
    fun `unselected axes never supply their effects`() {
        val f = Fixture(0)
        val axe = InvObj("obj.dragon_axe")
        f.inv[0] = axe
        f.inv[1] = InvObj("obj.infernal_axe", vars = 1)
        f.player.righthand = InvObj("obj.crystal_axe_2h", vars = 2)
        f.inv[2] = InvObj(RATION)
        f.chop(axe)
        f.assertChop(LOGS, 1, 25.0)
        assertEquals(1, f.inv.count(RATION))
        assertEquals(1, f.inv.getValue(1).axeCharges)
        assertEquals(2, f.player.righthand?.axeCharges)
        assertTrue(f.random.bounds.isEmpty())
    }

    @Test
    fun `full inventory and repeat tick cannot consume duplicate charges or yields`() {
        val f = Fixture(0)
        f.inv[0] = InvObj("obj.infernal_axe", vars = 2)
        for (i in 1 until f.inv.size) f.inv[i] = InvObj("obj.oak_logs")
        assertFalse(f.tick())
        assertEquals(2, f.inv.getValue(0).axeCharges)
        assertTrue(f.prepared.isEmpty())
        f.inv[1] = null
        assertTrue(f.tick())
        assertTrue(f.tick())
        assertEquals(1, f.inv.getValue(0).axeCharges)
        assertEquals(1, f.depletions)
        f.assertChop(LOGS, 0, 25.0)
    }

    @Test
    fun `cancelled roll and depletion veto do not spend a tree yield`() {
        for (cancel in listOf(false, true)) {
            val f = Fixture(0)
            f.inv[0] = InvObj("obj.infernal_axe", vars = 2)
            f.events.subscribeUnbound(SkillingProductPrepareEvent::class.java) {
                if (cancel) product.cancelled = true else product.depletes = false
            }
            f.tick()
            assertEquals(0, f.depletions)
            assertEquals(if (cancel) 2 else 1, f.inv.getValue(0).axeCharges)
            assertEquals(if (cancel) 0 else 200, f.xp("stat.firemaking"))
        }
    }

    @Test
    fun `infernal creation uses unboosted levels and pays once in the clicked slots`() {
        val f = Fixture(0)
        val dragon = InvObj("obj.dragon_axe")
        val stone = InvObj("obj.smouldering_stone")
        f.inv[0] = dragon
        for (i in 1 until f.inv.size) f.inv[i] = stone
        f.player.ifOpenTop("interface.toplevel_osrs_stretch")
        with(AxeCharges()) { ScriptContext(f.events, CheatCommandMap(), EngineQueueCache()).startup() }
        val use = HeldUEvents.Type(item("obj.dragon_axe"), 0, item("obj.smouldering_stone"), 3)
        fun create() {
            f.player.launch {
                val access = ProtectedAccess(f.player, this,
                    ProtectedAccessContextFactory.empty().copy(getEventBus = { f.events }))
                assertTrue(f.events.publish(access, use))
            }
        }
        f.player.statMap.setBaseLevel("stat.woodcutting", 60)
        f.player.statMap.setBaseLevel("stat.firemaking", 85)
        create()
        assertEquals(dragon, f.inv[0])
        f.player.statMap.setBaseLevel("stat.woodcutting", 61)
        f.player.statMap.setBaseLevel("stat.firemaking", 84)
        create()
        assertEquals(stone, f.inv[3])
        f.player.statMap.setBaseLevel("stat.firemaking", 85)
        create()
        f.player.resumeActiveCoroutine(ResumePauseButtonInput("component.chatmenu:options", 1))
        assertEquals(InvObj("obj.infernal_axe", vars = 5000), f.inv[0])
        assertNull(f.inv[3])
        assertEquals(26, f.inv.count("obj.smouldering_stone"))
        assertEquals(2000, f.xp())
        assertEquals(3500, f.xp("stat.firemaking"))
        f.recharge(dragon, "obj.smouldering_stone", "obj.infernal_axe", 1)
        assertEquals(26, f.inv.count("obj.smouldering_stone"))
    }

    @Test
    fun `ornamented axe toggle ignores style changes and stale clicks`() {
        val f = Fixture(0)
        val axe = InvObj("obj.trailblazer_axe", vars = 5)
        f.inv[0] = axe
        with(AxeCharges()) { ScriptContext(f.events, CheatCommandMap(), EngineQueueCache()).startup() }
        fun select(subop: Int) {
            val event = HeldSubOpEvent(0, axe, item("obj.trailblazer_axe"), f.inv, HeldOp.Op4, subop)
            f.player.launch { assertTrue(f.events.publish(f.access, event)) }
        }
        select(0)
        assertEquals(0, f.access.vars[BURN_DISABLED])
        select(1)
        assertEquals(1, f.access.vars[BURN_DISABLED])
        f.inv[0] = null
        select(1)
        assertEquals(1, f.access.vars[BURN_DISABLED])
    }

    @Test
    fun `recharge preserves bits and consumes one clicked offering only once even in full inventory`() {
        for (material in listOf("obj.smouldering_stone", "obj.dragon_axe")) {
            val f = Fixture(0)
            val empty = InvObj("obj.trailblazer_axe_empty", vars = OTHER_BITS)
            f.inv[0] = empty
            for (i in 1 until f.inv.size) f.inv[i] = InvObj(material)
            repeat(2) { f.recharge(empty, material, "obj.trailblazer_axe", 1) }
            assertEquals(InvObj("obj.trailblazer_axe", vars = OTHER_BITS + 5000), f.inv[0])
            assertNull(f.inv[1])
            assertEquals(f.inv.size - 2, f.inv.count(material))
            assertEquals(2000, f.xp())
            assertEquals(3500, f.xp("stat.firemaking"))
        }
    }

    @Test
    fun `shards cannot overflow or pay a stale recharge and reactivate a crystal felling axe`() {
        val f = Fixture(0)
        val empty = InvObj("obj.crystal_axe_2h_inactive")
        val charged = "obj.crystal_axe_2h"
        val shard = "obj.prif_crystal_shard"
        f.inv[0] = empty
        f.inv[1] = InvObj("obj.coins", 200)
        f.recharge(empty, shard, charged, 200)
        assertEquals(empty, f.inv[0])
        assertEquals(200, f.inv.count("obj.coins"))
        f.inv[1] = InvObj(shard, Int.MAX_VALUE)
        f.recharge(empty, shard, charged, Int.MAX_VALUE)
        assertEquals(empty, f.inv[0])
        f.recharge(empty, shard, charged, 199)
        f.recharge(empty, shard, charged, 199)
        assertEquals(InvObj(charged, vars = 19900), f.inv[0])
        f.recharge(f.inv.getValue(0), shard, charged, 1)
        f.recharge(f.inv.getValue(0), shard, charged, 1)
        assertEquals(InvObj(charged, vars = 20000), f.inv[0])
        assertEquals(Int.MAX_VALUE - 200, f.inv.count(shard))
        assertEquals(0, f.xp())
    }

    private class Fixture(roll: Int, bonus: Double = 0.0) {
        val events = EventBus()
        val random = FixedRandom(roll)
        val player = Player().apply {
            client = mockk<Client<Any, Any>>(relaxed = true)
            inv = inventory("inv.inv").also { it.owner = this }
            worn = inventory("inv.worn")
            statMap.setBaseLevel(WC, 99)
            statMap.setCurrentLevel(WC, 99)
            statMap.setBaseLevel("stat.firemaking", 99)
            runEnergy = 10000
            currentMapClock = 100
            actionDelay = currentMapClock
            skillAnimDelay = currentMapClock + 1
        }
        val inv = player.inv
        val kit = player.invMap.getOrPut("inv.forestry_kit")
        val access = ProtectedAccess(
            player,
            GameCoroutine("axe-effects"),
            ProtectedAccessContextFactory.empty().copy(getEventBus = { events }, getRandom = { random }),
        )
        private val cutting =
            TreeCutting(XpModifiers(setOf(XpMod { bonus })), InvisibleLevels(emptySet()))
        private val tree = mockk<BoundLocInfo>()
        val prepared = mutableListOf<String>()
        val completed = mutableListOf<SkillingActionContext.Product>()
        var depletions = 0

        init {
            events.subscribeUnbound(SkillingProductPrepareEvent::class.java) { prepared += product.item }
            events.subscribeUnbound(SkillingActionCompleteEvent::class.java) {
                completed += context as SkillingActionContext.Product
            }
        }

        fun xp(stat: String = WC) = player.statMap.getFineXP(stat)

        fun chop(axe: InvObj, logs: String = LOGS) =
            with(cutting) { access.awardChop(tree, item(logs), 25.0, axe) }

        fun tick() = with(cutting) {
            val type = checkNotNull(ServerCacheManager.getObject("loc.tree".asRSCM()))
            access.cutTick(tree, type, { it }, { depletions++ })
        }

        fun recharge(axe: InvObj, material: String, charged: String, amount: Int) {
            val event = HeldUEvents.Type(checkNotNull(ServerCacheManager.getItem(axe.id)), 0, item(material), 1)
            with(AxeCharges()) { access.recharge(event, axe, item(charged), amount) }
        }

        fun assertChop(item: String, count: Int, xp: Double) {
            assertEquals(listOf(item), prepared)
            val product = completed.single()
            assertEquals(item, product.item)
            assertEquals(item, (product.source as SkillingProductSource.Woodcutting).productType.internalName)
            assertEquals(count, product.count)
            assertEquals(count, inv.count(item))
            assertEquals(count, player.skillingProductCount(item))
            assertEquals(xp, product.experienceGranted, 0.00001)
            assertEquals((xp * 10).toInt(), xp())
        }
    }

    private class FixedRandom(private val roll: Int) : GameRandom {
        val bounds = mutableListOf<Int>()

        override fun of(maxExclusive: Int): Int {
            bounds += maxExclusive
            return roll
        }

        override fun of(minInclusive: Int, maxInclusive: Int) = error("Unexpected ranged roll")
        override fun randomDouble() = 0.0
    }

    companion object {
        private const val WC = "stat.woodcutting"
        private const val RATION = "obj.forestry_ration"
        private const val LOGS = "obj.logs"
        private const val OTHER_BITS = 1 shl 20
        private val RESTORE = mutableListOf<() -> Unit>()

        private fun item(name: String) = checkNotNull(ServerCacheManager.getItem(name.asRSCM()))

        private fun inventory(name: String): Inventory {
            val type = checkNotNull(ServerCacheManager.getInventory(name.asRSCM()))
            return Inventory(type, arrayOfNulls(type.size))
        }

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun setup() {
            val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision = Files.readAllLines(root.resolve("game.yml"))
                .first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
            for ((owner, name) in listOf(
                "InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName("org.rsmod.api.invtx.$owner").getDeclaredField(name)
                field.isAccessible = true
                val previous = field.get(null)
                RESTORE += { field.set(null, previous) }
            }
            val previous = InvVirtualStorageHolder.instance
            RESTORE += { InvVirtualStorageHolder.instance = previous }
            val scripts = ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache())
            with(InvTransactionsScript(PlayerItemStorage(setOf(ForestryKitStorageHook())))) {
                scripts.startup()
            }
            with(AxeCharges()) { scripts.startup() }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            RESTORE.asReversed().forEach { it() }
        }
    }
}
