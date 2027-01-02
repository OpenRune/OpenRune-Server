package org.rsmod.content.areas.city.lumbridge

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import net.rsprot.protocol.game.outgoing.varp.VarpSmall
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.player.cinematic.MinimapState
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

private val Player.darkness by intVarBit("varbit.darkness_level")
private val Player.minimapState by intVarBit("varbit.minimap_state")
private val Player.enteredCaves by boolVarBit("varbit.entered_goblin_caves")
private var Player.entranceRoped by boolVarBit("varbit.swamp_caves_roped_entrance")
private var Player.eternalLight by boolVarBit("varbit.my2arm_fire_lumb")

@OptIn(UncheckedType::class)
class SwampCaveDescentTest {
    @Test
    fun GameTestState.`north and east land at their own tiles and candles stack`() =
        runGameTest(LumbridgeSwampLocs::class) {
            val hole = placeRopedHole()
            val rope = placeMapLoc(ROPE, "loc.swamp_cave_climbing_rope")
            player.fillInv()
            player.inv.set(0, item("obj.tinderbox"))
            player.inv.set(1, item("obj.lit_candle"))
            val north = CoordGrid(3169, 3173)
            player.placeAt(north)
            advance()
            player.opLoc1(hole)
            advance()
            assertEquals(north, player.coords)
            assertFalse(player.enteredCaves)
            assertCaveView(0, null)
            advance()
            assertEquals(CoordGrid(3167, 9573), player.coords)
            assertCaveView(2, "interface.darkness_medium")
            assertTrue(player.enteredCaves)
            assertEquals(2, caveVarpWrites())
            assertEquals(1, player.inv.count("obj.lit_candle"))

            player.placeAt(CoordGrid(3168, 9572))
            player.opLoc1(rope)
            advanceUntil({ player.coords == CoordGrid(3168, 3172) }, timeoutTicks = 8)
            assertCaveView(0, null)
            assertTrue(player.enteredCaves)

            player.inv.set(2, item("obj.lit_candle"))
            player.placeAt(CoordGrid(3170, 3172))
            player.opLoc1(hole)
            advanceUntil({ player.coords == CoordGrid(3170, 9572) }, timeoutTicks = 8)
            assertCaveView(1, "interface.darkness_light")
            assertEquals(1, caveVarpWrites())
            assertEquals(2, player.inv.count("obj.lit_candle"))
        }

    @Test
    fun GameTestState.`dark warning can be cancelled before entering in full darkness`() =
        runGameTest(LumbridgeSwampLocs::class) {
            val hole = placeRopedHole()
            val west = CoordGrid(3168, 3172)
            player.placeAt(west)
            player.inv.set(0, item("obj.bullseye_lantern_unlit"))
            player.opLoc1(hole)
            advanceUntil({ player.ui.containsModal(WARNING) }, timeoutTicks = 8)
            player.ifButton(ServerCacheManager.fromComponent("component.cws_warning_13:warn2"))
            advanceUntil({ !player.ui.containsModal(WARNING) }, timeoutTicks = 8)
            assertEquals(west, player.coords)
            assertFalse(player.enteredCaves)
            assertCaveView(0, null)

            player.opLoc1(hole)
            advanceUntil({ player.ui.containsModal(WARNING) }, timeoutTicks = 8)
            player.ifButton(ServerCacheManager.fromComponent("component.cws_warning_13:warn1"))
            advance()
            assertFalse(player.ui.containsModal(WARNING))
            assertEquals(west, player.coords)
            assertFalse(player.enteredCaves)
            assertCaveView(0, null)
            advance()
            assertEquals(CoordGrid(3168, 9572), player.coords)
            assertTrue(player.enteredCaves)
            assertCaveView(3, "interface.darkness_dark")
        }

    @Test
    fun GameTestState.`worn and carried light reach full brightness without an overlay`() =
        runGameTest(LumbridgeSwampLocs::class) {
            val hole = placeRopedHole()
            player.placeAt(CoordGrid(3169, 3171))
            player.worn.set(SHIELD_SLOT, item("obj.wint_torch_offhand"))
            player.inv.set(0, item("obj.tinderbox"))
            player.inv.set(1, item("obj.lit_candle"))
            player.inv.set(2, item("obj.lit_candle"))
            player.opLoc1(hole)
            advanceUntil({ player.coords == CoordGrid(3169, 9571) }, timeoutTicks = 8)
            assertCaveView(0, null)
            assertTrue(player.enteredCaves)
        }

    @Test
    fun GameTestState.`the approach finishes before the direct descent`() =
        runGameTest(LumbridgeSwampLocs::class) {
            val hole = placeRopedHole()
            val north = CoordGrid(3169, 3173)
            player.placeAt(north.translateZ(1))
            player.inv.set(0, item("obj.tinderbox"))
            player.opLoc1(hole)

            advanceUntil({ player.coords == north }, timeoutTicks = 8)
            assertFalse(player.enteredCaves)
            advance(2)
            assertEquals(north, player.coords)
            assertFalse(player.enteredCaves)
            advance()
            assertEquals(CoordGrid(3167, 9573), player.coords)
            assertTrue(player.enteredCaves)
        }

    @Test
    fun GameTestState.`a lit eternal fire removes darkness without an item`() =
        runGameTest(LumbridgeSwampLocs::class) {
            val hole = placeRopedHole()
            player.placeAt(CoordGrid(3168, 3172))
            player.eternalLight = true
            player.inv.set(0, item("obj.tinderbox"))
            player.opLoc1(hole)
            advanceUntil({ player.coords == CoordGrid(3168, 9572) }, timeoutTicks = 8)
            assertCaveView(0, null)
            assertTrue(player.enteredCaves)
        }

    private fun GameTestScope.placeRopedHole() =
        placeMapLoc(HOLE, ENTRANCE).also { player.entranceRoped = true }

    private fun GameTestScope.assertCaveView(darkness: Int, overlay: String?) {
        assertEquals(darkness, player.darkness)
        val minimap = if (darkness == 3) MinimapState.MinimapHidden else MinimapState.Normal
        assertEquals(minimap.varValue, player.minimapState)
        assertEquals(overlay == "interface.darkness_light", player.ui.containsOverlay("interface.darkness_light"))
        assertEquals(overlay == "interface.darkness_medium", player.ui.containsOverlay("interface.darkness_medium"))
        assertEquals(overlay == "interface.darkness_dark", player.ui.containsOverlay("interface.darkness_dark"))
    }

    private fun GameTestScope.caveVarpWrites(): Int =
        client.countOf<VarpSmall> { it.id == "varp.goblin_caves".asRSCM(RSCMType.VARP) }

    private fun item(type: String): InvObj = InvObj(type.asRSCM(RSCMType.OBJ), 1)

    private companion object {
        const val ENTRANCE = "loc.goblin_cave_entrance"
        const val WARNING = "interface.cws_warning_13"
        const val SHIELD_SLOT = 5
        val HOLE = CoordGrid(3169, 3172)
        val ROPE = CoordGrid(3169, 9572)
    }
}
