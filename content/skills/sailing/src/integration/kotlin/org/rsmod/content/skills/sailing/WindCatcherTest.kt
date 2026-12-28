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
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.TrimScript
import org.rsmod.content.skills.sailing.scripts.WindCatcherScript
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class WindCatcherTest {
    @Test
    fun GameTestState.`every catcher switches on and off and releases motes`() = runGameTest {
        for (kind in WindCatcher.KINDS) {
            assertTrue(WindCatcherScript.ACTIVATE in ops(kind.off)) { kind.off }
            assertTrue(WindCatcherScript.RELEASE in ops(kind.on) && WindCatcherScript.DEACTIVATE in ops(kind.on)) { kind.on }
        }
        assertNotNull(catcherHotspot(BoatType.Skiff))
        assertNotNull(catcherHotspot(BoatType.Sloop))
        WindCatcher.SPOTANIM_STORED.asRSCM(RSCMType.SPOTANIM)
        WindCatcher.SPOTANIM_RELEASED.asRSCM(RSCMType.SPOTANIM)
        listOf(WindCatcher.SOUND_ENABLE, WindCatcher.SOUND_DISABLE, WindCatcher.SOUND_STORE).forEach { it.asRSCM(RSCMType.SYNTH) }
    }

    @Test
    fun GameTestState.`a trim with the catcher on stores a mote, released later for a burst of speed`() =
        runInjectedGameTest(SailingBoats::class, null, SailingScript::class, TrimScript::class, WindCatcherScript::class) { boats ->
            val type = BoatType.Skiff
            val hotspot = checkNotNull(catcherHotspot(type))
            val catcher = hotspot.allowed.first(::isCatcher)
            val kind = checkNotNull(WindCatcher.kindOf(locName(catcher.loc)))
            val boat = board(boats, type) { BoatFacilities.build(player, 1, type, hotspot.id, catcher) }
            assertNotNull(findLoc(boat.deck(hotspot.tile), locType(kind.off)))

            // Activate: switched on a tick later.
            val on = advanceCollecting({ WindCatcher.isOn(player, 1) }, 10) { op(deckLoc(boat, hotspot, kind.off), WindCatcherScript.ACTIVATE) }
            assertTrue(WindCatcher.ENABLED in on) { on.toString() }
            assertEquals(1, player.vars[WindCatcher.VARBIT_ENABLED])
            advance(1)
            assertNotNull(findLoc(boat.deck(hotspot.tile), locType(kind.on)))

            // Nothing stored yet.
            val none = advanceCollecting({ false }, 10) { op(deckLoc(boat, hotspot, kind.on), WindCatcherScript.RELEASE) }
            assertTrue(WindCatcher.NO_MOTES in none) { none.toString() }

            // A trimmed gust goes into the catcher: three quarters of the XP and no burst.
            boat.helmPlayer = player
            setSail(boat)
            advanceCollecting({ boat.wind.gusting }, TrimScript.FIRST_GUST_DELAY + 2)
            val xp = player.statMap.getFineXP("stat.sailing")
            assertTrue(TrimScript.trimSails(player, boat))
            assertEquals(1, WindCatcher.motes(player, 1))
            assertEquals(1, WindCatcher.owed(player, 1))
            assertEquals(0, boat.motion.boost)
            assertFalse(boat.wind.gusting)
            assertEquals((TrimScript.TRIM_XP[0] * WindCatcher.STORED_TRIM_XP * 10).toInt(), player.statMap.getFineXP("stat.sailing") - xp)

            // Release: the burst, and the full XP owed.
            val before = player.statMap.getFineXP("stat.sailing")
            boat.helmPlayer = null
            val released = advanceCollecting({ WindCatcher.motes(player, 1) == 0 }, 10) { op(deckLoc(boat, hotspot, kind.on), WindCatcherScript.RELEASE) }
            assertTrue(WindCatcher.RELEASED in released) { released.toString() }
            assertEquals(BoatMovement.BURST_STEP, boat.motion.boost)
            assertEquals(0, WindCatcher.owed(player, 1))
            assertEquals((kind.fullXp * 10).toInt(), player.statMap.getFineXP("stat.sailing") - before)

            // A crystal mote is owed no full XP.
            assertTrue(WindCatcher.addCrystalMote(player, boat))
            assertEquals(0, WindCatcher.owed(player, 1))

            // Deactivate: switched off a tick later; the mote stays with the boat.
            val off = advanceCollecting({ !WindCatcher.isOn(player, 1) }, 10) { op(deckLoc(boat, hotspot, kind.on), WindCatcherScript.DEACTIVATE) }
            assertTrue(WindCatcher.DISABLED in off) { off.toString() }
            assertEquals(1, WindCatcher.motes(player, 1))

            // Taking the catcher off takes its motes with it.
            BoatFacilities.build(player, 1, type, hotspot.id, null)
            assertEquals(0, WindCatcher.motes(player, 1))
        }

    @Test
    fun GameTestState.`a boat bought into a destroyed boat's slot starts with an empty catcher switched off`() = runGameTest {
        val type = BoatType.Skiff
        val port = SailingPorts.all.first()
        val hotspot = checkNotNull(catcherHotspot(type))
        val catcher = hotspot.allowed.first(::isCatcher)
        PlayerBoats.add(player, 1, type, port)
        BoatFacilities.build(player, 1, type, hotspot.id, catcher)
        // Slot 1's bits: switched on, holding two motes, one of them owed full XP.
        VarPlayerIntMapSetter.set(player, WindCatcher.VARP, 0b01_10_1)
        assertTrue(WindCatcher.isOn(player, 1))
        assertEquals(2, WindCatcher.motes(player, 1))
        assertEquals(1, WindCatcher.owed(player, 1))

        PlayerBoats.remove(player, 1)
        PlayerBoats.add(player, 1, type, port)
        BoatFacilities.build(player, 1, type, hotspot.id, catcher)

        assertFalse(WindCatcher.isOn(player, 1))
        assertEquals(0, WindCatcher.motes(player, 1))
        assertEquals(0, WindCatcher.owed(player, 1))
    }

    private fun setSail(boat: Boat) {
        boat.dockedAt = null
        boat.motion.moveMode = BoatMoveMode.Full
        TrimScript.startWind(boat)
        BoatDeck.setClothOps(boat, set = true)
    }

    private fun isCatcher(facility: Facility): Boolean = WindCatcher.kindOf(locName(facility.loc)) != null

    private fun locName(id: Int): String = checkNotNull(ServerCacheManager.getObject(id)).internalName

    private fun catcherHotspot(type: BoatType): BoatHotspot? =
        BoatFacilities.hotspots(type).firstOrNull { spot -> spot.allowed.any(::isCatcher) }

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
        player.placeAt(port.landing)
        PlayerBoats.add(player, 1, type, port)
        before()
        player.opLoc1(placeMapLoc(port.gangplank, GANGPLANK))
        val messages = advanceCollecting({ player.worldEntity != null }, 10)
        return checkNotNull(boats.boatOf(player)) { "Not aboard: $messages" }
    }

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
