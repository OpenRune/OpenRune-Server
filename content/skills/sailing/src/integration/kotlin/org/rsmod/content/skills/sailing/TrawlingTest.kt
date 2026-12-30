@file:OptIn(dev.openrune.types.util.UncheckedType::class)

package org.rsmod.content.skills.sailing

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.or2.sql.OpenRuneSql
import io.mockk.every
import io.mockk.mockk
import jakarta.inject.Inject
import java.sql.PreparedStatement
import java.sql.ResultSet
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.account.character.CharacterDataStage
import org.rsmod.api.account.character.inv.CharacterInventoryPipeline
import org.rsmod.api.account.saver.AccountSavingService
import org.rsmod.api.account.saver.request.AccountSaveRequest
import org.rsmod.api.db.DatabaseConnection
import org.rsmod.api.player.hook.PlayerLogoutRequestHook
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.isLogoutBlocked
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.interfaces.logout.tab.LogoutTabScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.TrawlingScript
import org.rsmod.content.skills.sailing.trawling.BoatNets
import org.rsmod.content.skills.sailing.trawling.Depth
import org.rsmod.content.skills.sailing.trawling.NetTier
import org.rsmod.content.skills.sailing.trawling.Shoal
import org.rsmod.content.skills.sailing.trawling.ShoalKind
import org.rsmod.content.skills.sailing.trawling.ShoalRoute
import org.rsmod.content.skills.sailing.trawling.Shoals
import org.rsmod.content.skills.sailing.trawling.Trawling
import org.rsmod.content.skills.sailing.trawling.TrawlingNets
import org.rsmod.events.EventBus
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.worldentity.WorldEntityList
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

class TrawlingDeps
@Inject
constructor(
    val boats: SailingBoats,
    val shoals: Shoals,
    val nets: TrawlingNets,
    val eventBus: EventBus,
    val worldEntities: WorldEntityList,
)

@Execution(ExecutionMode.SAME_THREAD)
class TrawlingTest {
    @Test
    fun GameTestState.`every shoal's data holds together`() = runGameTest {
        for (kind in Trawling.KINDS) {
            assertTrue(kind.chance(kind.level) > 0) { kind.key }
            assertTrue(kind.chance(kind.level - 1) == 0) { kind.key }
            assertTrue(kind.chance(99, rod = true) < kind.chance(99)) { kind.key }
            assertTrue(kind.loc.asRSCM(RSCMType.LOC) > 0) { kind.key }
            for ((fish, _) in kind.fish) {
                assertTrue(fish.obj.asRSCM(RSCMType.OBJ) > 0)
                assertTrue(fish.rare.asRSCM(RSCMType.OBJ) > 0)
                assertTrue(fish.crate.asRSCM(RSCMType.OBJ) > 0)
            }
        }
        for (route in Trawling.ROUTES) {
            assertTrue(route.stops.size >= 2) { route.name }
            assertTrue(route.lapTicks > route.stops.size * route.kind.stopTicks) { route.name }
        }
        for (loc in NetTier.LOCS) {
            assertTrue(loc.asRSCM(RSCMType.LOC) > 0)
            assertTrue(NetTier.of(loc) != null) { loc }
        }
        assertEquals(NetTier.Cotton to org.rsmod.content.skills.sailing.trawling.NetSize.LargePort, NetTier.of("loc.sailing_cotton_trawling_net_3x8_port"))
        for (size in org.rsmod.content.skills.sailing.trawling.NetSize.entries) {
            for (seq in size.seqs) {
                assertTrue(seq.asRSCM(RSCMType.SEQ) > 0) { seq }
            }
        }
        assertTrue(Trawling.PLAIN_OFFCUTS.asRSCM(RSCMType.OBJ) > 0)
        assertTrue(Trawling.FINE_OFFCUTS.asRSCM(RSCMType.OBJ) > 0)
        assertTrue(Trawling.PAINT_OBJ.asRSCM(RSCMType.OBJ) > 0)
    }

