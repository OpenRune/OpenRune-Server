package org.rsmod.content.skills.hunter

import dtx.impl.chance.ChanceRollableImpl
import dtx.rs.RSPreRollTable
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.table.hunter.HunterLootSacksRow
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.map.zone.ZoneKey

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class LootSackTest {
    private val registry = ObjRegistry(ZoneUpdateMap())
    private val f = HunterFixture()
    private val script = HunterLootSackScript(ObjRepository(MapClock(100), registry), mockk(relaxed = true), HunterLootTracker())
    private val sack = HunterLootSacksRow.all().first()
    private val master = HunterLootSacksRow.getRow("dbrow.hunter_loot_sack_master")
    private val uniques = HunterLootSackScript.TRADEABLE.map { InvObj(it, 1).id }

    private fun totals(objs: List<Pair<Int, Int>>): Map<Int, Long> =
        objs.groupBy({ it.first }, { it.second.toLong() }).mapValues { it.value.sum() }

    private fun rolled(): List<Pair<Int, Int>> = f.scripts(ADD_DROP_OBJ).map { it[2] as Int to it[3] as Int }

    private fun held() = f.player.inv.filterNotNull().map { it.id to it.count }

    private fun dropped() = registry.findAll(ZoneKey.from(f.player.coords)).map { it.type to it.count }.toList()

    @Test
    fun `one sack opened twice rolls once`() {
        f.player.inv[0] = InvObj(sack.sack.internalName, 1)
        f.call(script, "open", sack)
        val first = rolled()
        f.call(script, "open", sack)
        assertEquals(first, rolled())
        assertEquals(0L, f.total(sack.sack.internalName))
        assertEquals(sack.rolls, first.count { (obj) -> obj !in uniques })
        assertEquals(totals(rolled()), totals(held() + dropped()))
    }

    @Test
    fun `a full inventory drops what does not fit`() {
        f.player.inv[0] = InvObj(sack.sack.internalName, 2)
        f.fill()
        f.call(script, "open", sack)
        assertEquals(1L, f.total(sack.sack.internalName))
        assertEquals(27L, f.total(DAGGER))
        assertEquals(sack.rolls, rolled().count { (obj) -> obj !in uniques })
        assertEquals(totals(rolled()), totals(dropped()))
    }

    @Test
    fun `stack overflow drops the excess`() {
        f.player.inv[0] = InvObj(sack.sack.internalName, SACKS)
        f.player.inv[1] = InvObj(COINS, Int.MAX_VALUE)
        repeat(SACKS) { f.call(script, "open", sack) }
        val coins = InvObj(COINS, 1).id
        val given = totals(rolled())
        assertTrue(given.getValue(coins) > 0)
        assertEquals(given + (coins to given.getValue(coins) + Int.MAX_VALUE), totals(held() + dropped()))
        assertEquals(Int.MAX_VALUE.toLong(), f.total(COINS))
    }

    private fun certain(table: RSPreRollTable<Player, DropRollItem>) =
        RSPreRollTable("certain", table.tableEntries.map { ChanceRollableImpl(100.0, it.rollable) })

    private fun roll(table: RSPreRollTable<Player, DropRollItem>) = f.call(script, "uniques", master, certain(table))

    private fun given(obj: String) = rolled().count { (id) -> id == InvObj(obj, 1).id }

    @Test
    fun `the perfected blueprint comes only after a sack gave the enhanced one`() {
        roll(HunterLootSackDropTables.expertUniques)
        assertEquals(0, given(HunterLootSackScript.PERFECTED))
        roll(HunterLootSackDropTables.uniques)
        assertEquals(1, given(HunterLootSackScript.ENHANCED))
        roll(HunterLootSackDropTables.expertUniques)
        assertEquals(1, given(HunterLootSackScript.PERFECTED))
        assertEquals(totals(rolled()), totals(held() + dropped()))
    }

    @Test
    fun `each torn blueprint comes once at its milestone`() {
        VarPlayerIntMapSetter.set(f.player, HunterRumours.COMPLETED, HunterLootSackScript.PERFECTED_MILESTONE)
        repeat(2) { f.call(script, "milestones", master) }
        assertEquals(1, given(HunterLootSackScript.TORN_ENHANCED_BLUEPRINT))
        assertEquals(1, given(HunterLootSackScript.TORN_PERFECTED_BLUEPRINT))
        roll(HunterLootSackDropTables.expertUniques)
        assertEquals(0, given(HunterLootSackScript.PERFECTED))
    }

    @Test
    fun `a regular blueprint given by a sack leaves out its own torn one alone`() {
        VarPlayerIntMapSetter.set(f.player, HunterRumours.COMPLETED, HunterLootSackScript.PERFECTED_MILESTONE)
        roll(HunterLootSackDropTables.uniques)
        f.call(script, "milestones", master)
        assertEquals(0, given(HunterLootSackScript.TORN_ENHANCED_BLUEPRINT))
        assertEquals(1, given(HunterLootSackScript.TORN_PERFECTED_BLUEPRINT))
    }

    @Test
    fun `no torn blueprint comes after both regular ones`() {
        VarPlayerIntMapSetter.set(f.player, HunterRumours.COMPLETED, HunterLootSackScript.PERFECTED_MILESTONE)
        roll(HunterLootSackDropTables.uniques)
        roll(HunterLootSackDropTables.expertUniques)
        f.call(script, "milestones", master)
        assertEquals(0, given(HunterLootSackScript.TORN_ENHANCED_BLUEPRINT))
        assertEquals(0, given(HunterLootSackScript.TORN_PERFECTED_BLUEPRINT))
    }

    companion object {
        private const val ADD_DROP_OBJ = 7196
        private const val SACKS = 40
        private const val COINS = "obj.coins"
        private const val DAGGER = "obj.bronze_dagger"

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
