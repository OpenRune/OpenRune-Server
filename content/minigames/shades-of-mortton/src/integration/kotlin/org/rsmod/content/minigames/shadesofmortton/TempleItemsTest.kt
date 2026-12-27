package org.rsmod.content.minigames.shadesofmortton

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class TempleItemsTest {
    @Test
    fun GameTestState.`repairs use up whole sets of materials and stop when they run out`() =
        runInjectedGameTest(Deps::class, TempleModule(), TempleWalls::class) { deps ->
            player.setBaseLevel("stat.crafting", 99)
            player.setCurrentLevel("stat.crafting", 99)
            player.placeAt(CoordGrid(3505, 3313))
            val wall = placeMapLoc(CoordGrid(3505, 3314), "loc.templewall_10")
            carry("obj.hammer", "obj.timberbeam", "obj.woodplank", "obj.limestonebrick")
            player.inv[4] = InvObj("obj.swamppaste", 7)

            player.opLoc1(wall)
            advance(120)
            assertEquals(0, player.inv.count("obj.timberbeam"))
            assertEquals(0, player.inv.count("obj.limestonebrick"))
            assertEquals(1, player.inv.count("obj.woodplank"))
            assertEquals(2, player.inv.count("obj.swamppaste"))
            val spent = 800 - player.templeResources
            assertTrue(spent in 7..800)
            assertEquals(maxOf(0, spent * 10 - 280) / 280, deps.temple.sanctity(player))
        }

    @Test
    fun GameTestState.`the flame changes each vial once and only for enough sanctity`() =
        runInjectedGameTest(Deps::class, TempleModule(), FireAltar::class) { deps ->
            player.placeAt(ALTAR.translateZ(-1))
            val altar = placeMapLoc(ALTAR, "loc.templefire_altar")
            carry("obj.oliveoil4", "obj.oliveoil4", "obj.oliveoil3", "obj.mort_serum2")
            player.opLoc1(altar)
            advance(6)
            assertEquals(2, player.inv.count("obj.oliveoil4"))
            assertEquals(1, player.inv.count("obj.oliveoil3"))
            assertEquals(1, player.inv.count("obj.mort_serum2"))

            player.ifClose()
            deps.temple.addSanctity(player, 15 * FlamtaerTemple.PERCENT)
            player.opLoc1(altar)
            advance(20)
            assertEquals(2, player.inv.count("obj.sacred_oil4"))
            assertEquals(0, player.inv.count("obj.oliveoil4"))
            assertEquals(1, player.inv.count("obj.oliveoil3"))
            assertEquals(1, player.inv.count("obj.mort_serum2"))
            assertEquals(7, deps.temple.sanctity(player))
        }

    private fun GameTestScope.carry(vararg objs: String) {
        player.clearInv()
        objs.forEachIndexed { slot, obj -> player.inv[slot] = InvObj(obj) }
    }

    class Deps @Inject constructor(val temple: FlamtaerTemple)

    private class TempleModule : AbstractModule() {
        override fun configure() {
            bind(FlamtaerTemple::class.java).`in`(Scopes.SINGLETON)
            bind(ShadeForms::class.java).`in`(Scopes.SINGLETON)
        }
    }

    private companion object {
        val ALTAR = CoordGrid(3506, 3316)
    }
}
