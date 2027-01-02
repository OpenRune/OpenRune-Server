package org.rsmod.content.skills.thieving.portroberts

import com.google.inject.AbstractModule
import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.game.MapClock
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class PortRobertsTest {
    @Test
    fun GameTestState.`a stall pays every five ticks until the next guard sets off for it`() =
        runPortRobertsTest { clock ->
            val stall = placeMapLoc(STALL, "loc.port_roberts_market_stall_spice")
            val xp = player.statMap.getFineXP(THIEVING)
            advanceUntil({ clock.isSpiceWatched() })
            advanceUntil({ !clock.isSpiceWatched() })

            player.opLoc2(stall)
            advance(ticks = 19)
            assertEquals(4, player.inv.count("obj.spicespot"))
            assertEquals(xp + 4 * SPICE_FINE_XP, player.statMap.getFineXP(THIEVING))

            advance(ticks = 15)
            assertEquals(CELL, player.coords)
            assertEquals(4, player.inv.count("obj.spicespot"))
        }

    @Test
    fun GameTestState.`a full inventory ends the theft without loot or xp`() =
        runPortRobertsTest { clock ->
            val stall = placeMapLoc(STALL, "loc.port_roberts_market_stall_spice")
            for (slot in 0 until SLOT_COUNT) player.inv.set(slot, InvObj("obj.bones", 1))
            val xp = player.statMap.getFineXP(THIEVING)
            advanceUntil({ clock.isSpiceWatched() })
            advanceUntil({ !clock.isSpiceWatched() })

            player.opLoc2(stall)
            advance(ticks = 10)

            assertEquals(SLOT_COUNT, player.inv.count("obj.bones"))
            assertEquals(xp, player.statMap.getFineXP(THIEVING))
        }

    @Test
    fun GameTestState.`the bribe costs 500 coins once and nothing without enough of them`() =
        runPortRobertsTest {
            val guard =
                spawnNpc(GUARD, ServerCacheManager.getNpc("npc.port_roberts_jail_guard_bribe")!!)
            VarPlayerIntMapSetter.set(player, "varbit.port_roberts_in_jail", 1)
            VarPlayerIntMapSetter.set(player, "varbit.port_roberts_jail_quick_escape", 1)
            player.inv.set(0, InvObj(COINS, 499))

            player.opNpc1(guard)
            advance(ticks = 3)
            assertEquals(499, player.inv.count(COINS))
            assertNotEquals(OUTSIDE, player.coords)

            player.inv.set(0, InvObj(COINS, 1200))
            player.opNpc1(guard)
            player.opNpc1(guard)
            advance(ticks = 3)
            assertEquals(700, player.inv.count(COINS))
            assertEquals(OUTSIDE, player.coords)
        }

    private fun MapClock.isSpiceWatched(): Boolean = cycle / 10 % 3 == SPICE_STOP % 3

    private fun GameTestState.runPortRobertsTest(body: GameTestScope.(MapClock) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            DropTableModule,
            PortRobertsMarketScript::class,
            PortRobertsJailScript::class,
        ) {
            player.clearAllInvs()
            player.setBaseLevel(THIEVING, 99)
            player.setCurrentLevel(THIEVING, 99)
            body(it.clock)
        }

    class Deps @Inject constructor(val clock: MapClock, val drops: DropTableRegistry)

    private object DropTableModule : AbstractModule() {
        override fun configure() {
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
        }
    }

    private companion object {
        val STALL = CoordGrid(0, 50, 50, 0, 1)
        val GUARD = CoordGrid(0, 50, 50, 1, 0)
        val CELL = CoordGrid(1884, 3273, 0)
        val OUTSIDE = CoordGrid(1886, 3273, 0)
        const val THIEVING = "stat.thieving"
        const val COINS = "obj.coins"
        const val SPICE_STOP = 8
        const val SPICE_FINE_XP = 1100
        const val SLOT_COUNT = 28
    }
}
