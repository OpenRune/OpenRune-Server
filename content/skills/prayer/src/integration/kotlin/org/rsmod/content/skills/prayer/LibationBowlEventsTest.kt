package org.rsmod.content.skills.prayer

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.skills.prayer.blessed.LibationBowlEvents
import org.rsmod.game.inv.InvObj
import org.rsmod.game.stat.PlayerSkillXPTable
import org.rsmod.game.stat.PlayerStatMap
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class LibationBowlEventsTest {
    @Test
    fun GameTestState.`two Prayer points pay for one batch of 100 shards`() =
        runGameTest(LibationBowlEvents::class) {
            val prayer = "stat.prayer"
            val shards = "obj.blessed_bone_shard"
            val charges = "varbit.varlamore_prayer_winequant"
            val before = PlayerSkillXPTable.getFineXPFromLevel(30)
            player.statMap.setFineXP(prayer, before)
            player.setBaseLevel(prayer, 30)
            player.setCurrentLevel(prayer, 2)
            player.setVarBit(charges, 400)
            player.clearInv()
            player.inv.set(0, InvObj(shards, 120))
            val bowl = placeMapLoc(CoordGrid(0, 50, 50, 34, 31), "loc.varlamore_libation_bowl_full")
            player.teleport(bowl.coords.translateX(-1))

            player.opLoc1(bowl)
            advanceUntil({ player.statMap.getFineXP(prayer) != before }, timeoutTicks = 10)
            player.opLoc1(bowl)
            advance(ticks = 10)

            assertEquals(20, player.inv.count(shards))
            assertEquals(300, player.vars[charges])
            assertEquals(0, player.statMap.getCurrentLevel(prayer).toInt())
            assertEquals(PlayerStatMap.toFineXP(500.0).toInt(), player.statMap.getFineXP(prayer) - before)
        }

    @ParameterizedTest(name = "{0} shards and {1} Prayer points")
    @CsvSource(
        "100, 4, 0, 2, 100, 1, 500",
        "110, 2, 10, 0, 0, 1, 500",
        "110, 4, 0, 0, 400, 0, 550",
    )
    fun `sacrifice refills only when another batch can run`(
        startingShards: Int,
        startingPrayer: Int,
        remainingShards: Int,
        remainingPrayer: Int,
        remainingCharges: Int,
        remainingJugs: Int,
        gainedXp: Double,
        state: GameTestState,
    ) =
        state.runGameTest(LibationBowlEvents::class) {
            val prayer = "stat.prayer"
            val shards = "obj.blessed_bone_shard"
            val wine = "obj.jug_wine_blessed"
            val charges = "varbit.varlamore_prayer_winequant"
            val before = PlayerSkillXPTable.getFineXPFromLevel(30)
            player.statMap.setFineXP(prayer, before)
            player.setBaseLevel(prayer, 30)
            player.setCurrentLevel(prayer, startingPrayer)
            player.setVarBit(charges, 100)
            player.clearInv()
            player.inv.set(0, InvObj(shards, startingShards))
            player.inv.set(1, InvObj(wine))
            val bowl = placeMapLoc(CoordGrid(0, 50, 50, 34, 31), "loc.varlamore_libation_bowl_full")
            player.teleport(bowl.coords.translateX(-1))

            val expectedFineXp = before + PlayerStatMap.toFineXP(gainedXp).toInt()
            player.opLoc1(bowl)
            advanceUntil({ player.statMap.getFineXP(prayer) >= expectedFineXp }, timeoutTicks = 20)
            advance(ticks = 10)

            assertEquals(remainingShards, player.inv.count(shards))
            assertEquals(remainingJugs, player.inv.count(wine))
            assertEquals(remainingCharges, player.vars[charges])
            assertEquals(remainingPrayer, player.statMap.getCurrentLevel(prayer).toInt())
            assertEquals(expectedFineXp, player.statMap.getFineXP(prayer))
        }
}
