package org.rsmod.content.events.randomevents

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.instances.InstanceAttributes
import org.rsmod.api.net.rsprot.player.restoreSavedLocation
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class RoomEventsTest {
    @Test
    fun GameTestState.`every beekeeper outfit piece arrives exactly once, then coins and flax`() =
        runRoomTest { deps ->
            repeat(OUTFIT.size) { deps.beekeeper.award(player) }

            for (piece in OUTFIT) {
                assertEquals(1, player.inv.count(piece))
            }
            assertEquals(0, player.inv.count("obj.coins"))

            deps.beekeeper.award(player)

            for (piece in OUTFIT) {
                assertEquals(1, player.inv.count(piece))
            }
            assertTrue(player.inv.count("obj.coins") in 30..99)
            assertTrue(player.inv.count("obj.cert_flax") in 1..27)
            assertEquals(OUTFIT.size + 1, player.inv.count(GenieRandomEvent.LAMP))
        }

    @Test
    fun GameTestState.`a piece in the inventory, the bank or worn is not given again`() =
        runRoomTest { deps ->
            player.inv[0] = InvObj(OUTFIT[0], 1)
            player.invMap.getOrPut("inv.bank")[0] = InvObj(OUTFIT[1], 1)
            player.worn[0] = InvObj(OUTFIT[2], 1)

            repeat(2) { deps.beekeeper.award(player) }

            assertEquals(1, player.inv.count(OUTFIT[0]))
            assertEquals(0, player.inv.count(OUTFIT[1]))
            assertEquals(0, player.inv.count(OUTFIT[2]))
            assertEquals(1, player.inv.count(OUTFIT[3]))
            assertEquals(1, player.inv.count(OUTFIT[4]))
            assertEquals(0, player.inv.count("obj.coins"))
        }

    @Test
    fun GameTestState.`a full inventory drops the outfit piece under the player`() =
        runRoomTest { deps ->
            player.fillInv()
            val filled = player.inv.objs.toList()

            deps.beekeeper.award(player)

            assertEquals(filled, player.inv.objs.toList())
            val ids = OUTFIT.map { it.asRSCM(RSCMType.OBJ) }
            assertEquals(1, deps.objs.findAll(player.coords).count { it.type in ids })
        }

    @Test
    fun GameTestState.`leaving a room twice ends it once and puts the player back`() =
        runRoomTest { deps ->
            val room = deps.rooms.enter(player, "test", -1, -1, START.translate(4, 4), 100)

            assertTrue(room != null)
            assertTrue(player.coords != START)
            assertTrue(deps.rooms.leave(player))
            assertFalse(deps.rooms.leave(player))
            assertEquals(START, player.coords)
        }

    @Test
    fun GameTestState.`logging out in a room ends it and sends the next login to the old tile`() =
        runRoomTest { deps ->
            deps.rooms.enter(player, "test", -1, -1, START.translate(4, 4), 100)

            eventBus.publish(SessionStateEvent.Logout(player))

            assertEquals(START.packed, player.attr[InstanceAttributes.LOGIN_EXIT_COORD])
            assertTrue(deps.rooms.room(player) == null)
        }

    @Test
    fun GameTestState.`a save made in a copied or a static room loads on the old tile`() =
        runRoomTest { deps ->
            val beehive = BeekeeperRandomEvent.ARRIVAL
            val copied = deps.rooms.enter(player, "test", SQUARE_X, SQUARE_Z, beehive, 100)
            assertTrue(copied?.region != null)
            assertEquals(START, loadSave(player).coords)
            deps.rooms.leave(player)
            assertEquals(START, loadSave(player).coords)

            val static = deps.rooms.enter(player, "test", -1, -1, START.translate(4, 4), 100)
            assertTrue(static != null && static.region == null)
            assertEquals(START, loadSave(player).coords)
            eventBus.publish(SessionStateEvent.Logout(player))
            assertEquals(START, loadSave(player).coords)
        }

    @Test
    fun GameTestState.`a logout request in a room leaves it and holds the logout`() =
        runRoomTest { deps ->
            deps.rooms.enter(player, "test", -1, -1, START.translate(4, 4), 100)

            val request = SessionStateEvent.LogoutRequest(player)
            eventBus.publish(request)

            assertTrue(request.defer > 0)
            assertTrue(deps.rooms.room(player) == null)
        }

    @Test
    fun GameTestState.`maze reward potential falls one percent per five ticks and scales the amount`() =
        runRoomTest {
            assertEquals(100, MazeRandomEvent.potential(0))
            assertEquals(90, MazeRandomEvent.potential(50))
            assertEquals(0, MazeRandomEvent.potential(500))
            assertEquals(7590, MazeRandomEvent.amount(1, ROOM_MAX_TOTAL_LEVEL, 100))
            assertEquals(4430, MazeRandomEvent.amount(1, 1772, 75))
            assertEquals(27, MazeRandomEvent.amount(162, 1772, 75))
            assertEquals(1, MazeRandomEvent.amount(180, 23, 1))
        }

    /** What a login makes of the coordinates and attributes that are saved for [player] now. */
    private fun GameTestScope.loadSave(player: Player): Player {
        val loaded = Player()
        loaded.coords = player.coords
        loaded.attr.putAllFromPersistence(player.attr.toPersistentMap())
        loaded.restoreSavedLocation(SPAWN)
        assertEquals(null, loaded.attr[InstanceAttributes.LOGIN_EXIT_COORD])
        return loaded
    }

    private fun GameTestState.runRoomTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            null,
            RandomEvents::class,
            BeekeeperRandomEvent::class,
            EventRoomsScript::class,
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
    constructor(
        val beekeeper: BeekeeperRandomEvent,
        val rooms: EventRooms,
        val objs: ObjRepository,
    )

    private companion object {
        val OUTFIT =
            listOf(
                "obj.beekeeper_hat",
                "obj.beekeeper_top",
                "obj.beekeeper_legs",
                "obj.beekeeper_gloves",
                "obj.beekeeper_boots",
            )
        const val SQUARE_X = BeekeeperRandomEvent.SQUARE_X
        const val SQUARE_Z = BeekeeperRandomEvent.SQUARE_Z
        val START = CoordGrid(0, 50, 50, 20, 20)
        val SPAWN = CoordGrid(3222, 3218)
    }
}
