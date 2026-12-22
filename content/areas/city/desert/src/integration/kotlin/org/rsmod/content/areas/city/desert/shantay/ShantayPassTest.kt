package org.rsmod.content.areas.city.desert.shantay

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

private var Player.arrested by boolVarBit("varbit.shantay_jail")

@Execution(ExecutionMode.SAME_THREAD)
class ShantayPassTest {
    @Test
    fun GameTestState.`sells a pass only when it can be paid for and carried`() =
        runGameTest(Shantay::class) {
            val shantay =
                spawnNpc(
                    CoordGrid(3304, 3123),
                    checkNotNull(ServerCacheManager.getNpc("npc.shantay")),
                )
            player.placeAt(CoordGrid(3303, 3123))
            fun buy(before: List<InvObj>, after: List<InvObj?>) {
                carry(before)
                player.opNpc4(shantay)
                advance(2)
                assertEquals(after, carried())
                resume("component.chat_left:continue")
                resume("component.objectbox:universe")
                advance()
            }
            val spades = List(27) { InvObj("obj.spade") }
            val pass = InvObj("obj.shantay_pass")
            val poor = listOf(InvObj("obj.coins", 4))
            buy(poor, poor)
            buy(listOf(InvObj("obj.coins", 12)), listOf(InvObj("obj.coins", 7), pass))
            val full = listOf(InvObj("obj.coins", 6)) + spades
            buy(full, full)
            buy(listOf(InvObj("obj.coins", 5)) + spades, listOf(pass) + spades)
        }

    @Test
    fun GameTestState.`the gate takes one pass and stays shut without one`() =
        runGameTest(ShantayGate::class) {
            val gate = placeMapLoc(CoordGrid(3302, 3116), "loc.shantay_pass_henge_doorway")
            val north = CoordGrid(3303, 3117)
            val south = CoordGrid(3303, 3115)
            fun accept() {
                player.opLoc1(gate)
                advanceUntil({ player.ui.containsModal(WARNING) }, timeoutTicks = 8)
                player.ifButton(ServerCacheManager.fromComponent("component.cws_warning_10:warn1"))
                advance(4)
            }
            player.placeAt(north)
            accept()
            assertEquals(north, player.coords)
            resume("component.chat_left:continue")
            advance()

            carry(listOf(InvObj("obj.shantay_pass", 2)))
            accept()
            assertEquals(south, player.coords)
            assertEquals(listOf(InvObj("obj.shantay_pass")), carried())

            player.opLoc1(gate)
            advance(5)
            assertEquals(north, player.coords)
            assertEquals(listOf(InvObj("obj.shantay_pass")), carried())
        }

    @Test
    fun GameTestState.`the fine is five coins and opens the cell`() =
        runGameTest(Shantay::class) {
            val door =
                placeMapLoc(
                    CoordGrid(3297, 3124),
                    "loc.shantay_prisondoor",
                    LocShape.WallStraight,
                    LocAngle.East,
                )
            player.placeAt(CoordGrid(3297, 3124))
            player.arrested = true
            carry(listOf(InvObj("obj.coins", 8)))
            player.opLoc1(door)
            advance(2)
            resume("component.chat_left:continue")
            resume("component.chatmenu:options", 1)
            resume("component.chat_right:continue")
            assertEquals(listOf(InvObj("obj.coins", 8)), carried())
            assertTrue(player.arrested)
            resume("component.chat_left:continue")
            assertEquals(listOf(InvObj("obj.coins", 3)), carried())
            assertFalse(player.arrested)
            resume("component.chat_left:continue")
            advance()

            player.opLoc1(door)
            advance(3)
            assertEquals(CoordGrid(3298, 3124), player.coords)
            assertEquals(listOf(InvObj("obj.coins", 3)), carried())
        }

    private fun GameTestScope.resume(component: String, sub: Int = -1) {
        player.resumeActiveCoroutine(ResumePauseButtonInput(component, sub))
    }

    private fun GameTestScope.carry(objs: List<InvObj?>) {
        player.clearInv()
        objs.forEachIndexed { slot, obj -> player.inv[slot] = obj }
    }

    private fun GameTestScope.carried(): List<InvObj?> =
        player.inv.objs.toList().dropLastWhile { it == null }

    private companion object {
        const val WARNING = "interface.cws_warning_10"
    }
}
