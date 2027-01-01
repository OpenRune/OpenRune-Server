@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.types.util.UncheckedType
import jakarta.inject.Inject
import kotlin.random.Random
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.table.QuestRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.hazards.Hazard
import org.rsmod.content.skills.sailing.hazards.HazardWaters
import org.rsmod.content.skills.sailing.hazards.SeaHazards
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.SeaHazardsScript
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class StormySeasTest {
    @Test
    fun GameTestState.`lightning strikes the deck on the tick the storm damages the boat`() =
        runInjectedGameTest(StormSeas::class, null, SailingScript::class, SeaHazardsScript::class) { seas ->
            VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", QuestRow.getRow("dbrow.quest_pandemonium").endstate)
            val boat = board(seas.boats)
            val hp = seas.hitpoints.current(boat)
            val (zoneX, zoneZ) = HazardWaters.zonesOf(Hazard.Stormy).sortedWith(compareBy({ it.first }, { it.second })).first()
            boat.motion.fineX = (zoneX * 8 + 4) * BoatMotion.FINE_PER_TILE
            boat.motion.fineZ = (zoneZ * 8 + 4) * BoatMotion.FINE_PER_TILE
            seas.hazards.random = LastTile
            fun strikes() =
                boat.type.walkable.map { tile ->
                    seas.npcRepo.findAll(boat.deck(tile)).count { it.type.internalName == LIGHTNING }
                }

            advance(SeaHazards.STORM_TICKS)
            assertEquals(hp, seas.hitpoints.current(boat))
            assertEquals(listOf(0, 0, 0), strikes())

            advance(1)
            assertEquals(hp - 10, seas.hitpoints.current(boat))
            assertTrue(SeaHazards.STORMY in client.mapOf(MessageGame::message))
            assertEquals(listOf(0, 0, 1), strikes())

            advance(SeaHazards.LIGHTNING_TICKS)
            assertEquals(listOf(0, 0, 0), strikes())
        }

    private fun GameTestScope.board(boats: SailingBoats): Boat {
        boats.sailable = SailableCheck { _, _, level -> level == 0 }
        val port = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))
        for (tile in listOf(port.landing, port.gangplank)) {
            allocZoneCollision(tile)
        }
        val mooring = port.mooring(BoatType.Raft)
        for (dx in -32..32 step 8) {
            for (dz in -32..32 step 8) {
                allocZoneCollision(CoordGrid((mooring.fineX shr 7) + dx, (mooring.fineZ shr 7) + dz, 0))
            }
        }
        player.placeAt(port.landing)
        PlayerBoats.add(player, 1, BoatType.Raft, port)
        player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
        advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
        return checkNotNull(boats.boatOf(player))
    }

    /** Picks the last of whatever it's asked to pick from. */
    private object LastTile : Random() {
        override fun nextBits(bitCount: Int): Int = 0

        override fun nextInt(until: Int): Int = until - 1
    }

    private companion object {
        const val LIGHTNING = "npc.sailing_sea_stormy_lightning_strike_boat"
    }
}

class StormSeas
@Inject
constructor(
    val boats: SailingBoats,
    val hitpoints: BoatHitpoints,
    val npcRepo: NpcRepository,
    val hazards: SeaHazards,
)
