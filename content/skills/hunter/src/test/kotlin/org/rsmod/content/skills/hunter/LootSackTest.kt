package org.rsmod.content.skills.hunter

import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.table.hunter.HunterLootSacksRow
import org.rsmod.game.MapClock
import org.rsmod.game.inv.InvObj
import org.rsmod.map.zone.ZoneKey

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class LootSackTest {
    private val registry = ObjRegistry(ZoneUpdateMap())
    private val f = HunterFixture()
    private val script = HunterLootSackScript(ObjRepository(MapClock(100), registry), mockk(relaxed = true), HunterLootTracker())
    private val sack = HunterLootSacksRow.all().first()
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