    @Test
    fun GameTestState.`a net goes up and down by hand and from the sidepanel`() =
        runTrawlingTest { deps ->
            val net = boardWithNet(deps.boats)
            val boat = checkNotNull(deps.boats.boatOf(player))
            val nets = checkNotNull(deps.nets.of(boat))
            val trawl = nets.nets.single()
            assertEquals(trawl.hotspot, player.vars[TrawlingNets.hotspotVarbit(0)])

            player.opLoc3(net)
            advance(6)
            assertEquals(Depth.Shallow.value, trawl.depth)
            assertEquals(Depth.Shallow.value, player.vars[TrawlingNets.depthVarbit(0)])

            // A rope net goes no deeper than shallow.
            player.opLoc3(net)
            advance(6)
            assertEquals(Depth.Shallow.value, trawl.depth)

            player.opLoc2(net)
            advance(6)
            assertEquals(0, trawl.depth)
            assertEquals(0, player.vars[TrawlingNets.depthVarbit(0)])

            val row = (TrawlingNets.ROW_HOTSPOT0 + trawl.hotspot) * TrawlingNets.ROW_BUTTONS
            deps.eventBus.publish(BoatFacilityButton(player, boat, row + 1))
            assertEquals(Depth.Shallow.value, trawl.depth)
            deps.eventBus.publish(BoatFacilityButton(player, boat, row + 3))
            assertEquals(Depth.Shallow.value, trawl.depth)
            deps.eventBus.publish(BoatFacilityButton(player, boat, row))
            assertEquals(0, trawl.depth)
        }

    @Test
    fun GameTestState.`a worked net catches from a shoal at its depth, then empties into the inventory`() =
        runTrawlingTest { deps ->
            val net = boardWithNet(deps.boats)
            val boat = checkNotNull(deps.boats.boatOf(player))
            val shoal = shoalAt(deps, Trawling.kind("giant_krill"), boat.entity.deckToRoot(net.coords).translate(3, 0))
            val nets = checkNotNull(deps.nets.of(boat))
            val fishing = player.statMap.getFineXP("stat.fishing")
            val sailing = player.statMap.getFineXP("stat.sailing")

            player.opLoc1(net)
            advanceUntil({ (nets.catch[KRILL] ?: 0) > 0 }, timeoutTicks = 400)
            assertEquals(Depth.Shallow.value, nets.nets.single().depth)
            assertTrue(player.statMap.getFineXP("stat.fishing") > fishing)
            assertTrue(player.statMap.getFineXP("stat.sailing") > sailing)
            assertTrue((nets.catch[KRILL] ?: 0) <= NetTier.Rope.maxFish * 400)
            assertTrue(shoal.depth == Depth.Shallow)

            // Collect into the inventory.
            val caught = nets.catch.getValue(KRILL)
            player.opLoc4(net)
            advanceUntil({ player.ui.containsModal("interface.chatmenu") || player.activeCoroutine != null }, timeoutTicks = 5)
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.chatmenu:options", 1))
            advance(2)
            assertEquals(minOf(caught, 28), player.inv.count(KRILL))
        }

    @Test
    fun GameTestState.`a shoal above the player's Fishing level gives nothing`() =
        runTrawlingTest { deps ->
            player.setBaseLevel("stat.fishing", 60)
            player.setCurrentLevel("stat.fishing", 60)
            val net = boardWithNet(deps.boats)
            val boat = checkNotNull(deps.boats.boatOf(player))
            shoalAt(deps, Trawling.kind("giant_krill"), boat.entity.deckToRoot(net.coords).translate(3, 0))
            player.opLoc1(net)
            advance(60)
            assertEquals(0, checkNotNull(deps.nets.of(boat)).total)
        }

    @Test
    fun GameTestState.`the cargo hold takes fish into empty crates ten at a time`() =
        runTrawlingTest { deps ->
            boardWithNet(deps.boats)
            val boat = checkNotNull(deps.boats.boatOf(player))
            val nets = BoatNets(boat, emptyList())
            nets.add(KRILL, 23)
            nets.add(Trawling.PAINT_OBJ, 1)
            val hold = CargoHold.inventory(player, 4)
            hold[0] = InvObj(Trawling.EMPTY_CRATE.asRSCM(RSCMType.OBJ), 2)
            assertTrue(TrawlingScript.toCargo(nets, hold, 20))
            assertEquals(0, nets.total)
            val crate = "obj.fish_crate_giant_krill".asRSCM(RSCMType.OBJ)
            assertEquals(2, hold.objs.count { it?.id == crate })
            assertEquals(3, hold.objs.count { it?.id == KRILL.asRSCM(RSCMType.OBJ) })
            assertEquals(0, hold.objs.count { it?.id == Trawling.EMPTY_CRATE.asRSCM(RSCMType.OBJ) })
            assertEquals(1, hold.objs.count { it?.id == Trawling.PAINT_OBJ.asRSCM(RSCMType.OBJ) })

            // A small hold keeps what it can.
            val small = CargoHold.inventory(player, 5)
            nets.add(KRILL, 5)
            assertFalse(TrawlingScript.toCargo(nets, small, 2))
            assertEquals(3, nets.total)
        }

