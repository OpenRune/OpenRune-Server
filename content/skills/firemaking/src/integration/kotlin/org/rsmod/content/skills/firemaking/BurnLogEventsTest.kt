package org.rsmod.content.skills.firemaking

import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.ObjEvents
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.obj.isSuccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.LocShape
import org.rsmod.game.obj.Obj
import org.rsmod.map.CoordGrid

/* Obj transaction system is not thread-safe. */
@Execution(ExecutionMode.SAME_THREAD)
class BurnLogEventsTest {
    @Test
    fun GameTestState.`missing selected log does not burn its twin or award experience`() =
        runInjectedGameTest(Deps::class, null, BurnLogEvents::class) { (objs, locs) ->
            val tile = CoordGrid(0, 50, 50, 10, 10)
            player.placeAt(tile)
            player.setCurrentLevel("stat.firemaking", 50)
            player.inv[0] = InvObj("obj.tinderbox", 1)
            val xpBefore = player.statMap.getFineXP("stat.firemaking")
            val selected = Obj.fromServer(mapClock, tile, "obj.logs", 1)
            val twin = Obj.fromServer(mapClock, tile, "obj.logs", 1)
            check(objs.add(selected).isSuccess())
            check(objs.add(twin).isSuccess())

            player.withProtectedAccess { check(publish(ObjEvents.Op4(selected))) }
            check(objs.del(selected).isSuccess())
            advance(ticks = 5)

            assertNull(locs.findExact(tile, LocShape.CentrepieceStraight))
            assertEquals(xpBefore, player.statMap.getFineXP("stat.firemaking"))
            assertEquals(listOf(twin), objs.findAll(tile).toList())

            player.withProtectedAccess { check(publish(ObjEvents.Op4(twin))) }
            advance(ticks = 5)

            assertNotNull(locs.findExact(tile, LocShape.CentrepieceStraight))
            assertTrue(player.statMap.getFineXP("stat.firemaking") > xpBefore)
            assertTrue(objs.findAll(tile).none())
        }

    data class Deps @Inject constructor(val objs: ObjRegistry, val locs: LocRepository)
}
