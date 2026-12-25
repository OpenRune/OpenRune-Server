@file:OptIn(dev.openrune.types.util.UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.isLogoutBlocked
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.worldentity.WorldEntity
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class SailingScriptTest {
    @Test
    fun GameTestState.`a raft is boarded, sailed from the helm and left at the gangplank`() =
        runSailingTest { boats ->
            val gangplank = placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim")
            player.opLoc1(gangplank)
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)

            val boat = checkNotNull(boats.boatOf(player))
            assertEquals(BoatType.Raft, boat.type)
            assertEquals(port, boat.dockedAt)
            assertEquals(boat.deck(BoatType.Raft.boardingTile), player.coords)
            assertEquals(1, player.vars["varbit.sailing_player_is_on_player_boat"])
            assertEquals(1, player.vars["varbit.sailing_boarded_boat"])

            player.opLoc1(deckLoc(boat, BoatType.Raft.helmLoc, BoatType.Raft.helm))
            advanceUntil({ boat.helmPlayer === player }, timeoutTicks = 10)
            assertEquals(3, player.vars["varbit.sailing_boat_facility_lockedin"])

            val start = boat.entity.fineX to boat.entity.fineZ
            player.opLoc2(deckLoc(boat, BoatType.Raft.sailLoc, sailTile(BoatType.Raft)))
            advanceUntil({ boat.motion.moveMode == BoatMoveMode.Full }, timeoutTicks = 10)
            assertEquals(null, boat.dockedAt)
            advance(4)
            assertTrue(boat.entity.fineX to boat.entity.fineZ != start)
            assertEquals(player.rootCoords, boat.entity.deckToRoot(player.coords))

            player.opLoc5(deckLoc(boat, BoatType.Raft.sailLoc, sailTile(BoatType.Raft)))
            advanceUntil({ boat.motion.moveMode == BoatMoveMode.Stopped }, timeoutTicks = 10)
            advanceUntil({ boat.motion.velocity == 0 }, timeoutTicks = 10)

            player.opLoc1(gangplank)
            advanceUntil({ player.worldEntity == null }, timeoutTicks = 10)
            assertEquals(port.landing, player.coords)
            assertNull(boats.boatOf(player))
            assertEquals(0, player.vars["varbit.sailing_player_is_on_player_boat"])
            assertEquals(port.portId, PlayerBoats.get(player, 1)?.portId)
        }

    @Test
    fun GameTestState.`at the helm the first heading sets full sail`() =
        runSailingTest { boats ->
            val gangplank = placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim")
            player.opLoc1(gangplank)
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            val boat = checkNotNull(boats.boatOf(player))
            // The sidepanel's facilities read the boat's row from here.
            assertEquals(BoatType.Raft.boatRow, player.vars["varp.sailing_sidepanel_boat_type"])

            player.opLoc1(deckLoc(boat, BoatType.Raft.helmLoc, BoatType.Raft.helm))
            advanceUntil({ boat.helmPlayer === player }, timeoutTicks = 10)
            assertEquals(4, player.vars["varbit.sailing_sidepanel_boat_move_mode"])

            // A click on the sea sets the heading and, the first time, full sail.
            eventBus.publish(org.rsmod.api.player.events.WorldEntityEvents.SetHeading(player, 4))
            assertEquals(BoatMoveMode.Full, boat.motion.moveMode)

            // Once the sails are lowered at the helm, a heading only turns the boat.
            player.opLoc5(deckLoc(boat, BoatType.Raft.sailLoc, sailTile(BoatType.Raft)))
            advanceUntil({ boat.motion.moveMode == BoatMoveMode.Stopped }, timeoutTicks = 10)
            eventBus.publish(org.rsmod.api.player.events.WorldEntityEvents.SetHeading(player, 8))
            assertEquals(BoatMoveMode.Stopped, boat.motion.moveMode)

            player.opLoc1(gangplank)
            advanceUntil({ player.worldEntity == null }, timeoutTicks = 30)
            assertEquals(-1, player.vars["varp.sailing_sidepanel_boat_type"])
        }

    @Test
    fun GameTestState.`the helm turns the boat toward the chosen heading`() =
        runSailingTest { boats ->
            player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            val boat = checkNotNull(boats.boatOf(player))
            player.opLoc1(deckLoc(boat, BoatType.Raft.helmLoc, BoatType.Raft.helm))
            advanceUntil({ boat.helmPlayer === player }, timeoutTicks = 10)

            val target = BoatHeading.reverse(boat.motion.angle)
            eventBus.publish(
                org.rsmod.api.player.events.WorldEntityEvents.SetHeading(
                    player,
                    target / BoatHeading.PACKED_HEADING_SCALE,
                )
            )
            boat.motion.moveMode = BoatMoveMode.Half
            boat.dockedAt = null
            advanceUntil({ boat.motion.angle == target }, timeoutTicks = 20)

            player.opLoc1(deckLoc(boat, BoatType.Raft.helmLoc, BoatType.Raft.helm))
            advanceUntil({ boat.helmPlayer == null }, timeoutTicks = 10)
            assertEquals(BoatMoveMode.Stopped, boat.motion.moveMode)
            assertEquals(0, player.vars["varbit.sailing_boat_facility_lockedin"])
        }

    @Test
    fun GameTestState.`boarding with no boat at the port is refused`() =
        runSailingTest(ownsBoat = false) { boats ->
            player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
            advance(5)
            assertNull(player.worldEntity)
            assertNull(boats.boatOf(player))
        }

    @Test
    fun GameTestState.`logging out at sea puts the player back on the boat in the same spot`() =
        runSailingTest { boats ->
            player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            val boat = checkNotNull(boats.boatOf(player))
            boat.dockedAt = null
            boat.motion.angle = 512
            val fineX = boat.motion.fineX
            val fineZ = boat.motion.fineZ

            eventBus.publish(org.rsmod.game.entity.player.SessionStateEvent.Logout(player))
            assertNull(player.worldEntity)
            assertNull(boats.boatOf(player))
            // Saved ashore, should the boat not come back, and no longer counted as aboard.
            assertEquals(port.landing, player.coords)
            assertEquals(0, player.vars["varbit.sailing_boarded_boat"])

            eventBus.publish(org.rsmod.game.entity.player.SessionStateEvent.Login(player))
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 5)
            val back = checkNotNull(boats.boatOf(player))
            assertTrue(player.deckEntity === back.entity)
            assertEquals(back.deck(back.type.boardingTile), player.coords)
            assertEquals(fineX, back.motion.fineX)
            assertEquals(fineZ, back.motion.fineZ)
            assertEquals(512, back.motion.angle)
            assertNull(back.dockedAt)
            assertEquals(1, player.vars["varbit.sailing_boarded_boat"])
        }

    @Test
    fun GameTestState.`the logout button leaves the boat as logged out`() = runSailingTest { _ ->
        val reasons = mutableListOf<BoatLeftReason>()
        eventBus.subscribeUnbound(BoatLeft::class.java) { reasons += reason }
        boardAtPort()
        advanceUntil({ !player.isLogoutBlocked() })

        player.withProtectedAccess { logOut() }
        advanceUntil({ player.loggingOut }, timeoutTicks = 5)

        assertEquals(listOf(BoatLeftReason.LoggedOut), reasons)
    }

    @Test
    fun GameTestState.`a server shutdown does not leave the boat as logged out`() =
        runSailingTest { _ ->
            val reasons = mutableListOf<BoatLeftReason>()
            eventBus.subscribeUnbound(BoatLeft::class.java) { reasons += reason }
            boardAtPort()

            player.pendingShutdown = true
            advanceUntil({ player.loggingOut }, timeoutTicks = 5)

            assertEquals(listOf(BoatLeftReason.Disconnected), reasons)
        }

    private fun GameTestScope.boardAtPort() {
        player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
        advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
    }

    @Test
    fun GameTestState.`an account saved aboard with no boat to go back to stands ashore`() =
        runSailingTest { boats ->
            VarPlayerIntMapSetter.set(player, "varbit.sailing_boarded_boat", 1)
            VarPlayerIntMapSetter.set(player, "varbit.sailing_player_is_on_player_boat", 1)
            eventBus.publish(org.rsmod.game.entity.player.SessionStateEvent.Login(player))
            advance(2)
            assertNull(boats.boatOf(player))
            assertEquals(0, player.vars["varbit.sailing_boarded_boat"])
            assertEquals(0, player.vars["varbit.sailing_player_is_on_player_boat"])
        }

    @Test
    fun GameTestState.`teleporting off the boat at sea leaves it and ends the voyage`() =
        runSailingTest { boats ->
            player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            val boat = checkNotNull(boats.boatOf(player))
            boat.dockedAt = null
            assertTrue(player.deckEntity === boat.entity)

            val lumbridge = CoordGrid(3222, 3218, 0)
            allocZoneCollision(lumbridge)
            player.placeAt(lumbridge)
            assertNull(player.deckEntity)
            assertEquals(lumbridge, player.rootCoords)
            advance(2)
            assertNull(player.worldEntity)
            assertNull(boats.boatOf(player))
            assertEquals(lumbridge, player.coords)
            assertEquals(0, player.vars["varbit.sailing_player_is_on_player_boat"])
        }

    @Test
    fun GameTestState.`a dev jump ashore from the helm at sea sends the boat, its cargo and passenger away`() =
        runSailingTest { boats ->
            val hold = CargoHold.inventory(player, 1)
            hold[0] = InvObj("obj.raw_shark".asRSCM(RSCMType.OBJ), 5)
            player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            val boat = checkNotNull(boats.boatOf(player))
            boat.dockedAt = null
            boat.helmPlayer = player
            val passenger = registerPlayer(coords = boat.deck(BoatType.Raft.boardingTile))
            passenger.worldEntity = boat.entity

            devJump(CoordGrid(3222, 3218, 0), boat.entity)
            advance(2)

            assertNull(boats.boatOf(player))
            assertNull(boat.helmPlayer)
            assertTrue(player.departedWorldEntities.isEmpty())
            assertNull(hold[0])
            assertNull(passenger.worldEntity)
            assertEquals(port.landing, passenger.coords)
            assertEquals(0, player.vars["varbit.sailing_player_is_on_player_boat"])
        }

    @Test
    fun GameTestState.`a dev jump onto someone else's boat shows that boat to the player as a guest`() =
        runSailingTest { boats ->
            player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            val boat = checkNotNull(boats.boatOf(player))
            val other = registerPlayer(coords = port.landing)
            val elsewhere = SailingPorts.all.first { it.portId != port.portId }
            PlayerBoats.add(other, 1, BoatType.Skiff, elsewhere)
            val skiffHp = BoatParts.look(other, 1, BoatType.Skiff).stats.hitpoints
            VarPlayerIntMapSetter.set(other, BoatHitpoints.storedVarbit(1), skiffHp - 3)
            val theirs = checkNotNull(boats.spawn(other, 1, BoatType.Skiff, elsewhere.mooring(BoatType.Skiff)))
            val onTheirs = theirs.deck(BoatType.Skiff.boardingTile)
            allocZoneCollision(onTheirs)

            VarPlayerIntMapSetter.set(player, WindCatcher.VARBIT_CHARGES, 4)
            VarPlayerIntMapSetter.set(player, WindCatcher.VARBIT_MAX_CHARGES, 6)
            VarPlayerIntMapSetter.set(player, WindCatcher.VARBIT_PANEL_ENABLED, 1)
            player.placeAt(onTheirs)
            player.worldEntity = theirs.entity
            player.departedWorldEntities += boat.entity
            advance(2)

            assertNull(boats.boatOf(player))
            assertTrue(player.worldEntity === theirs.entity)
            assertEquals(1, player.vars["varbit.sailing_boarded_boat"])
            assertEquals(BoatType.Skiff.typeId, player.vars["varbit.sailing_boarded_boat_type"])
            assertEquals(skiffHp - 3, player.vars[BoatHitpoints.SIDEPANEL_HP])
            assertEquals(0, player.vars["varbit.sailing_sidepanel_player_role"])
            assertEquals(1, player.vars["varbit.sailing_last_personal_boat_boarded"])
            assertEquals(0, player.vars["varbit.sailing_boat_spawned"])
            assertEquals(0, player.vars[WindCatcher.VARBIT_CHARGES])
            assertEquals(0, player.vars[WindCatcher.VARBIT_MAX_CHARGES])
            assertEquals(0, player.vars[WindCatcher.VARBIT_PANEL_ENABLED])
        }

    @Test
    fun GameTestState.`a dev jump from the shore onto someone's boat opens the guest sidepanel`() =
        runSailingTest { boats ->
            val other = registerPlayer(coords = port.landing)
            val elsewhere = SailingPorts.all.first { it.portId != port.portId }
            PlayerBoats.add(other, 1, BoatType.Skiff, elsewhere)
            val theirs = checkNotNull(boats.spawn(other, 1, BoatType.Skiff, elsewhere.mooring(BoatType.Skiff)))
            theirs.dockedAt = null
            theirs.motion.moveMode = BoatMoveMode.Full
            val onTheirs = theirs.deck(BoatType.Skiff.boardingTile)
            allocZoneCollision(onTheirs)
            assertEquals(0, player.vars["varbit.sailing_boarded_boat"])

            player.placeAt(onTheirs)
            player.worldEntity = theirs.entity
            advance(2)

            assertEquals(1, player.vars["varbit.sailing_boarded_boat"])
            assertEquals(BoatType.Skiff.typeId, player.vars["varbit.sailing_boarded_boat_type"])
            assertEquals(0, player.vars["varbit.sailing_sidepanel_player_role"])
            assertEquals(BoatMoveMode.Full.varValue, player.vars["varbit.sailing_sidepanel_boat_move_mode"])
        }

    @Test
    fun GameTestState.`two dev jumps in one tick still send the first boat away`() =
        runSailingTest { boats ->
            player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            val boat = checkNotNull(boats.boatOf(player))
            val otherDeck =
                WorldEntity(
                    type = 0,
                    ownerSlot = 2,
                    deckSouthWest = CoordGrid(1200, 1000, 0),
                    zoneWidth = 1,
                    zoneLength = 2,
                    deckCentreX = 4 * 128,
                    deckCentreZ = 8 * 128,
                    templateZones = emptyMap(),
                    fineX = 3200 * 128,
                    fineZ = 3200 * 128,
                    level = 0,
                    angle = 0,
                    ownerOnly = false,
                )

            devJump(CoordGrid(3222, 3218, 0), boat.entity)
            player.departedWorldEntities += otherDeck
            advance(2)

            assertNull(boats.boatOf(player))
            assertNull(player.worldEntity)
            assertTrue(player.departedWorldEntities.isEmpty())
        }

    @Test
    fun GameTestState.`a dev jump off a boat at its port keeps the cargo`() =
        runSailingTest { boats ->
            val hold = CargoHold.inventory(player, 1)
            hold[0] = InvObj("obj.raw_shark".asRSCM(RSCMType.OBJ), 5)
            player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            val boat = checkNotNull(boats.boatOf(player))
            assertEquals(port, boat.dockedAt)

            devJump(CoordGrid(3222, 3218, 0), boat.entity)
            advance(2)

            assertNull(boats.boatOf(player))
            assertEquals(InvObj("obj.raw_shark".asRSCM(RSCMType.OBJ), 5), hold[0])
        }

    @Test
    fun GameTestState.`escaping at sea loses the boat and what the hold would lose`() =
        runSailingTest { boats ->
            val hold = CargoHold.inventory(player, 1)
            hold[0] = InvObj("obj.raw_shark".asRSCM(RSCMType.OBJ), 5)
            hold[1] = InvObj("obj.hammer".asRSCM(RSCMType.OBJ), 1)
            player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            val boat = checkNotNull(boats.boatOf(player))
            // Out at sea, drifting.
            boat.dockedAt = null

            player.opLoc4(deckLoc(boat, BoatType.Raft.helmLoc, BoatType.Raft.helm))
            advanceUntil({ player.ui.containsModal("interface.messagebox") }, timeoutTicks = 10)
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.messagebox:continue", -1))
            advanceUntil({ player.ui.containsModal("interface.chatmenu") }, timeoutTicks = 5)
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.chatmenu:options", 1))
            advanceUntil({ player.worldEntity == null }, timeoutTicks = 5)

            assertNull(boats.boatOf(player))
            assertEquals(port.landing, player.coords)
            val owned = checkNotNull(PlayerBoats.get(player, 1))
            assertTrue(owned.isLost)
            assertNull(hold[0])
            assertEquals("obj.hammer".asRSCM(RSCMType.OBJ), hold[1]?.id)

            // A lost boat can't be boarded until a shipwright recovers it.
            player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
            advance(5)
            assertNull(player.worldEntity)
        }

    @Test
    fun GameTestState.`escaping while moored just leaves the boat`() =
        runSailingTest { boats ->
            player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            val boat = checkNotNull(boats.boatOf(player))
            player.opLoc4(deckLoc(boat, BoatType.Raft.helmLoc, BoatType.Raft.helm))
            advanceUntil({ player.worldEntity == null }, timeoutTicks = 10)
            assertEquals(port.landing, player.coords)
            assertEquals(port.portId, PlayerBoats.get(player, 1)?.portId)
        }

    /** Where a dev jump leaves the player: on [dest], with the boat they left handed to cleanup. */
    private fun GameTestScope.devJump(dest: CoordGrid, left: WorldEntity) {
        allocZoneCollision(dest)
        player.placeAt(dest)
        player.worldEntity = null
        player.departedWorldEntities += left
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))

    private fun sailTile(type: BoatType): DeckTile {
        val spec = type.locs.first { it.loc == type.sailLoc }
        return DeckTile(spec.x, spec.z)
    }

    private fun GameTestScope.deckLoc(boat: Boat, name: String, tile: DeckTile): BoundLocInfo {
        val type = checkNotNull(ServerCacheManager.getObject(name.asRSCM(RSCMType.LOC)))
        val coords = boat.deck(tile)
        val loc = checkNotNull(findLoc(coords, type)) { "No $name at $coords" }
        return BoundLocInfo(loc, type)
    }

    private fun GameTestState.runSailingTest(
        ownsBoat: Boolean = true,
        body: GameTestScope.(SailingBoats) -> Unit,
    ) =
        runInjectedGameTest(SailingBoats::class, null, SailingScript::class) { boats ->
            boats.sailable = SailableCheck { _, _, level -> level == 0 }
            for (tile in listOf(port.landing, port.gangplank)) {
                allocZoneCollision(tile)
            }
            allocAround(port.mooring(BoatType.Raft))
            player.placeAt(port.landing)
            player.setBaseLevel("stat.sailing", 99)
            player.setCurrentLevel("stat.sailing", 99)
            if (ownsBoat) {
                PlayerBoats.add(player, 1, BoatType.Raft, port)
            }
            body(boats)
        }

    private fun GameTestScope.allocAround(placement: BoatPlacement) {
        val x = placement.fineX shr 7
        val z = placement.fineZ shr 7
        for (dx in -32..32 step 8) {
            for (dz in -32..32 step 8) {
                allocZoneCollision(CoordGrid(x + dx, z + dz, 0))
            }
        }
    }
}
