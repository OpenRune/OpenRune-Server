@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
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
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class BoatPartsTest {
    @Test
    fun GameTestState.`each boat type's parts come from the cache, and a new boat looks as before`() = runGameTest {
        for (type in BoatType.entries) {
            assertEquals(7, BoatParts.options(type, BoatPart.Hull).size)
            assertEquals(7, BoatParts.options(type, BoatPart.Sails).size)
            assertEquals(7, BoatParts.options(type, BoatPart.Helm).size)
            assertEquals(1, BoatParts.options(type, BoatPart.Brazier).size)
            assertEquals(3, BoatParts.options(type, BoatPart.Flag).size)
            assertEquals(type.locs, BoatParts.baseLook(type).locs)
            val stats = BoatParts.baseLook(type).stats
            assertEquals(BoatType.WOODEN_HULL_SPEED, stats.baseSpeed)
            assertEquals(BoatType.BASE_ACCELERATION, stats.acceleration)
            assertTrue(stats.hitpoints > 0)
            for (helm in BoatParts.helmLocs(type)) {
                assertTrue(ServerCacheManager.getObject("${helm}_idle".asRSCM(RSCMType.LOC)) != null)
            }
        }
        assertTrue(BoatParts.options(BoatType.Raft, BoatPart.Keel).isEmpty())
        assertTrue(BoatParts.options(BoatType.Raft, BoatPart.Trim).isEmpty())
        assertEquals(7, BoatParts.options(BoatType.Skiff, BoatPart.Keel).size)
        assertEquals("Wooden base", BoatParts.options(BoatType.Raft, BoatPart.Hull)[0].name)
        // The Wiki's hulls: a skiff's teak hull is 2 tiles a tick, its rosewood 3 with HP 180.
        val skiffHulls = BoatParts.options(BoatType.Skiff, BoatPart.Hull)
        assertEquals(listOf(1 to 1, 20 to 8, 31 to 23, 48 to 41, 67 to 59, 81 to 75, 93 to 84), skiffHulls.map { it.sailingLevel to it.constructionLevel })
    }

    @Test
    fun GameTestState.`a better hull is built from the schematics board and the boat is shown with it`() =
        runPartsTest(BoatType.Skiff) { boats ->
            val boat = enterShipyard(boats)
            val teak = BoatParts.options(BoatType.Skiff, BoatPart.Hull)[2]
            openSchematics()
            assertEquals(0, player.vars["varbit.sailing_boat_customisation_type"])

            // Too low a level: refused with the levels needed.
            give(teak)
            trigger(teak.row)
            advance(1)
            assertEquals(0, BoatParts.value(player, 1, BoatPart.Hull))
            assertTrue(player.ui.containsModal(CUSTOMISATION))

            player.setBaseLevel("stat.sailing", 99)
            player.setCurrentLevel("stat.sailing", 99)
            player.setBaseLevel("stat.construction", 99)
            player.setCurrentLevel("stat.construction", 99)
            val xp = player.statMap.getXP("stat.construction")
            trigger(teak.row)
            advanceUntil({ player.ui.containsModal("interface.messagebox") || player.activeCoroutine == null || boats.boatOf(player) !== boat }, timeoutTicks = 3)
            assertEquals(2, BoatParts.value(player, 1, BoatPart.Hull))
            // The unpainted trim follows the hull.
            assertEquals(2, BoatParts.value(player, 1, BoatPart.Trim))
            assertTrue(teak.materials.none { (obj, _) -> player.inv.indices.any { player.inv[it]?.id == obj } })
            advance(5)
            assertEquals(xp + 345, player.statMap.getXP("stat.construction"))
            assertTrue(player.ui.containsModal("interface.messagebox"))
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.messagebox:continue", -1))
            advance(1)
            val shown = checkNotNull(boats.boatOf(player))
            assertTrue(shown !== boat)
            assertTrue(shown.inShipyard)
            assertEquals(256, shown.motion.baseSpeed)
            assertEquals(2, player.vars["varbit.sailing_sidepanel_facility_hull"])
            assertEquals(256, player.vars["varbit.sailing_sidepanel_boat_basespeed"])
            // The trim's loc follows the hull's tier on deck.
            val trim = BoatParts.options(BoatType.Skiff, BoatPart.Trim)[2].loc!!.loc
            assertTrue(shown.entity.deckLocs.any { it.id == trim })

            // Building it again is refused.
            openSchematics()
            give(teak)
            trigger(teak.row)
            advance(1)
            assertEquals(2, BoatParts.value(player, 1, BoatPart.Hull))
            assertTrue(teak.materials.all { (obj, _) -> player.inv.indices.any { player.inv[it]?.id == obj } })
        }

    @Test
    fun GameTestState.`better sails, a helm and a keel change the deck, and a flag keeps its fabric`() =
        runPartsTest(BoatType.Skiff) { boats ->
            enterShipyard(boats)
            player.setBaseLevel("stat.sailing", 99)
            player.setCurrentLevel("stat.sailing", 99)
            player.setBaseLevel("stat.construction", 99)
            player.setCurrentLevel("stat.construction", 99)
            val sails = BoatParts.options(BoatType.Skiff, BoatPart.Sails)[2]
            val helm = BoatParts.options(BoatType.Skiff, BoatPart.Helm)[1]
            val keel = BoatParts.options(BoatType.Skiff, BoatPart.Keel)[1]
            val flag = BoatParts.options(BoatType.Skiff, BoatPart.Flag)[0]
            for (option in listOf(sails, helm, keel, flag)) {
                openSchematics()
                give(option)
                trigger(option.row)
                advanceUntil({ BoatParts.built(player, 1, BoatType.Skiff, option.part)?.row == option.row }, timeoutTicks = 3)
                advanceUntil({ player.ui.containsModal("interface.messagebox") }, timeoutTicks = 8)
                player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.messagebox:continue", -1))
                advance(1)
            }
            val look = BoatParts.look(player, 1, BoatType.Skiff)
            val names = look.locs.map { it.loc }
            assertTrue("loc.sailing_boat_sail_kandarin_2x5_canvas" in names)
            assertTrue(sails.loc!!.loc.asLocName() in names)
            assertTrue(helm.loc!!.loc.asLocName() in names)
            assertTrue(keel.loc!!.loc.asLocName() in names)
            assertTrue(flag.loc!!.loc.asLocName() in names)
            assertEquals(flag.order, BoatParts.value(player, 1, BoatPart.Flag))
            // The flag's fabric roll is kept.
            val fabric = flag.materials.first { it.first in BoatParts.KEPT_MATERIALS }.first
            assertTrue(player.inv.indices.any { player.inv[it]?.id == fabric })
            assertTrue(look.stats.acceleration >= BoatType.BASE_ACCELERATION)
        }

    @Test
    fun GameTestState.`the eternal brazier needs its lost schematic`() =
        runPartsTest(BoatType.Raft) { boats ->
            enterShipyard(boats)
            player.setBaseLevel("stat.sailing", 99)
            player.setCurrentLevel("stat.sailing", 99)
            player.setBaseLevel("stat.construction", 99)
            player.setCurrentLevel("stat.construction", 99)
            val brazier = BoatParts.options(BoatType.Raft, BoatPart.Brazier)[0]
            openSchematics()
            give(brazier)
            trigger(brazier.row)
            advance(1)
            assertEquals(0, BoatParts.value(player, 1, BoatPart.Brazier))

            VarPlayerIntMapSetter.set(player, "varbit.lost_schematic_eternal_brazier", 1)
            trigger(brazier.row)
            advanceUntil({ BoatParts.value(player, 1, BoatPart.Brazier) == 1 }, timeoutTicks = 3)
            advance(6)
            assertEquals(1, player.vars["varbit.sailing_sidepanel_facility_brazier"])
        }

    @Test
    fun GameTestState.`a rosewood hull needs its lost schematic read first`() =
        runPartsTest(BoatType.Raft) { boats ->
            enterShipyard(boats)
            player.setBaseLevel("stat.sailing", 99)
            player.setCurrentLevel("stat.sailing", 99)
            player.setBaseLevel("stat.construction", 99)
            player.setCurrentLevel("stat.construction", 99)
            val rosewood = BoatParts.options(BoatType.Raft, BoatPart.Hull).first { LostSchematics.forRow(it.row) != null }
            val schematic = checkNotNull(LostSchematics.forRow(rosewood.row))
            assertEquals("obj.lost_schematic_rosewood_hull", schematic.obj)
            openSchematics()
            give(rosewood)
            // The client's message log clears each tick, so it's read as the refusal is sent.
            client.mapOf(MessageGame::message)
            trigger(rosewood.row)
            val refused = client.mapOf(MessageGame::message)
            advance(1)
            assertEquals(0, BoatParts.value(player, 1, BoatPart.Hull))
            assertTrue(LostSchematics.NOT_READ in refused) { refused.toString() }
            assertTrue(rosewood.materials.all { (obj, _) -> player.inv.indices.any { player.inv[it]?.id == obj } })

            VarPlayerIntMapSetter.set(player, schematic.varbit, 1)
            trigger(rosewood.row)
            advanceUntil({ BoatParts.value(player, 1, BoatPart.Hull) == rosewood.index }, timeoutTicks = 3)
        }

    @Test
    fun GameTestState.`a boat with a better helm is still steered from it at sea`() =
        runPartsTest(BoatType.Raft) { boats ->
            val helm = BoatParts.options(BoatType.Raft, BoatPart.Helm)[2]
            val hull = BoatParts.options(BoatType.Raft, BoatPart.Hull)[4]
            BoatParts.build(player, 1, helm)
            BoatParts.build(player, 1, hull)
            val gangplank = placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim")
            player.opLoc1(gangplank)
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            val boat = checkNotNull(boats.boatOf(player))
            assertEquals(320, boat.motion.baseSpeed)
            val name = helm.loc!!.loc.asLocName()
            val idle = checkNotNull(ServerCacheManager.getObject("${name}_idle".asRSCM(RSCMType.LOC)))
            val deck = boat.deck(BoatType.Raft.helm)
            val loc = checkNotNull(findLoc(deck, ServerCacheManager.getObject(name.asRSCM(RSCMType.LOC))!!) ?: findLoc(deck, idle))
            player.opLoc1(org.rsmod.game.loc.BoundLocInfo(loc, idle))
            advanceUntil({ boat.helmPlayer === player }, timeoutTicks = 10)
        }

    private fun Int.asLocName(): String = dev.openrune.rscm.RSCM.getReverseMapping(RSCMType.LOC, this)

    private fun GameTestScope.give(option: PartOption) {
        player.clearInv()
        var slot = 0
        for ((obj, count) in option.materials) {
            if (ServerCacheManager.getItem(obj)!!.isStackable) {
                player.inv[slot++] = InvObj(obj, count)
            } else {
                repeat(count) { player.inv[slot++] = InvObj(obj, 1) }
            }
        }
    }

    private fun GameTestScope.openSchematics() {
        player.opLoc1(placeMapLoc(ARRIVAL.translate(0, -2), "loc.sailing_shipyard_schematics"))
        advanceUntil({ player.ui.containsModal(CUSTOMISATION) }, timeoutTicks = 10)
    }

    private fun GameTestScope.trigger(row: Int) {
        val component = ServerCacheManager.fromComponent("component.sailing_customisation:facility_click_layer")
        player.withProtectedAccessBeside { eventBus.publish(this, IfOverlayScriptTrigger(component, 0, null, 0, listOf(row, 0))) }
    }

    private fun GameTestScope.enterShipyard(boats: SailingBoats): Boat {
        val shipwright = spawnNpc(port.landing.translate(1, 0), ServerCacheManager.getNpc(SHIPWRIGHT.asRSCM(RSCMType.NPC))!!)
        player.opNpc4(shipwright)
        advanceUntil({ player.ui.containsModal("interface.sailing_boat_selection") }, timeoutTicks = 10)
        player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.sailing_boat_selection:boats_click_layer", 1))
        advanceUntil({ boats.boatOf(player)?.inShipyard == true }, timeoutTicks = 10)
        advanceUntil({ player.activeCoroutine == null }, timeoutTicks = 5)
        return checkNotNull(boats.boatOf(player))
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright(SHIPWRIGHT))

    private fun GameTestState.runPartsTest(type: BoatType, body: GameTestScope.(SailingBoats) -> Unit) =
        runInjectedGameTest(
            SailingBoats::class,
            null,
            SailingScript::class,
            CargoHoldScript::class,
            ShipyardScript::class,
        ) { boats ->
            for (tile in listOf(port.landing, port.landing.translate(1, 0), port.gangplank, ARRIVAL, ARRIVAL.translate(0, -2))) {
                allocZoneCollision(tile)
            }
            for (dx in -32..32 step 8) {
                for (dz in -32..32 step 8) {
                    allocZoneCollision(CoordGrid(2091 + dx, 2724 + dz, 0))
                    allocZoneCollision(port.gangplank.translate(dx, dz))
                }
            }
            VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", QuestRow.getRow("dbrow.quest_pandemonium").endstate)
            player.placeAt(port.landing)
            PlayerBoats.add(player, 1, type, port)
            player.clearInv()
            body(boats)
        }

    private companion object {
        const val SHIPWRIGHT = "npc.sailing_shipwright_port_sarim"
        const val CUSTOMISATION = "interface.sailing_customisation"
        val ARRIVAL = CoordGrid(2084, 2730, 0)
    }
}
