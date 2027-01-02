package org.rsmod.content.minigames.sorceressgarden

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.table.SorceressGardenRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class HarvestTest {
    @Test
    fun GameTestState.`a tree gives one fruit and sends players out of the garden`() =
        runHarvestTest {
            fillInv(freeSlots = 1)
            pick(garden.tree.internalName)
            assertEquals(1, player.inv.count(garden.fruit.internalName))
            assertEquals(CENTRAL_GARDEN, player.coords)
            assertEquals(30.0, farmingXp())

            pick(garden.tree.internalName)
            assertEquals(1, player.inv.count(garden.fruit.internalName))
            assertEquals(BESIDE_PLANT, player.coords)
            assertEquals(30.0, farmingXp())
        }

    @Test
    fun GameTestState.`herbs come in pairs unless there is only room for one`() =
        runHarvestTest {
            fillInv(freeSlots = 3)
            for ((picks, freeSlots) in listOf(1, 0).withIndex()) {
                pick(garden.herbs.internalName)
                assertEquals(freeSlots, player.inv.freeSpace())
                assertEquals(CENTRAL_GARDEN, player.coords)
                assertEquals(50.0 * (picks + 1), farmingXp())
            }

            pick(garden.herbs.internalName)
            assertEquals(BESIDE_PLANT, player.coords)
            assertEquals(100.0, farmingXp())
        }

    private lateinit var garden: SorceressGardenRow

    private fun GameTestScope.fillInv(freeSlots: Int) {
        for (slot in freeSlots until player.inv.size) player.inv.set(slot, InvObj("obj.beer_glass"))
    }

    private fun GameTestScope.pick(plant: String) {
        player.placeAt(BESIDE_PLANT)
        player.opLoc1(placeMapLoc(PLANT, plant))
        advance(ticks = 8)
    }

    private fun GameTestScope.farmingXp(): Double = player.statMap.getFineXP("stat.farming") / 10.0

    private fun GameTestState.runHarvestTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(DropTableRegistry::class, LootModule, HarvestScript::class) {
            garden = SorceressGardenRow.all().first { it.level == 1 }
            player.clearAllInvs()
            body()
        }

    private companion object {
        val PLANT = CoordGrid(2891, 5475)
        val BESIDE_PLANT = PLANT.translateZ(-1)
        val CENTRAL_GARDEN = CoordGrid(2911, 5470)
    }
}
