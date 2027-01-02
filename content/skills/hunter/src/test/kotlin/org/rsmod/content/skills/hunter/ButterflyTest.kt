package org.rsmod.content.skills.hunter

import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.player.ironman.setGamemode
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.player.PlayerRepository
import org.rsmod.api.table.hunter.HunterButterfliesRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ButterflyTest {
    private val f = HunterFixture(random = mockk { every { of(any<Int>()) } returns 0 })
    private val script =
        ButterflyScript(
            mockk(relaxed = true),
            mockk(relaxed = true),
            WorldQueueList(),
            mockk(relaxed = true),
            mockk(relaxed = true),
            HunterLootTracker(),
        )
    private val row = HunterButterfliesRow.getRow("dbrow.hunter_butterfly_ruby_harvest")
    private val jar = row.jar.internalName
    private val meat = row.mixMeats.first().internalName
    private val mix = row.mixTwoDose.internalName

    private fun levels() {
        for (stat in listOf("stat.hunter", "stat.herblore")) {
            f.player.statMap.setBaseLevel(stat, 99)
            f.player.statMap.setCurrentLevel(stat, 99)
        }
    }

    @Test
    fun `one empty jar in a full pack holds one butterfly however often it is caught`() {
        levels()
        val npc =
            mockk<Npc>(relaxed = true) {
                every { isSlotAssigned } returns true
                every { isVisible } returns true
                every { isNotDelayed } returns true
            }
        f.player.inv.set(0, InvObj(ButterflyScript.BUTTERFLY_JAR, 1))
        f.fill()
        repeat(50) {
            f.player.actionDelay = 0
            f.call(script, "catch", npc, row)
        }
        assertEquals(1L, f.total(jar))
        assertEquals(0L, f.total(ButterflyScript.BUTTERFLY_JAR))
    }

    @Test
    fun `a jar released twice gives one empty jar`() {
        levels()
        f.player.inv.set(0, InvObj(jar, 1))
        f.run(script, "release", row)
        f.run(script, "release", row)
        assertEquals(0L, f.total(jar))
        assertEquals(1L, f.total(ButterflyScript.BUTTERFLY_JAR))
    }

    @Test
    fun `one jar and one meat make one mix, mixed twice`() {
        levels()
        f.player.inv.set(0, InvObj(ButterflyScript.PESTLE, 1))
        f.player.inv.set(1, InvObj(jar, 1))
        f.player.inv.set(2, InvObj(meat, 1))
        f.run(script, "mix", row, meat)
        f.run(script, "mix", row, meat)
        assertEquals(1L, f.total(mix))
        assertEquals(0L, f.total(jar) + f.total(meat))
    }

    @Test
    fun `a full pack mixes into the freed slot`() {
        levels()
        f.player.inv.set(0, InvObj(ButterflyScript.PESTLE, 1))
        f.player.inv.set(1, InvObj(jar, 1))
        f.player.inv.set(2, InvObj(meat, 1))
        f.fill()
        f.run(script, "mix", row, meat)
        assertEquals(1L, f.total(mix))
        assertEquals(0L, f.total(jar) + f.total(meat))
        assertEquals(1L, f.total(ButterflyScript.PESTLE))
    }

    @Test
    fun `meat removed during the mix leaves the jar`() {
        levels()
        f.player.inv.set(0, InvObj(ButterflyScript.PESTLE, 1))
        f.player.inv.set(1, InvObj(jar, 1))
        f.player.inv.set(2, InvObj(meat, 1))
        f.call(script, "mix", row, meat)
        f.player.inv.set(2, null)
        f.finish()
        assertEquals(0L, f.total(mix))
        assertEquals(1L, f.total(jar))
    }

    @Test
    fun `a two-dose mix drunk too soon keeps its dose and gives one vial`() {
        levels()
        f.player.inv.set(0, InvObj(mix, 1))
        f.call(script, "drink", row, mix, row.mixOneDose.internalName)
        f.player.currentMapClock += ButterflyScript.DRINK_TICKS - 1
        f.call(script, "drink", row, row.mixOneDose.internalName, null)
        assertEquals(1L, f.total(row.mixOneDose.internalName))
        repeat(2) {
            f.player.currentMapClock += ButterflyScript.DRINK_TICKS
            f.call(script, "drink", row, row.mixOneDose.internalName, null)
        }
        assertEquals(0L, f.total(mix) + f.total(row.mixOneDose.internalName))
        assertEquals(1L, f.total(ButterflyScript.EMPTY_VIAL))
    }

    @Test
    fun `a jar used on an ironman stays filled and no ironman takes a shared effect`() {
        val target = HunterFixture().player
        val bystander = HunterFixture().player
        val nearby = f.field<PlayerRepository>(script, "playerRepo")
        every { nearby.findAll(any(), any()) } answers { sequenceOf(f.player, target, bystander) }
        val areas = f.field<AreaChecker>(script, "areas")
        every { areas.inArea("area.multiway", any()) } returns true
        val boost = HunterButterfliesRow.getRow("dbrow.hunter_butterfly_black_warlock")
        val stat = boost.effectStat.internalName
        for (receiver in listOf(target, bystander)) {
            receiver.statMap.setBaseLevel(stat, 50)
            receiver.statMap.setCurrentLevel(stat, 50)
            VarPlayerIntMapSetter.set(receiver, ButterflyScript.ACCEPT_AID, 1)
        }
        for (mode in PlayerGamemode.IRONMAN..PlayerGamemode.UNRANKED_GROUP_IRONMAN) {
            target.setGamemode(mode)
            bystander.setGamemode(mode)
            f.player.inv.set(0, InvObj(boost.jar.internalName, 1))
            f.run(script, "share", target, boost)
            assertEquals(1L, f.total(boost.jar.internalName))
            assertEquals(0L, f.total(ButterflyScript.BUTTERFLY_JAR))
            f.player.inv.set(1, InvObj(boost.mixOneDose.internalName, 1))
            f.player.currentMapClock += ButterflyScript.DRINK_TICKS
            f.run(script, "drink", boost, boost.mixOneDose.internalName, null)
            assertEquals(50, target.stat(stat))
            assertEquals(50, bystander.stat(stat))
        }
        target.setGamemode(PlayerGamemode.NORMAL)
        f.run(script, "share", target, boost)
        assertEquals(0L, f.total(boost.jar.internalName))
        assertEquals(1L, f.total(ButterflyScript.BUTTERFLY_JAR))
        assertEquals(61, target.stat(stat))
        assertEquals(50, bystander.stat(stat))
    }

    @Test
    fun `a snowy knight released or shared too soon keeps its jar`() {
        val knight = HunterButterfliesRow.getRow("dbrow.hunter_butterfly_snowy_knight")
        val full = knight.jar.internalName
        val target = HunterFixture().player
        VarPlayerIntMapSetter.set(target, ButterflyScript.ACCEPT_AID, 1)
        val nearby = f.field<PlayerRepository>(script, "playerRepo")
        every { nearby.findAll(any(), any()) } answers { emptySequence() }
        val areas = f.field<AreaChecker>(script, "areas")
        every { areas.inArea("area.multiway", any()) } returns true
        for (slot in 0 until 3) f.player.inv.set(slot, InvObj(full, 1))
        f.call(script, "release", knight)
        f.player.currentMapClock += knight.potionDelay - 1
        f.call(script, "release", knight)
        f.call(script, "share", target, knight)
        assertEquals(2L, f.total(full))
        assertEquals(1L, f.total(ButterflyScript.BUTTERFLY_JAR))
        f.player.currentMapClock++
        f.call(script, "share", target, knight)
        f.call(script, "release", knight)
        assertEquals(1L, f.total(full))
        assertEquals(2L, f.total(ButterflyScript.BUTTERFLY_JAR))
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
