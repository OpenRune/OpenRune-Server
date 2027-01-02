package org.rsmod.content.minigames.mixology

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class StationInvTransactionTest : MixologyTransactionTestBase() {
    private val aal = checkNotNull(MixologyPotions.unfinishedOfIndex(AAL))
    private val mmm = checkNotNull(MixologyPotions.unfinishedOfIndex(MMM))

    private fun Player.potions(): List<Pair<Int, InvObj>> =
        inv.objs.withIndex().mapNotNull { (slot, obj) -> obj?.let { slot to it } }

    private fun Player.stationObjs(spec: StationSpec): List<InvObj> =
        invMap.getOrPut(spec.inv).objs.filterNotNull()

    private fun Player.countOf(id: Int): Int =
        inv.objs.count { it?.id == id } + MixologyStations.ALL.sumOf { spec ->
            stationObjs(spec).count { it.id == id }
        }

    private fun Player.snapshot(): List<Any?> =
        listOf(
            inv.objs.toList(),
            MixologyStations.ALL.map { stationObjs(it) },
            MixologyStations.ALL.map {
                listOf(mixologyVar(it.potionVarbit), mixologyVar(it.progressVarbit))
            },
        )

    private fun Player.give(slot: Int, obj: InvObj) {
        inv.set(slot, obj)
    }

    @Test
    fun `insert moves the potion with its varobjs into the station inv`() {
        for (spec in MixologyStations.ALL) {
            val player = newPlayer()
            val potion = MixologyPotions.withDigweed(InvObj(aal, 1), true)
            player.give(5, potion)
            val result = player.insertStationPotion(spec)
            assertEquals(StationInsert.Inserted(aal), result)
            assertEquals(null, player.inv[5])
            assertEquals(listOf(potion), player.stationObjs(spec))
            assertTrue(MixologyPotions.hasDigweed(player.stationObjs(spec).single()))
            assertEquals(AAL, player.mixologyVar(spec.potionVarbit))
            assertEquals(0, player.mixologyVar(spec.progressVarbit))
            assertEquals(1, player.countOf(aal.id))
        }
    }

    @Test
    fun `insert by slot takes the used potion and leaves the others`() {
        val spec = MixologyStations.AGITATOR
        val player = newPlayer()
        player.give(2, InvObj(mmm, 1))
        player.give(9, InvObj(aal, 1))
        assertEquals(StationInsert.Inserted(aal), player.insertStationPotion(spec, slot = 9))
        assertEquals(InvObj(mmm, 1), player.inv[2])
        assertEquals(null, player.inv[9])
        assertEquals(AAL, player.mixologyVar(spec.potionVarbit))
    }

    @Test
    fun `nothing unfinished carried inserts nothing`() {
        val spec = MixologyStations.RETORT
        val player = newPlayer()
        player.give(0, InvObj("obj.bronze_dagger", 1))
        val before = player.snapshot()
        assertEquals(StationInsert.NotCarrying, player.insertStationPotion(spec))
        assertEquals(before, player.snapshot())
    }

    @Test
    fun `the potion vanishing between click and insert creates nothing`() {
        val spec = MixologyStations.ALEMBIC
        val player = newPlayer()
        player.give(4, InvObj(aal, 1))
        player.inv.set(4, null)
        val before = player.snapshot()
        assertEquals(StationInsert.NotCarrying, player.insertStationPotion(spec, slot = 4))
        assertEquals(before, player.snapshot())
        assertEquals(0, player.countOf(aal.id))
    }

    @Test
    fun `a different item in the clicked slot is never inserted`() {
        val spec = MixologyStations.ALEMBIC
        val player = newPlayer()
        player.give(4, InvObj("obj.bronze_dagger", 1))
        val before = player.snapshot()
        assertEquals(StationInsert.NotCarrying, player.insertStationPotion(spec, slot = 4))
        assertEquals(before, player.snapshot())
    }

    @Test
    fun `a repeated same-tick start never duplicates or consumes a second potion`() {
        val spec = MixologyStations.RETORT
        val player = newPlayer()
        player.give(0, InvObj(aal, 1))
        player.give(1, InvObj(aal, 1))
        assertEquals(StationInsert.Inserted(aal), player.insertStationPotion(spec))
        val afterFirst = player.snapshot()
        repeat(3) {
            assertEquals(StationInsert.Occupied, player.insertStationPotion(spec))
            assertEquals(afterFirst, player.snapshot())
        }
        assertEquals(2, player.countOf(aal.id))
        assertEquals(1, player.stationObjs(spec).size)
        assertEquals(1, player.potions().size)
    }

    @Test
    fun `finish returns the finished obj with the station modifier and carried digweed`() {
        for (spec in MixologyStations.ALL) {
            val player = newPlayer()
            val potion = MixologyPotions.withDigweed(InvObj(aal, 1), true)
            player.give(0, potion)
            player.insertStationPotion(spec)
            val result = player.finishStationPotion(spec)
            assertEquals(StationFinish.Finished(aal), result)
            val finishedType = checkNotNull(MixologyPotions.finishedOf(aal))
            val finished = player.inv.objs.filterNotNull().single()
            assertEquals(finishedType.id, finished.id)
            assertEquals(spec.modifier, MixologyPotions.modifierOf(finished))
            assertTrue(MixologyPotions.hasDigweed(finished))
            assertTrue(player.stationObjs(spec).isEmpty())
            assertEquals(0, player.mixologyVar(spec.potionVarbit))
            assertEquals(0, player.mixologyVar(spec.progressVarbit))
            assertEquals(0, player.countOf(aal.id))
        }
    }

    @Test
    fun `finish without digweed leaves the digweed bit clear`() {
        val spec = MixologyStations.AGITATOR
        val player = newPlayer()
        player.give(0, InvObj(mmm, 1))
        player.insertStationPotion(spec)
        player.finishStationPotion(spec)
        val finished = player.inv.objs.filterNotNull().single()
        assertFalse(MixologyPotions.hasDigweed(finished))
        assertEquals(MixologyPotions.MODIFIER_HOMOGENOUS, MixologyPotions.modifierOf(finished))
    }

    @Test
    fun `finishing with a full inventory keeps the potion in the station`() {
        val spec = MixologyStations.RETORT
        val player = newPlayer()
        player.give(0, MixologyPotions.withDigweed(InvObj(aal, 1), true))
        player.insertStationPotion(spec)
        player.setMixologyVar(spec.progressVarbit, 12)
        player.fillWith("obj.bronze_dagger")
        val before = player.snapshot()
        repeat(2) {
            assertTrue(player.finishStationPotion(spec) is StationFinish.NoSpace)
            assertEquals(before, player.snapshot())
        }
        assertEquals(1, player.countOf(aal.id))
        assertEquals(AAL, player.mixologyVar(spec.potionVarbit))
        assertEquals(12, player.mixologyVar(spec.progressVarbit))
        player.inv.set(3, null)
        assertTrue(player.finishStationPotion(spec) is StationFinish.Finished)
        assertTrue(MixologyPotions.hasDigweed(player.inv[3]))
        assertEquals(0, player.countOf(aal.id))
    }

    @Test
    fun `a repeated finish gives one finished potion and nothing more`() {
        val spec = MixologyStations.ALEMBIC
        val player = newPlayer()
        player.give(0, InvObj(aal, 1))
        player.insertStationPotion(spec)
        assertTrue(player.finishStationPotion(spec) is StationFinish.Finished)
        val after = player.snapshot()
        repeat(2) {
            assertEquals(StationFinish.NothingStored, player.finishStationPotion(spec))
            assertEquals(after, player.snapshot())
        }
        assertEquals(1, player.inv.objs.filterNotNull().size)
    }

    @Test
    fun `each station holds its own potion and clears only its own varbits`() {
        val player = newPlayer()
        player.give(0, InvObj(aal, 1))
        player.give(1, InvObj(mmm, 1))
        player.insertStationPotion(MixologyStations.RETORT)
        player.insertStationPotion(MixologyStations.ALEMBIC)
        assertEquals(AAL, player.mixologyVar(MixologyStations.RETORT.potionVarbit))
        assertEquals(MMM, player.mixologyVar(MixologyStations.ALEMBIC.potionVarbit))
        player.finishStationPotion(MixologyStations.RETORT)
        assertEquals(0, player.mixologyVar(MixologyStations.RETORT.potionVarbit))
        assertEquals(MMM, player.mixologyVar(MixologyStations.ALEMBIC.potionVarbit))
        assertEquals(1, player.stationObjs(MixologyStations.ALEMBIC).size)
    }

    private companion object {
        const val AAL = 6
        const val MMM = 1
    }
}
