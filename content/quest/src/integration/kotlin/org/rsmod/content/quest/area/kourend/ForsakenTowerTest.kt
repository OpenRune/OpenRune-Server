package org.rsmod.content.quest.area.kourend

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.area.kourend.forsakentower.EnergyPylons
import org.rsmod.content.quest.area.kourend.forsakentower.PowerGrid
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class ForsakenTowerTest {
    @Test
    fun GameTestState.`the disks move one at a time and never onto a smaller one`() =
        runGameTest(EnergyPylons::class) {
            player.setVarBit(STAGE, 7)
            EnergyPylons.setUp(player)

            move(WEST, EAST)
            assertEquals(listOf(14, 0, 1), pylons())

            rebalance(WEST)
            rebalance(EAST)
            assertEquals(listOf(12, 0, 1), pylons())
            assertEquals(1, player.inv.count("obj.lovaquest_disk_2"))

            rebalance(MIDDLE)
            assertEquals(listOf(12, 2, 1), pylons())
        }

    @Test
    fun GameTestState.`all disks on the middle pylon restore the altar once`() =
        runGameTest(EnergyPylons::class) {
            player.setVarBit(STAGE, 7)
            EnergyPylons.setUp(player)

            solve(disks = 4, from = WEST, to = MIDDLE, spare = EAST)
            assertEquals(2, player.vars["varbit.lovaquest_altar"])
            assertEquals(8, player.vars[STAGE])

            rebalance(MIDDLE)
            assertEquals(8, player.vars[STAGE])
            assertEquals(listOf(16, 16, 16), pylons())
        }

    @Test
    fun GameTestState.`the power grid is aligned by its pattern and straight wires fit both ways`() =
        runGameTest(PowerGrid::class) {
            player.setVarBit(STAGE, 4)
            player.setVarBit("varbit.lovaquest_electricity", 3)
            for ((row, turns) in GRID.withIndex()) {
                for ((column, turn) in turns.withIndex()) {
                    val tile = "varbit.lovaquest_power_grid_${'a' + row}${column + 1}"
                    player.setVarBit(tile, turn.digitToInt())
                }
            }
            player.setVarBit("varbit.lovaquest_power_grid_a1", 2)

            rotateFirstTile()
            assertEquals(3, player.vars["varbit.lovaquest_electricity"])

            rotateFirstTile()
            assertEquals(4, player.vars["varbit.lovaquest_electricity"])
            assertEquals(5, player.vars[STAGE])
        }

    private fun GameTestScope.rotateFirstTile() {
        val grid =
            ServerCacheManager.fromComponent(
                "component.lovaquest_electricity:grid".asRSCM(RSCMType.COMPONENT)
            )
        player.withProtectedAccess {
            check(eventBus.publish(this, IfModalButton(grid, comsub = 0, obj = null, IfButtonOp.Op1)))
        }
        advance(ticks = 1)
    }

    private fun GameTestScope.solve(disks: Int, from: CoordGrid, to: CoordGrid, spare: CoordGrid) {
        if (disks == 0) return
        solve(disks - 1, from, to = spare, spare = to)
        move(from, to)
        solve(disks - 1, from = spare, to, spare = from)
    }

    private fun GameTestScope.move(from: CoordGrid, to: CoordGrid) {
        rebalance(from)
        rebalance(to)
    }

    private fun GameTestScope.rebalance(pylon: CoordGrid) {
        player.ifClose()
        allocZoneCollision(pylon)
        player.placeAt(pylon.translateZ(-1))
        val loc = placeMapLoc(pylon, PYLON)
        val type = checkNotNull(ServerCacheManager.getObject(PYLON))
        player.withProtectedAccess { check(eventBus.publish(this, LocEvents.Op1(loc, loc, type))) }
        advance(ticks = 2)
    }

    private fun GameTestScope.pylons(): List<Int> =
        (1..3).map { player.vars["varbit.lovaquest_pylon_$it"] }

    private companion object {
        const val STAGE = "varbit.lovaquest"
        val GRID = listOf("001021", "302301", "030331", "122022", "232001", "320012")
        const val PYLON = "loc.lovaquest_pylon_4321"
        val WEST = CoordGrid(1380, 3824, 2)
        val MIDDLE = CoordGrid(1382, 3824, 2)
        val EAST = CoordGrid(1384, 3824, 2)
    }
}
