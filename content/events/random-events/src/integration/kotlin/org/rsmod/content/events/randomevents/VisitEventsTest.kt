package org.rsmod.content.events.randomevents

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.instances.InstanceAttributes
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

@Execution(ExecutionMode.SAME_THREAD)
class VisitEventsTest {
    @Test
    fun GameTestState.`every missing outfit piece arrives exactly once`() = runVisitTest { deps ->
        val given = deps.outfits.grant(player, EventOutfits.LEDERHOSEN, PIECES.size)

        assertEquals(PIECES, given)
        for (piece in PIECES) {
            assertEquals(1, player.inv.count(piece))
        }
        assertEquals(0, player.inv.count(LAMP))
    }

    @Test
    fun GameTestState.`a piece in the inventory, the bank or worn is not given again`() =
        runVisitTest { deps ->
            player.inv[0] = InvObj(PIECES[0], 1)
            player.invMap.getOrPut("inv.bank")[0] = InvObj(PIECES[1], 1)
            player.worn[0] = InvObj(PIECES[2], 1)

            val given = deps.outfits.grant(player, EventOutfits.LEDERHOSEN, PIECES.size)

            assertEquals(listOf(LAMP), given)
            assertEquals(1, player.inv.count(PIECES[0]))
            assertEquals(0, player.inv.count(PIECES[1]))
            assertEquals(0, player.inv.count(PIECES[2]))
            assertEquals(1, player.inv.count(LAMP))
        }

    @Test
    fun GameTestState.`a partly owned outfit hands over only the missing pieces`() =
        runVisitTest { deps ->
            player.inv[0] = InvObj(PIECES[0], 1)

            val given = deps.outfits.grant(player, EventOutfits.LEDERHOSEN, 1)

            assertEquals(listOf(PIECES[1]), given)
            assertEquals(1, player.inv.count(PIECES[0]))
            assertEquals(1, player.inv.count(PIECES[1]))
            assertEquals(0, player.inv.count(PIECES[2]))
            assertEquals(0, player.inv.count(LAMP))
        }

    @Test
    fun GameTestState.`a full inventory drops the piece under the player`() = runVisitTest { deps ->
        player.fillInv()
        val filled = player.inv.objs.toList()

        deps.outfits.grant(player, EventOutfits.LEDERHOSEN, 1)

        assertEquals(filled, player.inv.objs.toList())
        val dropped = deps.objs.findAll(player.coords).count { it.type == FIRST_PIECE }
        assertEquals(1, dropped)
    }

    @Test
    fun GameTestState.`logging out in a room ends it and sends the next login to the old tile`() =
        runVisitTest { deps ->
            val room = deps.visits.enter(player, GravediggerRandomEvent.EVENT)

            assertTrue(room != null)
            assertTrue(player.coords != START)

            eventBus.publish(SessionStateEvent.Logout(player))

            assertEquals(START.packed, player.attr[InstanceAttributes.LOGIN_EXIT_COORD])
            assertFalse(deps.visits.inRoom(player))
        }

    @Test
    fun GameTestState.`a logout request in a room brings the player back and holds the logout`() =
        runVisitTest { deps ->
            deps.visits.enter(player, GravediggerRandomEvent.EVENT)

            val request = SessionStateEvent.LogoutRequest(player)
            eventBus.publish(request)

            assertTrue(request.defer > 0)
            assertEquals(START, player.coords)
            assertFalse(deps.visits.inRoom(player))
        }

    private fun GameTestState.runVisitTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            null,
            RandomEvents::class,
            EventVisits::class,
        ) { deps ->
            player.placeAt(START)
            for (x in -1..1) {
                for (z in -1..1) {
                    allocZoneCollision(START.translate(x * 8, z * 8))
                }
            }
            player.clearAllInvs()
            player.observerUUID = 1L
            body(deps)
        }

    class Deps
    @Inject
    constructor(val outfits: EventOutfits, val visits: EventVisits, val objs: ObjRepository)

    private companion object {
        const val LAMP = GenieRandomEvent.LAMP
        val PIECES = listOf("obj.laderhosen_top", "obj.laderhosen_legs", "obj.laderhosen_hat")
        val FIRST_PIECE by lazy { PIECES[0].asRSCM(RSCMType.OBJ) }
        val START = CoordGrid(0, 50, 50, 20, 20)
    }
}
