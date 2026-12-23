package org.rsmod.content.areas.misc.fossilisland

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class TarSwampTest {
    @Test
    fun GameTestState.`the pit takes nine mushrooms and cushions one fall`() =
        runInjectedGameTest(TarSwamp::class, null, TarSwamp::class) { swamp ->
            for (level in 0..1) for (tile in listOf(LAUNCH, PIT)) {
                allocZoneCollision(tile.copy(level = level))
            }
            player.teleport(PIT)
            player.clearInv()
            for (slot in 0 until 8) player.inv[slot] = InvObj(MUSHROOM)

            fun fill() {
                player.ifClose()
                advance(ticks = 1)
                with(swamp) { player.withProtectedAccess { fillPit() } }
                advance(ticks = 1)
            }

            fill()
            assertEquals(0, player.vars[BED])
            assertEquals(8, player.inv.count(MUSHROOM))

            for (slot in 8 until 11) player.inv[slot] = InvObj(MUSHROOM)
            fill()
            assertEquals(1, player.vars[BED])
            assertEquals(2, player.inv.count(MUSHROOM))

            player.ifClose()
            player.teleport(LAUNCH)
            advance(ticks = 1)
            val health = player.hitpoints
            with(swamp) { player.withProtectedAccess { jumpOnMushroom() } }
            advance(ticks = 25)
            assertEquals(PIT, player.coords)
            assertEquals(health, player.hitpoints)
            assertEquals(0, player.vars[BED])
            assertTrue(player.inv.count(MUSHROOM) == 2)
        }

    private companion object {
        const val BED = "varbit.fossil_mushroom_bed"
        const val MUSHROOM = "obj.bittercap_mushroom"
        val LAUNCH = CoordGrid(3665, 3808, 0)
        val PIT = CoordGrid(3685, 3756, 0)
    }
}
