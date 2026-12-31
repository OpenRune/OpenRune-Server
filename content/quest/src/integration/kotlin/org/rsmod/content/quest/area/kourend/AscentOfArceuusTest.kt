package org.rsmod.content.quest.area.kourend

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.area.kourend.ascentofarceuus.DarkAltar
import org.rsmod.content.quest.area.kourend.ascentofarceuus.SoulTrail
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class AscentOfArceuusTest {
    @Test
    fun GameTestState.`the tracks can only be followed in order`() =
        runInjectedGameTest(SoulTrail::class, DeathHooks(), SoulTrail::class) {
            player.setVarBit(STAGE, 9)
            player.setVarBit("varbit.arcquest_hunting_trail_1", 1)

            inspect("loc.arcquest_hunting_plant_op", CoordGrid(1317, 3750))
            assertEquals(0, player.vars["varbit.arcquest_hunting_trail_3"])

            inspect("loc.arcquest_hunting_bush_op", CoordGrid(1335, 3743))
            assertEquals(1, player.vars["varbit.arcquest_hunting_trail_2"])

            inspect("loc.arcquest_hunting_plant_op", CoordGrid(1317, 3750))
            assertEquals(1, player.vars["varbit.arcquest_hunting_trail_3"])
        }

    @Test
    fun GameTestState.`the device is only in the rocks it was hidden in`() =
        runGameTest(DarkAltar::class) {
            for ((location, tile) in listOf(1 to SOUTH_EAST, 2 to NORTH)) {
                player.setVarBit(STAGE, 12)
                player.setVarBit("varbit.arcquest_device_location", location)

                inspect("loc.arcquest_rocks_1_op", if (tile == NORTH) SOUTH_EAST else NORTH)
                assertEquals(12, player.vars[STAGE], "location $location")

                inspect("loc.arcquest_rocks_1_op", tile)
                assertEquals(13, player.vars[STAGE], "location $location")
            }
        }

    private fun GameTestScope.inspect(name: String, tile: CoordGrid) {
        player.ifClose()
        allocZoneCollision(tile)
        player.placeAt(tile.translateX(-1))
        val loc = placeMapLoc(tile, name)
        val type = checkNotNull(ServerCacheManager.getObject(name))
        player.withProtectedAccess { check(eventBus.publish(this, LocEvents.Op1(loc, loc, type))) }
        advance(ticks = 4)
    }

    private class DeathHooks : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDeathKillHook::class.java)
        }
    }

    private companion object {
        const val STAGE = "varbit.arcquest"
        val SOUTH_EAST = CoordGrid(1722, 3881)
        val NORTH = CoordGrid(1713, 3892)
    }
}
