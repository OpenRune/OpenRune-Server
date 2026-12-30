package org.rsmod.api.player.protect

import dev.openrune.definition.EntityOpsBuilder
import dev.openrune.types.ObjectServerType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.factory.TestCacheTypes
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ProtectedAccessPlayerMoveWithMinDelayTest {
    @Test
    fun GameTestState.`pick grain from neighbouring coord`() =
        runGameTest(WheatTestScript::class) {
            val loc = placeMapLoc(CoordGrid(0, 49, 51, 25, 28), wheat)
            val start = loc.coords.translateX(1)
            player.placeAt(start)
            player.enableRun()
            player.opLoc2(loc)
            player.clearInv()

            advance(ticks = 1)
            assertFalse("obj.grain" in player.inv)
            assertEquals(start, player.coords)

            advance(ticks = 1)
            assertTrue("obj.grain" in player.inv)
            assertEquals(loc.coords, player.coords)
        }

    @Test
    fun GameTestState.`pick grain from diagonal coord`() =
        runGameTest(WheatTestScript::class) {
            val loc = placeMapLoc(CoordGrid(0, 49, 51, 26, 29), wheat)
            val start = loc.coords.translate(-1, -1)
            player.placeAt(start)
            player.enableRun()
            player.opLoc2(loc)
            player.clearInv()

            advance(ticks = 1)
            assertFalse("obj.grain" in player.inv)
            assertEquals(start.translateX(1), player.coords)

            advance(ticks = 1)
            assertFalse("obj.grain" in player.inv)
            assertEquals(start.translateX(1), player.coords)

            advance(ticks = 1)
            assertFalse("obj.grain" in player.inv)
            assertEquals(loc.coords, player.coords)

            advance(ticks = 1)
            assertTrue("obj.grain" in player.inv)
            assertEquals(loc.coords, player.coords)
        }

    @Test
    fun GameTestState.`pick grain on same coord with full inv`() =
        runGameTest(WheatTestScript::class) {
            val loc = placeMapLoc(CoordGrid(0, 49, 51, 25, 28), wheat)
            player.placeAt(loc.coords)
            player.enableRun()
            player.opLoc2(loc)
            player.fillInv()

            advance(ticks = 1)
            assertMessageSent("You can't carry any more grain.")
            assertFalse("obj.grain" in player.inv)
            assertEquals(loc.coords, player.coords)
        }

    @Test
    fun GameTestState.`pick grain from neighbouring coord with full inv`() =
        runGameTest(WheatTestScript::class) {
            val loc = placeMapLoc(CoordGrid(0, 49, 51, 25, 28), wheat)
            player.placeAt(loc.coords.translateX(1))
            player.enableRun()
            player.opLoc2(loc)
            player.fillInv()

            advance(ticks = 1)
            assertMessageSent("You can't carry any more grain.")
            assertFalse("obj.grain" in player.inv)
            assertNotEquals(loc.coords, player.coords)

            advance(ticks = 1)
            assertEquals(loc.coords, player.coords)
        }

    private class WheatTestScript
    @Inject
    constructor(private val locRepo: LocRepository, private val objRepo: ObjRepository) :
        PluginScript() {
        override fun ScriptContext.startup() {
            onOpLoc2(wheat) { pickCrop(it.loc) }
        }

        private suspend fun ProtectedAccess.pickCrop(loc: BoundLocInfo) {
            arriveDelay()

            if (inv.isFull()) {
                playerWalk(loc.coords)
                mes("You can't carry any more grain.")
                return
            }

            anim("seq.human_pickupfloor")
            playerWalkWithMinDelay(loc.coords)

            locRepo.del(loc, 20)

            mes("You pick some grain.")
            soundSynth("synth.pick")
            invAddOrDrop(objRepo, "obj.grain")
        }
    }

    private companion object {
        private val wheat =
            ObjectServerType(
                id = TestCacheTypes.objects.nextId(),
                name = "Wheat",
                actions = EntityOpsBuilder().op(1, "Pick").build(),
                blockWalk = 0,
                blockRange = false,
            )
    }
}
