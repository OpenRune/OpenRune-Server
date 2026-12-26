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
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.QuestRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.other.consumables.ConsumablesModule
import org.rsmod.content.skills.sailing.scripts.BoatHpScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class BoatHpTest {
    @Test
    fun GameTestState.`a skiff takes damage on its HP bar, and repair kits mend it`() = runBoatHpTest { hp ->
        val boat = board(hp.boats, BoatType.Skiff)
        val max = hp.max(boat)
        assertTrue(max > 0)
        assertEquals(max, player.vars[BoatHitpoints.SIDEPANEL_HP])
        assertNull(hp.hpNpc(boat))
        advance(2)
        val npc = checkNotNull(hp.hpNpc(boat))
        assertEquals(boat.deck(DeckTile(3, 3)), npc.coords)

        assertEquals(max - 12, hp.damage(boat, 12))
        assertEquals(max - 12, player.vars[BoatHitpoints.SIDEPANEL_HP])
        assertEquals(max - 12, player.vars[BoatHitpoints.storedVarbit(boat.slot)])

        // An oak kit mends 10; a second straight after waits out the food delay.
        player.inv[0] = InvObj(OAK_KIT.asRSCM(RSCMType.OBJ), 1)
        player.inv[1] = InvObj(OAK_KIT.asRSCM(RSCMType.OBJ), 1)
        val messages = ArrayList<String>()
        messages += apply(OAK_KIT, 0)
        messages += apply(OAK_KIT, 1)
        assertEquals(max - 2, hp.current(boat))
        assertNull(player.inv[0])
        assertNotNull(player.inv[1])
        assertTrue(BoatHpScript.REPAIRED in messages) { messages.toString() }

        // Past the delay the next one mends it to full; full health is kept as "never damaged".
        advance(3)
        apply(OAK_KIT, 1)
        assertEquals(max, hp.current(boat))
        assertNull(player.inv[1])
        assertEquals(0, player.vars[BoatHitpoints.storedVarbit(boat.slot)])
        assertEquals(max, player.vars[BoatHitpoints.SIDEPANEL_HP])

        // Leaving takes the HP-bar NPC off the deck.
        player.opLoc1(gangplank())
        advanceUntil({ player.worldEntity == null }, timeoutTicks = 10)
        assertFalse(npc.isSlotAssigned)
        assertNull(hp.hpNpc(boat))

        // Ashore a kit does nothing.
        player.inv[0] = InvObj(KIT.asRSCM(RSCMType.OBJ), 1)
        assertTrue(BoatHpScript.NOT_ABOARD in apply(KIT, 0))
        assertNotNull(player.inv[0])
    }

    @Test
    fun GameTestState.`at 0 hitpoints the boat capsizes, back to port with its cargo lost`() = runBoatHpTest { hp ->
        val boat = board(hp.boats, BoatType.Raft)
        advance(2)
        val npc = checkNotNull(hp.hpNpc(boat))
        val max = hp.max(boat)
        player.inv[0] = InvObj(KIT.asRSCM(RSCMType.OBJ), 1)

        assertEquals(0, hp.damage(boat, max + 5))
        assertTrue(hp.isSinking(boat))
        assertEquals(0, hp.damage(boat, 5))
        advance(BoatHitpoints.RETURN_TICK - 1)
        assertNotNull(player.worldEntity)
        advance(1)
        assertNull(player.worldEntity)
        assertNull(hp.boats.boatOf(player))
        assertFalse(npc.isSlotAssigned)
        advance(1)
        assertEquals(port.landing, player.coords)
        assertTrue(BoatHitpoints.CAPSIZED in client.mapOf(MessageGame::message))
        assertNotNull(player.inv[0])
        val owned = checkNotNull(PlayerBoats.get(player, boat.slot))
        assertTrue(owned.isCapsized)
        assertEquals(0, player.vars[BoatHitpoints.storedVarbit(boat.slot)])
        // A recovered boat comes back at full health.
        assertEquals(max, hp.current(player, boat.slot, boat.type))
    }

    private fun GameTestScope.apply(kit: String, slot: Int): List<String> {
        val item = checkNotNull(ServerCacheManager.getItem(kit.asRSCM(RSCMType.OBJ)))
        val op = item.interfaceOptions.indexOfFirst { it.equals("Apply", ignoreCase = true) } + 1
        assertTrue(op > 0) { item.interfaceOptions.toString() }
        player.withProtectedAccess {
            when (op) {
                1 -> opHeld1(slot)
                2 -> opHeld2(slot)
                3 -> opHeld3(slot)
                4 -> opHeld4(slot)
                else -> opHeld5(slot)
            }
        }
        val heard = client.mapOf(MessageGame::message)
        advance(1)
        return heard + client.mapOf(MessageGame::message)
    }

    private fun locType(name: String) = checkNotNull(ServerCacheManager.getObject(name.asRSCM(RSCMType.LOC)))

    private fun GameTestScope.gangplank(): BoundLocInfo =
        findLoc(port.gangplank, locType(GANGPLANK))?.let { BoundLocInfo(it, locType(GANGPLANK)) }
            ?: placeMapLoc(port.gangplank, GANGPLANK)

    private fun GameTestScope.board(boats: SailingBoats, type: BoatType): Boat {
        boats.sailable = SailableCheck { _, _, level -> level == 0 }
        for (tile in listOf(port.landing, port.gangplank)) {
            allocZoneCollision(tile)
        }
        val mooring = port.mooring(type)
        for (dx in -40..40 step 8) {
            for (dz in -40..40 step 8) {
                allocZoneCollision(CoordGrid((mooring.fineX shr 7) + dx, (mooring.fineZ shr 7) + dz, 0))
            }
        }
        player.placeAt(port.landing)
        PlayerBoats.add(player, 1, type, port)
        player.opLoc1(gangplank())
        repeat(10) {
            advance(1)
            if (player.worldEntity != null) {
                return checkNotNull(boats.boatOf(player))
            }
        }
        error("Not aboard")
    }

    private fun GameTestState.runBoatHpTest(body: GameTestScope.(BoatHitpoints) -> Unit) =
        runInjectedGameTest(BoatHitpoints::class, ConsumablesModule(), SailingScript::class, BoatHpScript::class) { hp ->
            VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", QuestRow.getRow("dbrow.quest_pandemonium").endstate)
            body(hp)
        }

    private companion object {
        const val GANGPLANK = "loc.sailing_gangplank_port_sarim"
        const val KIT = "obj.boat_repair_kit"
        const val OAK_KIT = "obj.boat_repair_kit_oak"
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))
}
