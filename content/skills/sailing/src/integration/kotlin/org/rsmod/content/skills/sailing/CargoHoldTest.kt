@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.util.UncheckedType
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.sailing.scripts.CargoHoldScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class CargoHoldTest {
    @Test
    fun GameTestState.`a new raft carries a basic cargo hold on its deck`() =
        runHoldTest { boats ->
            val boat = board(boats)
            val hold = holdHotspot(BoatType.Raft)
            assertTrue(BoatFacilities.cargoCapacity(player, 1, BoatType.Raft) > 0)
            assertNotNull(findLoc(boat.deck(hold.first.tile), hold.second))
            assertTrue(BoatNames.of(player, 1) != BoatNames.UNNAMED)
        }

    @Test
    fun GameTestState.`deposit-all stores cargo and leaves anything the hold won't take`() =
        runHoldTest { boats ->
            val boat = board(boats)
            player.inv[0] = InvObj(RAW_SHRIMPS, 1)
            player.inv[1] = InvObj(RAW_SHRIMPS, 1)
            player.inv[2] = InvObj(COINS, 500)
            player.inv[3] = InvObj(STEEL_CANNONBALL, 20)

            player.opLoc2(holdLoc(boat))
            advanceUntil({ player.inv[0] == null }, timeoutTicks = 10)

            val hold = CargoHold.inventory(player, 1)
            assertEquals(2, hold.indices.count { hold[it]?.id == RAW_SHRIMPS })
            assertEquals(20, hold.indices.sumOf { hold[it]?.takeIf { obj -> obj.id == STEEL_CANNONBALL }?.count ?: 0 })
            assertEquals(COINS, player.inv[2]?.id)
        }

    @Test
    fun GameTestState.`the hold opens and items move both ways`() =
        runHoldTest { boats ->
            val boat = board(boats)
            player.inv[0] = InvObj(RAW_SHRIMPS, 1)
            player.inv[1] = InvObj(RAW_SHRIMPS, 1)
            player.inv[2] = InvObj(RAW_SHRIMPS, 1)

            player.opLoc1(holdLoc(boat))
            advanceUntil({ player.ui.containsModal("interface.sailing_boat_cargohold") }, timeoutTicks = 10)
            assertEquals(963, player.vars["varp.sailing_boat_cargohold_inv"])

            val side = ServerCacheManager.fromComponent("component.sailing_boat_cargohold_side:items")
            player.ifButton(side, comsub = 0, op = IfButtonOp.Op6)
            advance(1)
            val hold = CargoHold.inventory(player, 1)
            assertEquals(3, hold.indices.count { hold[it]?.id == RAW_SHRIMPS })
            assertEquals(0, player.inv.indices.count { player.inv[it] != null })

            val main = ServerCacheManager.fromComponent("component.sailing_boat_cargohold:items")
            player.ifButton(main, comsub = 0, op = IfButtonOp.Op2)
            advance(1)
            assertEquals(2, hold.indices.count { hold[it]?.id == RAW_SHRIMPS })
            assertEquals(1, player.inv.indices.count { player.inv[it]?.id == RAW_SHRIMPS })
        }

    @Test
    fun GameTestState.`a withdrawal stops at the stack limit and leaves the rest in the hold`() =
        runHoldTest { boats ->
            val boat = board(boats)
            val hold = CargoHold.inventory(player, 1)
            hold[0] = InvObj(STEEL_CANNONBALL, 20)
            player.inv[0] = InvObj(STEEL_CANNONBALL, Int.MAX_VALUE - 5)

            player.opLoc1(holdLoc(boat))
            advanceUntil({ player.ui.containsModal("interface.sailing_boat_cargohold") }, timeoutTicks = 10)
            val main = ServerCacheManager.fromComponent("component.sailing_boat_cargohold:items")
            player.ifButton(main, comsub = 0, op = IfButtonOp.Op6)
            advance(1)

            assertEquals(Int.MAX_VALUE, player.inv[0]?.count)
            assertEquals(1, player.inv.indices.count { player.inv[it] != null })
            assertEquals(15, hold[0]?.count)
        }

    @Test
    fun GameTestState.`a full hold turns away more`() =
        runHoldTest { boats ->
            val boat = board(boats)
            val hold = CargoHold.inventory(player, 1)
            val capacity = BoatFacilities.cargoCapacity(player, 1, BoatType.Raft)
            for (slot in 0 until capacity) {
                hold[slot] = InvObj(RAW_SHRIMPS, 1)
            }
            player.inv[0] = InvObj(RAW_SHRIMPS, 1)
            player.opLoc2(holdLoc(boat))
            advanceUntil({ "Your cargo hold is full." in client.mapOf(MessageGame::message) }, timeoutTicks = 10)
            assertEquals(RAW_SHRIMPS, player.inv[0]?.id)
            assertEquals(null, hold[capacity])
        }

    @Test
    fun GameTestState.`tools can be taken on a world that counts the quests as done`() =
        runHoldTest { boats ->
            openHold(board(boats))
            withPolicy(QuestRequirementMode.AssumeCompleted) {
                assertEquals(0, player.vars["varbit.sailing_intro"])
                for (tool in Tool.entries) {
                    takeTool(tool)
                    assertTrue(tool.give.all { it in player.inv }) { "Not taken: $tool" }
                }
            }
        }

    @Test
    fun GameTestState.`tools stay locked until their quest stage where progress counts`() =
        runHoldTest { boats ->
            openHold(board(boats))
            withPolicy(QuestRequirementMode.RespectProgress) {
                VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", 49)
                takeTool(Tool.Spyglass)
                assertFalse(SPYGLASS in player.inv)

                VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", 50)
                takeTool(Tool.Spyglass)
                assertTrue(SPYGLASS in player.inv)

                takeTool(Tool.CurrentDuck)
                assertFalse(Tool.CurrentDuck.give.any { it in player.inv })
            }
        }

    @Test
    fun GameTestState.`a tool the client wouldn't show stays in the inventory`() =
        runHoldTest { boats ->
            val boat = board(boats)
            withPolicy(QuestRequirementMode.AssumeCompleted) {
                VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", 0)
                player.inv[0] = InvObj(SPYGLASS, 1)
                openHold(boat)
                assertFalse(offersFirst())
                depositFirst()
                assertTrue(SPYGLASS in player.inv)

                val all = ServerCacheManager.fromComponent("component.sailing_boat_cargohold:depositall_inventory")
                player.ifButton(all, comsub = -1, op = IfButtonOp.Op1)
                advance(1)
                assertTrue(SPYGLASS in player.inv)
            }
        }

    @Test
    fun GameTestState.`a deposited tool can be taken back in every quest mode`() =
        runHoldTest { boats ->
            val boat = board(boats)
            VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", 50)
            player.inv[0] = InvObj(SPYGLASS, 1)
            openHold(boat)
            assertTrue(offersFirst())
            for (mode in listOf(QuestRequirementMode.AssumeCompleted, QuestRequirementMode.RespectProgress)) {
                withPolicy(mode) {
                    depositFirst()
                    assertFalse(SPYGLASS in player.inv)

                    takeTool(Tool.Spyglass)
                    assertTrue(SPYGLASS in player.inv)
                }
            }
        }

    private fun withPolicy(mode: QuestRequirementMode, body: () -> Unit) {
        val previous = QuestRequirements.activePolicy()
        try {
            QuestRequirements.install(QuestRequirementPolicy(mode))
            body()
        } finally {
            QuestRequirements.install(previous)
        }
    }

    private fun GameTestScope.takeTool(tool: Tool) {
        val tools = ServerCacheManager.fromComponent("component.sailing_boat_cargohold:tools")
        player.ifButton(tools, comsub = tool.slot, op = IfButtonOp.Op1)
        advance(1)
    }

    private fun GameTestScope.depositFirst() {
        val side = ServerCacheManager.fromComponent("component.sailing_boat_cargohold_side:items")
        player.ifButton(side, comsub = 0, op = IfButtonOp.Op2)
        advance(1)
    }

    /** Whether the side panel lets the player deposit the first inventory slot. */
    private fun GameTestScope.offersFirst(): Boolean = (player.vars["varp.sailing_boat_cargohold_side_whitelist"] and 1) != 0

    private fun GameTestScope.openHold(boat: Boat) {
        player.opLoc1(holdLoc(boat))
        advanceUntil({ player.ui.containsModal("interface.sailing_boat_cargohold") }, timeoutTicks = 10)
    }

    private fun GameTestScope.holdHotspot(type: BoatType) =
        BoatFacilities.built(player, 1, type).entries.first { it.value.isCargoHold }.let { (hotspot, facility) ->
            hotspot to checkNotNull(ServerCacheManager.getObject(facility.loc))
        }

    private fun GameTestScope.holdLoc(boat: Boat): BoundLocInfo {
        val (hotspot, type) = holdHotspot(boat.type)
        val loc = checkNotNull(findLoc(boat.deck(hotspot.tile), type)) { "No cargo hold on the deck" }
        return BoundLocInfo(loc, type)
    }

    private fun GameTestScope.board(boats: SailingBoats): Boat {
        player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
        advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
        return checkNotNull(boats.boatOf(player))
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))

    private fun GameTestState.runHoldTest(body: GameTestScope.(SailingBoats) -> Unit) =
        runInjectedGameTest(SailingBoats::class, null, SailingScript::class, CargoHoldScript::class) { boats ->
            boats.sailable = SailableCheck { _, _, level -> level == 0 }
            for (tile in listOf(port.landing, port.gangplank)) {
                allocZoneCollision(tile)
            }
            val mooring = port.mooring(BoatType.Raft)
            val x = mooring.fineX shr 7
            val z = mooring.fineZ shr 7
            for (dx in -32..32 step 8) {
                for (dz in -32..32 step 8) {
                    allocZoneCollision(CoordGrid(x + dx, z + dz, 0))
                }
            }
            player.placeAt(port.landing)
            PlayerBoats.add(player, 1, BoatType.Raft, port)
            CargoHold.inventory(player, 1).let { hold -> hold.indices.forEach { hold[it] = null } }
            player.clearInv()
            body(boats)
        }

    private companion object {
        const val SPYGLASS = "obj.sailing_charting_spyglass"
        const val RAW_SHRIMPS = 317
        const val COINS = 995
        const val STEEL_CANNONBALL = 2
    }
}
