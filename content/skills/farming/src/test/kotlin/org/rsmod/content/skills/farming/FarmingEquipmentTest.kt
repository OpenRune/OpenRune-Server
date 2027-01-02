package org.rsmod.content.skills.farming

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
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
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class FarmingEquipmentTest {
    @Test
    fun `bounty only rolls for an equipped amulet and allotment planting`() {
        val f = Fixture()
        val crop = FarmingCrops.all.first { it.kind == PatchKind.ALLOTMENT && it.seedsPerPlant == 3 }
        f.player.inv.set(0, InvObj(FarmingEquipment.BOUNTY))
        assertEquals(3, f.equipment.seedCost(f.player, crop))
        assertEquals(0, f.random.calls)
        f.player.inv.set(0, null)
        f.player.worn.set(2, InvObj(FarmingEquipment.BOUNTY))
        val herb = FarmingCrops.all.first { it.kind == PatchKind.HERB }
        assertEquals(1, f.equipment.seedCost(f.player, herb))
        assertEquals(0, f.random.calls)
        assertEquals(1, f.equipment.seedCost(f.player, crop))
        assertEquals(1, f.random.calls)
        assertEquals(10, f.equipment.bountyCharges(f.player))
    }

    @Test
    fun `bounty charges survive swapping amulets and the tenth success destroys only the equipped one`() {
        val f = Fixture()
        val crop = FarmingCrops.all.first { it.kind == PatchKind.ALLOTMENT && it.seedsPerPlant == 3 }
        f.player.worn.set(2, InvObj(FarmingEquipment.BOUNTY))
        f.player.inv.set(0, InvObj(FarmingEquipment.BOUNTY))
        f.equipment.planted(f.player, crop, 3)
        assertEquals(10, f.equipment.bountyCharges(f.player))
        repeat(9) { f.equipment.planted(f.player, crop, 1) }
        assertEquals(1, f.equipment.bountyCharges(f.player))
        f.player.worn.set(2, InvObj(FarmingEquipment.BOUNTY))
        assertEquals(1, f.equipment.bountyCharges(f.player))
        f.equipment.planted(f.player, crop, 1)
        assertEquals(null, f.player.worn[2])
        assertEquals(1, f.player.inv.count(FarmingEquipment.BOUNTY))
        assertEquals(10, f.equipment.bountyCharges(f.player))
    }

    @Test
    fun `breaking bounty resets charges only when the selected amulet is actually consumed`() {
        val f = Fixture()
        val script = FarmingEquipmentScript(f.equipment)
        val events = EventBus()
        with(script) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }
        f.player.inv.set(0, InvObj(FarmingEquipment.BOUNTY))
        f.player.worn.set(2, InvObj(FarmingEquipment.BOUNTY))
        VarPlayerIntMapSetter.set(f.player, FarmingEquipment.BOUNTY_USES, 9)
        val obj = InvObj(FarmingEquipment.BOUNTY)
        val type = checkNotNull(ServerCacheManager.getItem(obj.id))
        f.run(events) {
            assertTrue(events.publish(this, HeldObjEvents.Op4(0, obj, type, inv)))
        }
        assertEquals(0, f.player.inv.count(FarmingEquipment.BOUNTY))
        assertEquals(1, f.player.worn.count(FarmingEquipment.BOUNTY))
        assertEquals(10, f.equipment.bountyCharges(f.player))
        VarPlayerIntMapSetter.set(f.player, FarmingEquipment.BOUNTY_USES, 4)
        f.run(events) {
            assertTrue(events.publish(this, HeldObjEvents.Op4(0, obj, type, inv)))
        }
        assertEquals(6, f.equipment.bountyCharges(f.player))
        assertEquals(1, f.player.worn.count(FarmingEquipment.BOUNTY))
    }

    @Test
    fun `inventory cape gives no bonus while inventory secateurs do and cape only boosts herbs`() {
        val f = Fixture()
        val herb = FarmingCrops.all.first { it.kind == PatchKind.HERB && it.magicSecateurs }
        val allotment = FarmingCrops.all.first { it.kind == PatchKind.ALLOTMENT }
        f.player.inv.set(0, InvObj("obj.skillcape_farming"))
        f.player.inv.set(1, InvObj("obj.fairy_enchanted_secateurs"))
        assertEquals(10, f.equipment.harvestItemPercent(f.player, herb))
        f.player.worn.set(1, f.player.inv[0])
        f.player.inv.set(0, null)
        assertEquals(15, f.equipment.harvestItemPercent(f.player, herb))
        assertEquals(10, f.equipment.harvestItemPercent(f.player, allotment))
        val flower = FarmingCrops.all.first { it.kind == PatchKind.FLOWER && !it.magicSecateurs }
        assertEquals(0, f.equipment.harvestItemPercent(f.player, flower))
    }

    @Test
    fun `farmer set bonus adds each piece and the full set bonus`() {
        val mod = FarmerWornSetXpModifiers()
        assertEquals(0.0, mod.bonus(false, false, false, false), 1e-9)
        assertEquals(0.004, mod.bonus(true, false, false, false), 1e-9)
        assertEquals(0.008 + 0.006, mod.bonus(false, true, true, false), 1e-9)
        assertEquals(0.004 + 0.008 + 0.006 + 0.002 + 0.005, mod.bonus(true, true, true, true), 1e-9)
    }

    private class FixedRandom : GameRandom {
        var calls = 0
        override fun of(maxExclusive: Int): Int { calls++; return 0 }
        override fun of(minInclusive: Int, maxInclusive: Int): Int = minInclusive
        override fun randomDouble(): Double = 0.0
    }

    private class Fixture {
        val random = FixedRandom()
        val equipment = FarmingEquipment(random)

        @OptIn(InternalApi::class)
        val player = Player().apply {
            client = SilentClient()
            uuid = 801L
            slotId = 1
            assignUid()
            inv = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())), arrayOfNulls(28))
            worn = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())), arrayOfNulls(14))
        }

        fun run(events: EventBus, action: suspend ProtectedAccess.() -> Unit) {
            val coroutine = GameCoroutine("farming-equipment-test")
            player.activeCoroutine = coroutine
            val access = ProtectedAccess(player, coroutine, ProtectedAccessContextFactory.empty().copy(getEventBus = { events }))
            var outcome: Result<Unit>? = null
            val body: suspend () -> Unit = { access.action() }
            body.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) { outcome = result }
            })
            checkNotNull(outcome).getOrThrow()
        }
    }

    companion object {
        private val RESTORED = mutableListOf<() -> Unit>()

        @JvmStatic @BeforeAll fun cache() {
            loadFarmingTestCache()
            installFarmingTestInventory(RESTORED)
        }

        @JvmStatic @AfterAll fun restore() {
            RESTORED.asReversed().forEach { it() }
            RESTORED.clear()
        }
    }
}
