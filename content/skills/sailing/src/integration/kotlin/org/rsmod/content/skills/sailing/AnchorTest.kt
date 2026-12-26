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
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.scripts.AnchorScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class AnchorTest {
    @Test
    fun GameTestState.`every anchor a boat can build drops and raises`() = runGameTest {
        val anchors = BoatType.entries.flatMap { type -> BoatFacilities.hotspots(type).flatMap { it.allowed } }
            .filter(BoatAnchor::isAnchor)
        assertTrue(anchors.isNotEmpty())
        for (kind in BoatAnchor.KINDS) {
            assertTrue("Drop" in ops(kind.raised)) { kind.raised }
            assertTrue("Raise" in ops(kind.lowered)) { kind.lowered }
        }
        // Skiffs and sloops have a hotspot for one; a raft doesn't.
        assertNull(anchorHotspot(BoatType.Raft))
        assertNotNull(anchorHotspot(BoatType.Skiff))
        assertNotNull(anchorHotspot(BoatType.Sloop))
    }

    @Test
    fun GameTestState.`a dropped anchor holds the boat until it's raised, and stays down with it`() =
        runInjectedGameTest(SailingBoats::class, null, SailingScript::class, AnchorScript::class) { boats ->
            val type = BoatType.entries.first { anchorHotspot(it) != null }
            val hotspot = checkNotNull(anchorHotspot(type))
            val anchor = hotspot.allowed.first(BoatAnchor::isAnchor)
            val kind = checkNotNull(BoatAnchor.kindOf(checkNotNull(ServerCacheManager.getObject(anchor.loc)).internalName))
            val boat = board(boats, type) { BoatFacilities.build(player, 1, type, hotspot.id, anchor) }

            // Drop: held at once, the lowered loc 4 ticks on; a second click is "in use".
            val dropped = advanceCollecting({ boat.motion.anchored }, 10) { op(deckLoc(boat, hotspot, kind.raised), "Drop") }
            assertTrue(AnchorScript.DROPPED in dropped) { dropped.toString() }
            assertTrue(boat.motion.anchored)
            assertTrue(BoatAnchor.isDown(player, 1))
            val again = advanceCollecting({ false }, 2) { op(deckLoc(boat, hotspot, kind.raised), "Drop") }
            assertTrue(AnchorScript.IN_USE in again) { again.toString() }
            advance(4)
            assertNotNull(findLoc(boat.deck(hotspot.tile), locType(kind.lowered)))

            // Sails set: the boat stays put, and the reminder comes once.
            boat.dockedAt = null
            boat.motion.moveMode = BoatMoveMode.Full
            val x = boat.motion.fineX
            val z = boat.motion.fineZ
            val sailing = advanceCollecting({ false }, 12)
            assertEquals(x, boat.motion.fineX)
            assertEquals(z, boat.motion.fineZ)
            assertTrue(sailing.count { it == AnchorScript.REMINDER } == 1) { sailing.toString() }
            assertEquals(1, player.vars[AnchorScript.VARBIT_REMINDER])

            // Raise: free to sail, the raised loc 3 ticks on.
            val raised = advanceCollecting({ !boat.motion.anchored }, 10) { op(deckLoc(boat, hotspot, kind.lowered), "Raise") }
            assertTrue(AnchorScript.RAISED in raised) { raised.toString() }
            advance(4)
            assertFalse(BoatAnchor.isDown(player, 1))
            assertNotNull(findLoc(boat.deck(hotspot.tile), locType(kind.raised)))
            assertTrue(boat.motion.fineX != x || boat.motion.fineZ != z) { "the boat never moved off" }

            // Left at anchor, the boat is held when it's boarded again, its anchor shown lowered.
            BoatAnchor.setDown(player, 1, true)
            assertTrue(BoatAnchor.holds(player, 1, type))
            assertEquals(kind.lowered, BoatFacilities.hotspotLoc(player, 1, type, hotspot.id, shipyard = false)?.loc)
            assertEquals(kind.raised, BoatFacilities.hotspotLoc(player, 1, type, hotspot.id, shipyard = true)?.loc)

            // Taking the anchor off the boat takes its being down with it.
            BoatFacilities.build(player, 1, type, hotspot.id, null)
            assertFalse(BoatAnchor.isDown(player, 1))
        }

    @Test
    fun GameTestState.`a boat left at anchor is boarded held, with its anchor lowered`() =
        runInjectedGameTest(SailingBoats::class, null, SailingScript::class, AnchorScript::class) { boats ->
            val hotspot = checkNotNull(anchorHotspot(BoatType.Sloop))
            val anchor = hotspot.allowed.first(BoatAnchor::isAnchor)
            val kind = checkNotNull(BoatAnchor.kindOf(checkNotNull(ServerCacheManager.getObject(anchor.loc)).internalName))
            val boat =
                board(boats, BoatType.Sloop) {
                    BoatFacilities.build(player, 1, BoatType.Sloop, hotspot.id, anchor)
                    BoatAnchor.setDown(player, 1, true)
                }
            assertTrue(boat.motion.anchored)
            assertNotNull(findLoc(boat.deck(hotspot.tile), locType(kind.lowered)))
        }

    private fun anchorHotspot(type: BoatType): BoatHotspot? =
        BoatFacilities.hotspots(type).firstOrNull { spot -> spot.allowed.any(BoatAnchor::isAnchor) }

    private fun locType(name: String) = checkNotNull(ServerCacheManager.getObject(name.asRSCM(RSCMType.LOC)))

    private fun ops(name: String): List<String?> = (0 until 5).map { locType(name).actions.getOpOrNull(it) }

    private fun GameTestScope.deckLoc(boat: Boat, hotspot: BoatHotspot, name: String): BoundLocInfo {
        val type = locType(name)
        return BoundLocInfo(checkNotNull(findLoc(boat.deck(hotspot.tile), type)) { "No $name on deck" }, type)
    }

    private fun GameTestScope.op(loc: BoundLocInfo, op: String) {
        val type = checkNotNull(ServerCacheManager.getObject(loc.id))
        when ((0 until 5).first { type.actions.getOpOrNull(it).equals(op, ignoreCase = true) } + 1) {
            1 -> player.opLoc1(loc)
            2 -> player.opLoc2(loc)
            3 -> player.opLoc3(loc)
            4 -> player.opLoc4(loc)
            else -> player.opLoc5(loc)
        }
    }

    private fun GameTestScope.board(boats: SailingBoats, type: BoatType, before: () -> Unit = {}): Boat {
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
        if (PlayerBoats.get(player, 1) == null) {
            player.placeAt(port.landing)
            PlayerBoats.add(player, 1, type, port)
        }
        before()
        val gangplank = findLoc(port.gangplank, GANGPLANK.let(::locType))
        player.opLoc1(gangplank?.let { BoundLocInfo(it, locType(GANGPLANK)) } ?: placeMapLoc(port.gangplank, GANGPLANK))
        val messages = advanceCollecting({ player.worldEntity != null }, 10)
        return checkNotNull(boats.boatOf(player)) { "Not aboard: $messages" }
    }

    /** Does [action], then advances [ticks] ticks, keeping every game message sent on the way. */
    private fun GameTestScope.advanceCollecting(done: () -> Boolean, ticks: Int, action: () -> Unit = {}): List<String> {
        val messages = ArrayList(client.mapOf(MessageGame::message))
        action()
        repeat(ticks) {
            advance(1)
            messages += client.mapOf(MessageGame::message)
            if (done()) {
                return messages
            }
        }
        return messages
    }

    private companion object {
        const val GANGPLANK = "loc.sailing_gangplank_port_sarim"
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))
}
