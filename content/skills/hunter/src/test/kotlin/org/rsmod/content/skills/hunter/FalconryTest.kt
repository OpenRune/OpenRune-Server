package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.table.hunter.HunterFalconryFeesRow
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class FalconryTest {
    private val registry = ObjRegistry(ZoneUpdateMap())
    private val npcs = NpcList()
    private val f = HunterFixture()
    private val script =
        FalconryScript(
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            f.random,
            MapClock(100),
            npcs,
            HunterBones(emptySet(), mockk()),
            ObjRepository(MapClock(100), registry),
            HunterLootTracker(),
            mockk(relaxed = true),
        )
    private val flights: HashMap<PlayerUid, MutableList<FalconryScript.Flight>> = f.field(script, "flights")
    private val kebbits: List<FalconryScript.Kebbit> = f.field(script, "kebbits")
    private val spotted = kebbits.single { it.npc == "npc.huntingbeast_speedy" }
    private val dashing = kebbits.single { it.npc == "npc.huntingbeast_speedy2" }
    private val fees = HunterFalconryFeesRow.getRow("dbrow.hunter_falconry_fees")

    private fun catch(kebbit: FalconryScript.Kebbit = spotted): Npc {
        val type = checkNotNull(ServerCacheManager.getNpc(kebbit.npc.asRSCM(RSCMType.NPC)))
        val npc = Npc(type, f.player.coords)
        npc.slotId = checkNotNull(npcs.nextFreeSlot())
        npcs[npc.slotId] = npc
        npc.assignUid()
        val flight = FalconryScript.Flight(kebbit, npc.uid, hit = true, landCycle = 100)
        flight.state = FalconryScript.FlightState.OnPrey
        flights.getOrPut(f.player.uid) { mutableListOf() } += flight
        return npc
    }

    private fun held(kebbit: FalconryScript.Kebbit) = (kebbit.loot + kebbit.fur).sumOf { f.total(it) }

    private fun onGround(obj: String) =
        registry.findAll(f.player.coords).filter { it.type == InvObj(obj, 1).id }.sumOf { it.count.toLong() }

    private fun gloves() = FalconryScript.GLOVES.sumOf { f.total(it) }

    @Test
    fun `a falcon retrieved twice gives its catch once`() {
        val falcon = catch()
        f.call(script, "retrieve", falcon)
        f.call(script, "retrieve", falcon)
        assertEquals(spotted.loot.size + 1L, held(spotted))
        assertTrue(flights.isEmpty())
    }

    @Test
    fun `two falcons each give their catch once and leave one glove`() {
        f.player.worn.set(Wearpos.RightHand.slot, InvObj(FalconryScript.EMPTY_GLOVE, 1))
        val falcons = listOf(catch(), catch())
        repeat(2) { for (falcon in falcons) f.call(script, "retrieve", falcon) }
        assertEquals(2 * (spotted.loot.size + 1L), held(spotted))
        assertEquals(1L, gloves())
        assertEquals(1L, f.total(FalconryScript.FALCON_GLOVE))
        assertTrue(flights.isEmpty())
    }

    @Test
    fun `a full inventory drops the meat once, discards the rest and keeps what it held`() {
        val meat = "obj.huntingbeast_speedy2_meat"
        val falcon = catch(dashing)
        f.fill()
        f.call(script, "retrieve", falcon)
        f.call(script, "retrieve", falcon)
        assertEquals(0L, held(dashing))
        assertEquals(1L, onGround(meat))
        assertTrue(registry.findAll(f.player.coords).all { it.neverBecomesPublic })
        assertEquals(0L, onGround(dashing.fur) + onGround(HunterBones.BONES))
        assertEquals(28L, f.total(DAGGER))
        assertTrue(flights.isEmpty())
    }

    @Test
    fun `investing twice takes the coins once`() {
        f.player.inv.set(0, InvObj(FalconryScript.COINS, fees.investment * 2))
        f.call(script, "payInvestment")
        f.call(script, "payInvestment")
        assertEquals(fees.investment.toLong(), f.total(FalconryScript.COINS))
        assertEquals(1, f.player.vars[FalconryScript.INVESTED])
    }

    @Test
    fun `too few coins invest nothing`() {
        f.player.inv.set(0, InvObj(FalconryScript.COINS, fees.investment - 1))
        f.call(script, "payInvestment")
        assertEquals(fees.investment - 1L, f.total(FalconryScript.COINS))
        assertEquals(0, f.player.vars[FalconryScript.INVESTED])
    }

    @Test
    fun `a falcon hired twice takes one fee and gives one glove`() {
        f.player.inv.set(0, InvObj(FalconryScript.COINS, fees.fee * 2))
        f.call(script, "takeFalcon", fees.fee)
        f.call(script, "takeFalcon", fees.fee)
        assertEquals(fees.fee.toLong(), f.total(FalconryScript.COINS))
        assertEquals(1L, gloves())
    }

    @Test
    fun `coins gone before the fee is paid give no glove`() {
        f.call(script, "takeFalcon", fees.fee)
        assertEquals(0L, f.total(FalconryScript.COINS))
        assertEquals(0L, gloves())
    }

    @Test
    fun `a hire moves the wielded weapon to the inventory`() {
        f.player.inv.set(0, InvObj(FalconryScript.COINS, fees.fee))
        f.player.worn.set(Wearpos.RightHand.slot, InvObj(DAGGER, 1))
        f.call(script, "quickFalcon")
        assertEquals(1, f.player.inv.count(DAGGER))
        assertEquals(1L, f.total(DAGGER))
        assertEquals(0L, f.total(FalconryScript.COINS))
        assertEquals(1L, gloves())
    }

    @Test
    fun `a full inventory hires nothing and keeps the wielded weapon`() {
        f.player.inv.set(0, InvObj(FalconryScript.COINS, fees.fee))
        f.player.worn.set(Wearpos.RightHand.slot, InvObj(DAGGER, 1))
        f.fill()
        f.call(script, "quickFalcon")
        assertEquals(fees.fee.toLong(), f.total(FalconryScript.COINS))
        assertEquals(28L, f.total(DAGGER))
        assertEquals(0L, gloves())
    }

    companion object {
        private const val DAGGER = "obj.bronze_dagger"

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