    @Test
    fun GameTestState.`the nets hold 250 fish between them`() =
        runTrawlingTest { deps ->
            boardWithNet(deps.boats)
            val boat = checkNotNull(deps.boats.boatOf(player))
            val nets = BoatNets(boat, emptyList())
            assertEquals(200, nets.add(KRILL, 200))
            assertEquals(50, nets.add(HADDOCK, 80))
            assertEquals(0, nets.room)
        }

    @Test
    fun GameTestState.`a rod and offcuts fish a shoal by hand`() =
        runTrawlingTest { deps ->
            val net = boardWithNet(deps.boats)
            val boat = checkNotNull(deps.boats.boatOf(player))
            val shoal = shoalAt(deps, Trawling.kind("giant_krill"), boat.entity.deckToRoot(net.coords).translate(3, 0))
            val loc = checkNotNull(shoal.loc)
            val bound = BoundLocInfo(loc, checkNotNull(ServerCacheManager.getObject(loc.id)))

            player.opLoc5(bound)
            advance(6)
            assertEquals(0, player.inv.count(KRILL))

            player.inv[0] = InvObj("obj.fishing_rod".asRSCM(RSCMType.OBJ), 1)
            player.inv[1] = InvObj(Trawling.PLAIN_OFFCUTS.asRSCM(RSCMType.OBJ), 50)
            player.opLoc5(bound)
            advanceUntil({ player.inv.count(KRILL) > 0 }, timeoutTicks = 600)
            assertTrue(player.inv.count(Trawling.PLAIN_OFFCUTS) < 50)
        }

    @Test
    fun GameTestState.`a shoal's ripples, clickbox and fish swim with it as one and go when it does`() =
        runInjectedGameTest(TrawlingDeps::class) { deps ->
            deps.boats.sailable = SailableCheck { _, _, level -> level == 0 }
            val centre = CoordGrid(3056, 3190, 0)
            val shoal = shoalAt(deps, Trawling.kind("giant_krill"), centre)
            val entity = checkNotNull(shoal.entity)
            val ripples = checkNotNull(shoal.npc)
            val corner = entity.deckSouthWest.translate(1, 1)
            val fish = shoal.fish.toList()
            assertEquals(10, fish.size)
            assertEquals(corner, shoal.loc?.coords)
            assertEquals(shoal.southWest, entity.deckToRoot(corner))
            assertEquals(entity, deps.worldEntities.findByDeck(corner))
            // The one zone the client is told to build it from, as live.
            assertEquals(mapOf(ZoneKey(0, 0, 0) to ZoneKey.from(CoordGrid(3864, 6216, 0))), entity.templateZones)

            val started = fish.map { it.coords }
            shoal.stopTicksLeft = 1
            repeat(30) {
                deps.shoals.tick()
                advance(1)
                assertEquals(corner, ripples.coords)
                assertTrue(fish.all { it.coords.x - corner.x in 0..4 && it.coords.z - corner.z in 0..4 })
            }
            assertTrue(fish.map { it.coords } != started)
            assertTrue(shoal.centre.x > centre.x)
            // Between its tile and the next one along.
            val at = entity.deckToRoot(corner)
            assertTrue(at.x - shoal.southWest.x in 0..1 && at.z == shoal.southWest.z) { "$at" }

            deps.shoals.clear()
            assertTrue((fish + ripples).none { it.isSlotAssigned })
            assertNull(deps.worldEntities.findByDeck(corner))
        }

