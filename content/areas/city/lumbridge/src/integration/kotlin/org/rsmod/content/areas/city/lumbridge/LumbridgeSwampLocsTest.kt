package org.rsmod.content.areas.city.lumbridge

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.player.interact.LocUInteractions
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

private val Player.entranceRoped by boolVarBit("varbit.swamp_caves_roped_entrance")

@OptIn(UncheckedType::class)
class LumbridgeSwampLocsTest {
    @Test
    fun GameTestState.`attach one selected rope from a full pack then climb without rope`() =
        runInjectedGameTest(LocUInteractions::class, null, LumbridgeSwampLocs::class) { uses ->
            val hole = placeMapLoc(HOLE, "loc.goblin_cave_entrance")
            player.placeAt(ABOVE)
            player.fillInv()
            player.inv.set(0, item("obj.tinderbox"))
            player.inv.set(1, item("obj.lit_candle"))
            player.opLoc1(hole)
            advance(4)
            assertEquals(ABOVE, player.coords)
            assertFalse(player.entranceRoped)

            player.inv.set(2, item(ROPE))
            player.inv.set(3, item(ROPE))
            player.opLoc1(hole)
            advance(4)
            assertEquals(ABOVE, player.coords)
            assertFalse(player.entranceRoped)
            assertEquals(2, player.inv.count(ROPE))

            useRope(uses, hole, slot = 3)
            advance(4)
            assertTrue(player.entranceRoped)
            assertEquals(ABOVE, player.coords)
            assertEquals(item(ROPE), player.inv[2])
            assertNull(player.inv[3])
            assertEquals(24, player.inv.count("obj.beer"))

            player.ifClose()
            useRope(uses, hole, slot = 2)
            advance(4)
            assertEquals(1, player.inv.count(ROPE))
            player.inv.set(2, null)

            repeat(2) {
                player.placeAt(ABOVE)
                player.opLoc1(hole)
                advanceUntil({ player.coords == BELOW }, timeoutTicks = 8)
                assertTrue(player.entranceRoped)
                assertEquals(0, player.inv.count(ROPE))
            }
        }

    @Test
    fun GameTestState.`a rope removed during the arrival delay cannot tie the entrance`() =
        runInjectedGameTest(LocUInteractions::class, null, LumbridgeSwampLocs::class) { uses ->
            val hole = placeMapLoc(HOLE, "loc.goblin_cave_entrance")
            player.placeAt(ABOVE)
            player.inv.set(2, item(ROPE))
            player.inv.set(3, item(ROPE))
            player.lastMovement = player.processedMapClock - 1

            useRope(uses, hole, slot = 3)
            assertEquals(2, player.inv.count(ROPE))
            player.inv.set(3, null)
            advance(4)

            assertFalse(player.entranceRoped)
            assertEquals(1, player.inv.count(ROPE))
            assertEquals(ABOVE, player.coords)
        }

    private fun GameTestScope.useRope(uses: LocUInteractions, hole: BoundLocInfo, slot: Int) {
        val locType = checkNotNull(ServerCacheManager.getObject(hole.id))
        val ropeType = checkNotNull(ServerCacheManager.getItem(ROPE.asRSCM(RSCMType.OBJ)))
        player.withProtectedAccess { uses.interactOp(this, hole, hole, locType, ropeType, inv, slot) }
    }

    private fun item(type: String): InvObj = InvObj(type.asRSCM(RSCMType.OBJ), 1)

    private companion object {
        const val ROPE = "obj.rope"
        val HOLE = CoordGrid(3169, 3172, 0)
        val ABOVE = CoordGrid(3169, 3173, 0)
        val BELOW = CoordGrid(3167, 9573, 0)
    }
}
