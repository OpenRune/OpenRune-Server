package org.rsmod.content.areas.misc.fossilisland

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class MyceliumPoolTest {
    @Test
    fun GameTestState.`every fossil leaves the pool as a bone or dissolves`() =
        runInjectedGameTest(MyceliumPool::class, null, MyceliumPool::class) { pool ->
            allocZoneCollision(HOPPER)
            allocZoneCollision(HOPPER.translateZ(1))
            player.teleport(HOPPER)
            repeat(20) {
                fill(pool)
                var steps = 0
                while (player.vars[FINISHED] == 0) {
                    player.setVarBit("varbit.fossil_pool_calcite", 10)
                    player.setVarBit("varbit.fossil_pool_pyrophosphite", 10)
                    with(pool) { player.stepPool() }
                    assertTrue(++steps <= 10)
                }
                assertEquals(10, steps)
                advance(ticks = 2)

                player.fillInv()
                run { with(pool) { takeBones() } }
                assertEquals(0, bones(), "taken before the pool was drained")
                run { with(pool) { openGate() } }
                val lost = player.vars[LOST_SMALL] + player.vars[LOST_MEDIUM]
                run { with(pool) { takeBones() } }
                assertEquals(0, bones(), "taken into a full inventory")

                player.clearInv()
                repeat(2) { run { with(pool) { takeBones() } } }
                assertEquals(5 - lost, bones())
                assertEquals(5 - lost, player.inv.occupiedSpace())
                assertEquals(0, player.vars["varp.fossil_pool"] + player.vars["varp.fossil_pool2"])
            }
        }

    @Test
    fun GameTestState.`the pool holds no more than ten of each crystal`() =
        runInjectedGameTest(MyceliumPool::class, null, MyceliumPool::class) { pool ->
            player.clearInv()
            player.inv[0] = InvObj(CALCITE, 15)
            repeat(12) { run { with(pool) { addCalcite() } } }
            assertEquals(5, player.inv.count(CALCITE))
            assertEquals(10, player.vars["varbit.fossil_pool_calcite"])
        }

    private fun GameTestScope.fill(pool: MyceliumPool) {
        player.clearInv()
        for (slot in 0 until 3) player.inv[slot] = InvObj("obj.fossil_small_1")
        for (slot in 3 until 5) player.inv[slot] = InvObj("obj.fossil_medium_unid")
        player.inv[5] = InvObj("obj.fossil_plant_1")
        player.inv[6] = InvObj(CALCITE, 10)
        player.inv[7] = InvObj(PYROPHOSPHITE, 10)
        repeat(3) { run { with(pool) { addFossil { it.size == 0 } } } }
        repeat(3) { run { with(pool) { addFossil { !it.identified } } } }
        run { with(pool) { addFossil { it.size == Fossils.PLANT } } }
        repeat(10) {
            run { with(pool) { addCalcite() } }
            run { with(pool) { addPyrophosphite() } }
        }
        assertEquals(0, player.inv.occupiedSpace())
        assertEquals(3, player.vars["varbit.fossil_pool_small"])
        assertEquals(2, player.vars["varbit.fossil_pool_medium"])
    }

    private fun GameTestScope.bones(): Int =
        player.inv.count("obj.fossil_enriched_bone_small") +
            player.inv.count("obj.fossil_enriched_bone_medium")

    private fun GameTestScope.run(block: suspend ProtectedAccess.() -> Unit) {
        player.ifClose()
        advance(ticks = 1)
        player.withProtectedAccess(block)
        advance(ticks = 1)
    }

    private companion object {
        const val CALCITE = "obj.fossil_calcite"
        const val PYROPHOSPHITE = "obj.fossil_pyrophosphite"
        const val FINISHED = "varbit.fossil_pool_finished"
        const val LOST_SMALL = "varbit.fossil_pool_degraded_small"
        const val LOST_MEDIUM = "varbit.fossil_pool_degraded_medium"
        val HOPPER = CoordGrid(3689, 3880, 0)
    }
}