    /* Helpers */

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))

    /** A shoal of [kind] stopped with its centre at [centre], shallow, for a long while. */
    private fun GameTestScope.shoalAt(deps: TrawlingDeps, kind: ShoalKind, centre: CoordGrid): Shoal {
        allocZoneCollision(centre)
        val route = ShoalRoute("Test", kind, 100_000, listOf(centre, centre.translate(16, 0)))
        val shoal = deps.shoals.spawn(route)
        deps.shoals.all += shoal
        shoal.stopTicksLeft = 100_000
        deps.shoals.setDepth(shoal, Depth.Shallow)
        return shoal
    }

    /** Gives the skiff a rope trawling net, boards it and finds the net. */
    @Test
    fun GameTestState.`a teleport at sea lets the net's fish go and leaves the hold as it was`() =
        runTrawlingTest { deps ->
            val hold = buildHold()
            boardWithNet(deps.boats)
            val boat = checkNotNull(deps.boats.boatOf(player))
            boat.dockedAt = null
            val nets = checkNotNull(deps.nets.of(boat))
            nets.add(KRILL, 20)

            val ashore = CoordGrid(3222, 3218, 0)
            allocZoneCollision(ashore)
            player.placeAt(ashore)
            player.worldEntity = null
            player.departedWorldEntities += boat.entity
            advance(2)

            assertNull(deps.boats.boatOf(player))
            assertFalse(hold.indices.any { hold[it] != null })
            assertEquals(0, player.inv.count(KRILL))
        }

    @Test
    fun GameTestState.`the logout button puts all of the net's fish in the hold and saves them`() {
        val saves = CapturedSaves()
        runTrawlingTest(saves) { deps ->
            val hold = netOfFishAtSea(deps.boats, deps.nets)

            player.ifOpenOverlay("interface.logout", "component.toplevel_osrs_stretch:side10")
            player.ifButton(ServerCacheManager.fromComponent("component.logout:logout"))
            advanceUntil({ player.loggingOut }, timeoutTicks = 5)

            assertNull(deps.boats.boatOf(player))
            assertEquals(20, hold.count(KRILL))
            val logoutSave = saves.requests.single()
            assertEquals(player.characterId, logoutSave.characterId)
            assertEquals(20, logoutSave.savedCount(hold.internalName, KRILL))
        }
    }

    @Test
    fun GameTestState.`an idle kick lets the net's fish go`() =
        runTrawlingTest { deps ->
            val hold = netOfFishAtSea(deps.boats, deps.nets)

            // What an idle packet asks for.
            player.manualLogout = true
            player.idleLogout = true
            advanceUntil({ player.loggingOut }, timeoutTicks = 5)

            assertNull(deps.boats.boatOf(player))
            assertFalse(hold.indices.any { hold[it] != null })
        }

    @Test
    fun GameTestState.`a server shutdown lets the net's fish go`() =
        runTrawlingTest { deps ->
            val hold = netOfFishAtSea(deps.boats, deps.nets)

            player.pendingShutdown = true
            advanceUntil({ player.loggingOut }, timeoutTicks = 5)

            assertNull(deps.boats.boatOf(player))
            assertFalse(hold.indices.any { hold[it] != null })
        }

    private class NoLogoutRequestHooks : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), PlayerLogoutRequestHook::class.java)
        }
    }

    /** Stands in for the account saver and keeps every save the server asks it for. */
    private class CapturedSaves : AbstractModule() {
        val requests = mutableListOf<AccountSaveRequest>()

        override fun configure() {
            val saver =
                mockk<AccountSavingService> { every { queue(any()) } answers { requests.add(firstArg()); Unit } }
            bind(AccountSavingService::class.java).toInstance(saver)
            Multibinder.newSetBinder(binder(), CharacterDataStage.Pipeline::class.java)
                .addBinding()
                .to(CharacterInventoryPipeline::class.java)
        }
    }

    /** How many of [obj] this save writes for inventory [inv]. */
    private fun AccountSaveRequest.savedCount(inv: String, obj: String): Int {
        val upsert = OpenRuneSql.text("game/inventory/upsert_inventory_obj.sql")
        val written = mutableListOf<Map<Int, Any?>>()
        val connection =
            mockk<DatabaseConnection> {
                every { prepareStatement(any()) } answers
                    {
                        statement(written.takeIf { firstArg<String>() == upsert })
                    }
            }
        segments.forEach { it.save(connection, characterId) }
        return written.filter { it[2] == inv && it[4] == obj }.sumOf { it[5] as Int }
    }

    /** A statement that adds each batched row's parameters to [rows], and finds any inventory asked for. */
    private fun statement(rows: MutableList<Map<Int, Any?>>?): PreparedStatement {
        val params = mutableMapOf<Int, Any?>()
        return mockk(relaxed = true) {
            every { setInt(any(), any()) } answers { params[firstArg()] = secondArg<Int>() }
            every { setString(any(), any()) } answers { params[firstArg()] = secondArg<String?>() }
            every { addBatch() } answers { rows?.add(params.toMap()); Unit }
            every { executeQuery() } answers
                {
                    val inv = params[2] as String
                    mockk<ResultSet>(relaxed = true) {
                        every { next() } returns true
                        every { getString("inv") } returns inv
                    }
                }
        }
    }

    /** Aboard at sea with 20 krill in the net and an empty hold, free to log out. */
    private fun GameTestScope.netOfFishAtSea(
        boats: SailingBoats,
        nets: TrawlingNets,
    ): org.rsmod.game.inv.Inventory {
        val hold = buildHold()
        boardWithNet(boats)
        val boat = checkNotNull(boats.boatOf(player))
        boat.dockedAt = null
        checkNotNull(nets.of(boat)).add(KRILL, 20)
        advanceUntil({ !player.isLogoutBlocked() })
        return hold
    }

    @Test
    fun GameTestState.`a dropped connection lets the net's fish go`() =
        runTrawlingTest { deps ->
            val hold = buildHold()
            boardWithNet(deps.boats)
            val boat = checkNotNull(deps.boats.boatOf(player))
            boat.dockedAt = null
            checkNotNull(deps.nets.of(boat)).add(KRILL, 20)

            player.clientDisconnected.set(true)
            deps.eventBus.publish(SessionStateEvent.Logout(player))

            assertEquals(0, hold.count(KRILL))
            assertFalse(hold.indices.any { hold[it] != null })
        }

    /** A cargo hold on the boat in slot 1, empty, built before boarding. */
    private fun GameTestScope.buildHold(): org.rsmod.game.inv.Inventory {
        val spot =
            BoatFacilities.hotspots(BOAT).first { hotspot ->
                hotspot.allowed.any { it.cargoCapacity > 0 } && hotspot.allowed.none { name(it.loc) == NET }
            }
        BoatFacilities.build(player, 1, BOAT, spot.id, spot.allowed.first { it.cargoCapacity > 0 })
        return CargoHold.inventory(player, 1).also { hold -> hold.indices.forEach { hold[it] = null } }
    }

    private fun GameTestScope.boardWithNet(boats: SailingBoats): BoundLocInfo {
        val spot = BoatFacilities.hotspots(BOAT).first { hotspot -> hotspot.allowed.any { name(it.loc) == NET } }
        val facility = spot.allowed.first { name(it.loc) == NET }
        BoatFacilities.build(player, 1, BOAT, spot.id, facility)
        player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
        advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
        val boat = checkNotNull(boats.boatOf(player))
        val type = checkNotNull(ServerCacheManager.getObject(NET.asRSCM(RSCMType.LOC)))
        val coords = boat.deck(spot.tile)
        val loc = checkNotNull(findLoc(coords, type)) { "No net at $coords" }
        return BoundLocInfo(loc, type)
    }

    private fun name(loc: Int): String? = ServerCacheManager.getObject(loc)?.internalName

    private fun GameTestState.runTrawlingTest(
        rootModule: AbstractModule? = null,
        body: GameTestScope.(TrawlingDeps) -> Unit,
    ) =
        runInjectedGameTest(
            TrawlingDeps::class,
            NoLogoutRequestHooks(),
            SailingScript::class,
            TrawlingScript::class,
            LogoutTabScript::class,
            rootModule = rootModule,
        ) { deps ->
            deps.boats.sailable = SailableCheck { _, _, level -> level == 0 }
            deps.shoals.clear()
            deps.nets.clear()
            for (tile in listOf(port.landing, port.gangplank)) {
                allocZoneCollision(tile)
            }
            allocAround(port.mooring(BOAT))
            player.placeAt(port.landing)
            player.clearInv()
            for (stat in listOf("stat.sailing", "stat.fishing")) {
                player.setBaseLevel(stat, 99)
                player.setCurrentLevel(stat, 99)
            }
            PlayerBoats.add(player, 1, BOAT, port)
            body(deps)
        }

    private fun GameTestScope.allocAround(placement: BoatPlacement) {
        val x = placement.fineX shr 7
        val z = placement.fineZ shr 7
        for (dx in -40..40 step 8) {
            for (dz in -40..40 step 8) {
                allocZoneCollision(CoordGrid(x + dx, z + dz, 0))
            }
        }
    }

    private companion object {
        const val NET = "loc.sailing_rope_trawling_net"
        val BOAT = BoatType.Skiff
        const val KRILL = "obj.raw_giant_krill"
        const val HADDOCK = "obj.raw_haddock"
    }
}
