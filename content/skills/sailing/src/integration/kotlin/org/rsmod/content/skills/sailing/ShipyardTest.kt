@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.enums.EnumTypeMap
import dev.openrune.types.util.UncheckedType
import net.rsprot.protocol.game.outgoing.inv.UpdateInvFull
import net.rsprot.protocol.game.outgoing.inv.UpdateInvStopTransmit
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.ui.IfOverlayScriptTrigger
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.QuestRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.scripts.CargoHoldScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.ShipyardScript
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class ShipyardTest {
    @Test
    fun GameTestState.`customise-boat shows the chosen boat in the shipyard and the portal brings the player back`() =
        runShipyardTest { boats ->
            val from = player.coords
            val boat = enterShipyard(boats)
            assertTrue(boat.inShipyard)
            assertTrue(boat.entity.ownerOnly)
            assertEquals(CoordGrid(2084, 2730, 0), player.coords)
            assertEquals(1, player.vars["varbit.sailing_sidepanel_shipyard_mode"])

            player.opLoc1(placeMapLoc(PORTAL_TILE, "loc.sailing_shipyard_portal_exit"))
            advanceUntil({ boats.boatOf(player) == null && !inShipyard() }, timeoutTicks = 15)
            assertTrue(kotlin.math.abs(player.coords.x - from.x) <= 1 && kotlin.math.abs(player.coords.z - from.z) <= 1)
            assertEquals(0, player.vars["varbit.sailing_sidepanel_shipyard_mode"])
        }

    @Test
    fun GameTestState.`the boat selection is sent the bank and all five holds as normal inventories until it closes`() =
        runShipyardTest {
            val bank = player.invMap.getOrPut("inv.bank").type.id
            val inventories = listOf(bank) + (1..PlayerBoats.MAX_BOATS).map { CargoHold.inventory(player, it).type.id }
            val shipwright = spawnNpc(port.landing.translate(1, 0), ServerCacheManager.getNpc(SHIPWRIGHT.asRSCM(RSCMType.NPC))!!)
            player.opNpc4(shipwright)
            advanceUntil({ player.ui.containsModal(BoatSelection.INTERFACE) }, timeoutTicks = 10)
            val sent = client.filterIsInstance<UpdateInvFull>().filter { it.inventoryId in inventories }
            assertEquals(inventories, sent.map { it.inventoryId })
            assertTrue(sent.all { it.combinedId > -70000 })

            player.ifClose()
            assertEquals(inventories, client.filterIsInstance<UpdateInvStopTransmit>().map { it.inventoryId }.filter { it in inventories })
        }

    @Test
    fun GameTestState.`teleporting out of the shipyard from the boat's deck ends the visit`() =
        runShipyardTest { boats ->
            val boat = enterShipyard(boats)
            board(boat)
            assertTrue(player.deckEntity === boat.entity)

            val lumbridge = CoordGrid(3222, 3218, 0)
            allocZoneCollision(lumbridge)
            player.placeAt(lumbridge)
            advance(2)
            assertNull(player.worldEntity)
            assertNull(boats.boatOf(player))
            assertEquals(lumbridge, player.coords)
            assertEquals(0, player.vars["varbit.sailing_sidepanel_shipyard_mode"])
        }

    @Test
    fun GameTestState.`a facility is built on an empty hotspot and removed again`() =
        runShipyardTest(BoatType.Skiff) { boats ->
            val boat = enterShipyard(boats)
            board(boat)
            val (hotspot, facility) = emptyHotspotAndFacility(boat.type)
            val placeholder = checkNotNull(ServerCacheManager.getObject(boat.type.placeholders[hotspot.id].asRSCM(RSCMType.LOC)))
            val spot = boat.deck(hotspot.tile)

            // Without a saw and a hammer the interface closes and says so.
            openHotspot(spot, placeholder)
            trigger(facility.row)
            advance(1)
            assertFalse(player.ui.containsModal(CUSTOMISATION))
            assertNull(BoatFacilities.builtAt(player, 1, boat.type, hotspot.id))
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.objectbox_double:pausebutton", -1))
            advanceUntil({ player.ui.containsModal(CUSTOMISATION) }, timeoutTicks = 5)

            player.inv[0] = InvObj("obj.poh_saw".asRSCM(RSCMType.OBJ), 1)
            player.inv[1] = InvObj("obj.hammer".asRSCM(RSCMType.OBJ), 1)
            give(facility.materials, from = 2)
            for (stat in listOf("stat.sailing", "stat.construction")) {
                player.setBaseLevel(stat, 99)
                player.setCurrentLevel(stat, 99)
            }
            val xp = player.statMap.getXP("stat.construction")
            trigger(facility.row)
            advance(1)

            assertEquals(facility, BoatFacilities.builtAt(player, 1, boat.type, hotspot.id))
            assertFalse(player.ui.containsModal(CUSTOMISATION))
            assertTrue(player.statMap.getXP("stat.construction") > xp)
            val built = checkNotNull(ServerCacheManager.getObject(facility.loc))
            assertNotNull(findLoc(spot, built))
            assertNull(findLoc(spot, placeholder))
            assertTrue(boat.entity.deckLocs.any { it.id == facility.loc })

            player.opLoc5(BoundLocInfo(checkNotNull(findLoc(spot, built)), built))
            advanceUntil({ player.ui.containsModal("interface.chatmenu") }, timeoutTicks = 5)
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.chatmenu:options", 1))
            advance(1)
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.chatmenu:options", 1))
            advance(1)
            assertNull(BoatFacilities.builtAt(player, 1, boat.type, hotspot.id))
            assertNotNull(findLoc(spot, placeholder))
        }

    @Test
    fun GameTestState.`the yard's crates hand out a saw and a hammer`() =
        runShipyardTest { boats ->
            enterShipyard(boats)
            player.opLoc1(placeMapLoc(player.coords.translate(1, 0), "loc.crate_saws"))
            advanceUntil({ player.inv.indices.any { player.inv[it]?.id == "obj.poh_saw".asRSCM(RSCMType.OBJ) } }, timeoutTicks = 5)
        }

    @Test
    fun GameTestState.`a shipwright builds a facility for its fee below the Construction level`() =
        runShipyardTest(BoatType.Skiff) { boats ->
            val (spot, placeholder, hotspot, facility) = assistedSetup(boats)
            val fee = checkNotNull(assistanceFees()[facility.constructionLevel])
            player.inv[2] = InvObj(COINS, fee)
            val xp = player.statMap.getXP("stat.construction")
            openHotspot(spot, placeholder)
            trigger(facility.row)
            advance(1)

            assertEquals(facility, BoatFacilities.builtAt(player, 1, boat(boats).type, hotspot.id))
            assertEquals(0, held(COINS))
            facility.materials.forEach { (obj, _) -> assertEquals(0, held(obj)) }
            assertEquals(xp, player.statMap.getXP("stat.construction"))
        }

    @Test
    fun GameTestState.`a shipwright's fee the player can't pay keeps their coins and materials`() =
        runShipyardTest(BoatType.Skiff) { boats ->
            val (spot, placeholder, hotspot, facility) = assistedSetup(boats)
            val fee = checkNotNull(assistanceFees()[facility.constructionLevel])
            player.inv[2] = InvObj(COINS, fee - 1)
            openHotspot(spot, placeholder)
            trigger(facility.row)

            assertMessageSent("You need ${"%,d".format(fee)} coins to pay the shipwright to build that.")
            advance(1)
            assertNull(BoatFacilities.builtAt(player, 1, boat(boats).type, hotspot.id))
            assertEquals(fee - 1, held(COINS))
            facility.materials.forEach { (obj, count) -> assertEquals(count, held(obj)) }
        }

    @Test
    fun GameTestState.`a build short of its last material keeps the full fee and the earlier materials`() =
        runShipyardTest(BoatType.Skiff) { boats ->
            val (spot, placeholder, hotspot, facility) = assistedSetup(boats, minMaterials = 2)
            val fee = checkNotNull(assistanceFees()[facility.constructionLevel])
            player.inv[2] = InvObj(COINS, fee)
            val (shortObj, shortCount) = facility.materials.last()
            val lastSlot = player.inv.indices.last { player.inv[it]?.id == shortObj }
            val left = checkNotNull(player.inv[lastSlot]).count - 1
            player.inv[lastSlot] = if (left > 0) InvObj(shortObj, left) else null
            openHotspot(spot, placeholder)
            trigger(facility.row)

            assertMessageSent("You don't have the materials needed to build that.")
            advance(1)
            assertNull(BoatFacilities.builtAt(player, 1, boat(boats).type, hotspot.id))
            assertEquals(fee, held(COINS))
            assertEquals(shortCount - 1, held(shortObj))
            facility.materials.dropLast(1).forEach { (obj, count) -> assertEquals(count, held(obj)) }
        }

    private fun GameTestScope.give(materials: List<Pair<Int, Int>>, from: Int) {
        var slot = from
        for ((obj, count) in materials) {
            if (ServerCacheManager.getItem(obj)!!.isStackable) {
                player.inv[slot++] = InvObj(obj, count)
            } else {
                repeat(count) { player.inv[slot++] = InvObj(obj, 1) }
            }
        }
    }

    /** The cache's own fee enum by its id, so a wrong symbol in the script can't hide here. */
    private fun assistanceFees(): EnumTypeMap<Int, Int> {
        check("enum.sailing_shipyard_assistance_fees".asRSCM(RSCMType.ENUM) == CACHE_FEE_ENUM) {
            "The shipyard fee symbol doesn't point at the cache's enum $CACHE_FEE_ENUM"
        }
        return EnumTypeMap(checkNotNull(ServerCacheManager.getEnum(CACHE_FEE_ENUM)))
    }

    private fun GameTestScope.held(obj: Int): Int =
        player.inv.indices.sumOf { slot -> player.inv[slot]?.takeIf { it.id == obj }?.count ?: 0 }

    private fun GameTestScope.boat(boats: SailingBoats): Boat = checkNotNull(boats.boatOf(player))

    /**
     * Aboard a boat in the yard with a saw, a hammer and the materials for a facility that a
     * shipwright builds for coins, at Construction 1 so that only the fee lets the player build it.
     */
    private fun GameTestScope.assistedSetup(boats: SailingBoats, minMaterials: Int = 1): AssistedSetup {
        val boat = enterShipyard(boats)
        board(boat)
        val (hotspot, facility) =
            BoatFacilities.hotspots(boat.type).firstNotNullOf { hotspot ->
                hotspot.allowed
                    .firstOrNull {
                        it.constructionCoinsAlternative &&
                            it.constructionLevel > 1 &&
                            it.materials.size >= minMaterials &&
                            it.materials.map { m -> m.first }.toSet().size == it.materials.size &&
                            BoatFacilities.schematicVarbit(it) == null &&
                            it.questRow == null &&
                            it.otherStat == null
                    }
                    ?.let { hotspot to it }
            }
        val placeholder = checkNotNull(ServerCacheManager.getObject(boat.type.placeholders[hotspot.id].asRSCM(RSCMType.LOC)))
        player.inv[0] = InvObj("obj.poh_saw".asRSCM(RSCMType.OBJ), 1)
        player.inv[1] = InvObj("obj.hammer".asRSCM(RSCMType.OBJ), 1)
        give(facility.materials, from = 3)
        player.setBaseLevel("stat.sailing", 99)
        player.setCurrentLevel("stat.sailing", 99)
        player.setBaseLevel("stat.construction", 1)
        player.setCurrentLevel("stat.construction", 1)
        return AssistedSetup(boat.deck(hotspot.tile), placeholder, hotspot, facility)
    }

    private data class AssistedSetup(
        val spot: CoordGrid,
        val placeholder: dev.openrune.types.ObjectServerType,
        val hotspot: BoatHotspot,
        val facility: Facility,
    )

    private fun GameTestScope.trigger(row: Int) {
        val component = ServerCacheManager.fromComponent("component.sailing_customisation:facility_click_layer")
        player.withProtectedAccessBeside { eventBus.publish(this, IfOverlayScriptTrigger(component, 0, null, 0, listOf(row, 0))) }
    }

    private fun GameTestScope.openHotspot(spot: CoordGrid, placeholder: dev.openrune.types.ObjectServerType) {
        player.opLoc1(BoundLocInfo(checkNotNull(findLoc(spot, placeholder)) { "No placeholder on the deck" }, placeholder))
        advanceUntil({ player.ui.containsModal(CUSTOMISATION) }, timeoutTicks = 10)
    }

    /** An empty hotspot of the type, and a facility with materials it allows that needs no schematic or quest. */
    private fun GameTestScope.emptyHotspotAndFacility(type: BoatType): Pair<BoatHotspot, Facility> =
        BoatFacilities.hotspots(type)
            .filter { it.id !in BoatFacilities.built(player, 1, type).keys.map { h -> h.id } }
            .firstNotNullOf { hotspot ->
                hotspot.allowed
                    .firstOrNull {
                        it.materials.isNotEmpty() &&
                            BoatFacilities.schematicVarbit(it) == null &&
                            it.questRow == null &&
                            it.otherStat == null &&
                            it.cargoCapacity == 0
                    }
                    ?.let { hotspot to it }
            }

    private fun GameTestScope.board(boat: Boat) {
        player.opLoc1(placeMapLoc(GANGPLANK_TILE, "loc.sailing_gangplank_shipyard"))
        advanceUntil({ player.worldEntity === boat.entity }, timeoutTicks = 10)
        assertEquals(1, player.vars["varbit.sailing_player_is_on_player_boat"])
    }

    private fun GameTestScope.enterShipyard(boats: SailingBoats): Boat {
        val shipwright = spawnNpc(port.landing.translate(1, 0), ServerCacheManager.getNpc(SHIPWRIGHT.asRSCM(RSCMType.NPC))!!)
        player.opNpc4(shipwright)
        advanceUntil({ player.ui.containsModal("interface.sailing_boat_selection") }, timeoutTicks = 10)
        player.activeCoroutine?.resumeWith(
            ResumePauseButtonInput("component.sailing_boat_selection:boats_click_layer", 1)
        )
        advanceUntil({ boats.boatOf(player)?.inShipyard == true && inShipyard() }, timeoutTicks = 10)
        // The fade back in finishes before the player can act.
        advanceUntil({ player.activeCoroutine == null }, timeoutTicks = 5)
        return checkNotNull(boats.boatOf(player))
    }

    private fun GameTestScope.inShipyard(): Boolean = player.coords.x in 2048..2111 && player.coords.z in 2688..2751

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright(SHIPWRIGHT))

    private fun GameTestState.runShipyardTest(
        type: BoatType = BoatType.Raft,
        body: GameTestScope.(SailingBoats) -> Unit,
    ) =
        runInjectedGameTest(
            SailingBoats::class,
            null,
            SailingScript::class,
            CargoHoldScript::class,
            ShipyardScript::class,
        ) { boats ->
            for (tile in listOf(port.landing, port.landing.translate(1, 0), ARRIVAL, GANGPLANK_TILE, LANDING, PORTAL_TILE)) {
                allocZoneCollision(tile)
            }
            for (dx in -32..32 step 8) {
                for (dz in -32..32 step 8) {
                    allocZoneCollision(CoordGrid(2091 + dx, 2724 + dz, 0))
                }
            }
            completePandemonium()
            player.placeAt(port.landing)
            PlayerBoats.add(player, 1, type, port)
            CargoHold.inventory(player, 1).let { hold -> hold.indices.forEach { hold[it] = null } }
            player.clearInv()
            body(boats)
        }

    /** Pandemonium's progress var at its end state, as an account with its quests completed has. */
    private fun GameTestScope.completePandemonium() {
        VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", QuestRow.getRow("dbrow.quest_pandemonium").endstate)
    }

    private companion object {
        const val CACHE_FEE_ENUM = 5901
        const val SHIPWRIGHT = "npc.sailing_shipwright_port_sarim"
        val COINS = "obj.coins".asRSCM(RSCMType.OBJ)
        const val CUSTOMISATION = "interface.sailing_customisation"
        val ARRIVAL = CoordGrid(2084, 2730, 0)
        val GANGPLANK_TILE = CoordGrid(2087, 2723, 0)
        val LANDING = CoordGrid(2086, 2724, 0)
        val PORTAL_TILE = CoordGrid(2083, 2731, 0)
    }
}
