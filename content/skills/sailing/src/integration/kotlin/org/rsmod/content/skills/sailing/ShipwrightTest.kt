@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.ui.IfOverlayScriptTrigger
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.QuestRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.interfaces.omnishop.OmnishopScript
import org.rsmod.content.skills.sailing.BoatEmporium.openEmporium
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.ShipwrightScript
import org.rsmod.content.skills.sailing.scripts.ShipyardScript
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class ShipwrightTest {
    @Test
    fun GameTestState.`the boat emporium moors a bought skiff at the shipwright's port`() =
        runShipwrightTest {
            player.inv[0] = InvObj(COINS.asRSCM(RSCMType.OBJ), 20_000)

            // Below Sailing 15 the skiff isn't sold.
            player.setBaseLevel("stat.sailing", 14)
            openShop()
            buy(SKIFF)
            advance(2)
            assertNull(PlayerBoats.get(player, 1))
            assertEquals(20_000, player.inv[0]?.count)

            player.setBaseLevel("stat.sailing", 15)
            player.setCurrentLevel("stat.sailing", 15)
            openShop()
            buy(SKIFF)
            advanceUntil({ PlayerBoats.get(player, 1) != null }, timeoutTicks = 5)
            val boat = checkNotNull(PlayerBoats.get(player, 1))
            assertEquals(BoatType.Skiff, boat.type)
            assertEquals(port.portId, boat.portId)
            assertEquals(255, player.vars["varbit.sailing_boat_1_bottle_previous_port"])
            assertEquals(20_000 - 15_000, player.inv[0]?.count)
            assertFalse(player.ui.containsModal("interface.omnishop_main"))
        }

    @Test
    fun GameTestState.`a port wizard recovers a lost boat for its fee from the bank`() =
        runShipwrightTest {
            PlayerBoats.add(player, 1, BoatType.Raft, port)
            PlayerBoats.markLost(player, 1)
            VarPlayerIntMapSetter.set(player, "varbit.boat_retrieve_cost_warning_dismissed", 1)
            val bank = player.invMap.getOrPut("inv.bank")
            bank[0] = InvObj(COINS.asRSCM(RSCMType.OBJ), 1_000)

            player.opNpc5(shipwright())
            advanceUntil({ player.ui.containsModal("interface.sailing_boat_selection") }, timeoutTicks = 10)
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput(SELECTION_BOATS, 1))
            advanceUntil({ PlayerBoats.get(player, 1)?.isLost == false }, timeoutTicks = 5)

            assertEquals(port.portId, PlayerBoats.get(player, 1)?.portId)
            // The raft's retrieval cost: 250 coins.
            assertEquals(750, bank[0]?.count)
            advanceUntil({ npcs().any { it.type.internalName in PORT_WIZARDS } }, timeoutTicks = 5)
            advanceUntil({ player.ui.containsModal("interface.chat_left") }, timeoutTicks = 8)
            advance(10)
            assertTrue(npcs().none { it.type.internalName in PORT_WIZARDS })
        }

    @Test
    fun GameTestState.`recovering a skiff with a teak hull costs more than its wooden fee`() =
        runShipwrightTest {
            PlayerBoats.add(player, 1, BoatType.Skiff, port)
            BoatParts.build(player, 1, BoatParts.options(BoatType.Skiff, BoatPart.Hull)[2])
            PlayerBoats.markLost(player, 1)
            VarPlayerIntMapSetter.set(player, "varbit.boat_retrieve_cost_warning_dismissed", 1)
            val bank = player.invMap.getOrPut("inv.bank")
            bank[0] = InvObj(COINS.asRSCM(RSCMType.OBJ), 5_000)

            player.opNpc5(shipwright())
            advanceUntil({ player.ui.containsModal("interface.sailing_boat_selection") }, timeoutTicks = 10)
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput(SELECTION_BOATS, 1))
            advanceUntil({ PlayerBoats.get(player, 1)?.isLost == false }, timeoutTicks = 5)

            // A wooden skiff's 3,750 coins, and 5% more for each of teak's two tiers above it.
            assertEquals(5_000 - 4_125, bank[0]?.count)
        }

    @Test
    fun GameTestState.`a boat already at the port isn't recovered`() =
        runShipwrightTest {
            PlayerBoats.add(player, 1, BoatType.Raft, port)
            player.inv[0] = InvObj(COINS.asRSCM(RSCMType.OBJ), 1_000)
            player.opNpc5(shipwright())
            advanceUntil({ player.ui.containsModal("interface.sailing_boat_selection") }, timeoutTicks = 10)
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput(SELECTION_BOATS, 1))
            advance(5)
            assertEquals(1_000, player.inv[0]?.count)
            assertTrue(npcs().none { it.type.internalName in PORT_WIZARDS })
        }

    @Test
    fun GameTestState.`a shipwright breaks a boat up into scrap`() =
        runShipwrightTest {
            PlayerBoats.add(player, 1, BoatType.Skiff, port)
            CargoHold.inventory(player, 1)[0] = InvObj("obj.raw_shark".asRSCM(RSCMType.OBJ), 3)

            player.opNpc1(shipwright())
            continueChat()
            choose(4)
            continueChat()
            continueChat()
            advanceUntil({ player.ui.containsModal("interface.sailing_boat_selection") }, timeoutTicks = 10)
            assertEquals(9, player.vars["varbit.sailing_boat_selection_type"])
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput(SELECTION_BOATS, 1))
            // With cargo aboard, the shipwright warns first.
            continueChat()
            choose(1)
            advanceUntil({ PlayerBoats.get(player, 1) == null }, timeoutTicks = 5)
            assertEquals(0, player.vars["varbit.sailing_boat_1_type"])
            assertNull(CargoHold.inventory(player, 1)[0])
        }

    @Test
    fun GameTestState.`a shipwright at a port above the player's level won't sell boats`() =
        runShipwrightTest(shipwright = "npc.sailing_shipwright_port_khazard") {
            player.opNpc3(shipwright())
            advanceUntil({ player.ui.containsModal("interface.chat_left") }, timeoutTicks = 10)
            assertFalse(player.ui.containsModal("interface.omnishop_main"))
        }

    @Test
    fun GameTestState.`a shipwright won't help before pandemonium`() =
        runShipwrightTest(pandemonium = false) {
            player.opNpc1(shipwright())
            advanceUntil({ player.ui.containsModal("interface.chat_left") }, timeoutTicks = 10)
            assertFalse(player.ui.containsModal("interface.omnishop_main"))
        }

    /* Helpers */

    private lateinit var shipwrightName: String

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright(shipwrightName))

    private var spawned: Npc? = null

    private fun GameTestScope.shipwright(): Npc =
        spawned ?: spawnNpc(port.landing.translate(1, 0), checkNotNull(ServerCacheManager.getNpc(shipwrightName.asRSCM(RSCMType.NPC)))).also {
            spawned = it
        }

    private fun GameTestScope.npcs(): List<Npc> =
        npcRepo.findAll(org.rsmod.map.zone.ZoneKey.from(player.coords), 1).toList()

    private fun GameTestScope.openShop() {
        player.withProtectedAccess { openEmporium(port) }
        advanceUntil({ player.ui.containsModal("interface.omnishop_main") }, timeoutTicks = 5)
    }

    private fun GameTestScope.buy(index: Int) {
        val component = ServerCacheManager.fromComponent("component.omnishop_main:trigger_buy")
        val shop = BoatEmporium.SHOP.asRSCM(RSCMType.DBROW)
        player.withProtectedAccessBeside {
            eventBus.publish(this, IfOverlayScriptTrigger(component, -1, null, 0, listOf(shop, index, 1)))
        }
    }

    /** Continues whichever chat box is open. */
    private fun GameTestScope.continueChat() {
        val boxes =
            listOf(
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
                "interface.messagebox" to "component.messagebox:continue",
            )
        advanceUntil({ boxes.any { player.ui.containsModal(it.first) } }, timeoutTicks = 10)
        val (_, component) = boxes.first { player.ui.containsModal(it.first) }
        player.activeCoroutine?.resumeWith(ResumePauseButtonInput(component, -1))
        advance(1)
    }

    private fun GameTestScope.choose(option: Int) {
        advanceUntil({ player.ui.containsModal("interface.chatmenu") }, timeoutTicks = 10)
        player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.chatmenu:options", option))
        advance(1)
    }

    private fun GameTestState.runShipwrightTest(
        shipwright: String = "npc.sailing_shipwright_port_sarim",
        pandemonium: Boolean = true,
        body: GameTestScope.() -> Unit,
    ) {
        shipwrightName = shipwright
        spawned = null
        runInjectedGameTest(
            SailingBoats::class,
            null,
            SailingScript::class,
            ShipyardScript::class,
            ShipwrightScript::class,
            OmnishopScript::class,
        ) { _ ->
            allocZoneCollision(port.landing)
            allocZoneCollision(port.landing.translate(1, 0))
            if (pandemonium) {
                VarPlayerIntMapSetter.set(
                    player,
                    "varbit.sailing_intro",
                    QuestRow.getRow("dbrow.quest_pandemonium").endstate,
                )
            }
            player.placeAt(port.landing)
            player.clearInv()
            for (slot in 1..PlayerBoats.MAX_BOATS) {
                CargoHold.inventory(player, slot).let { hold -> hold.indices.forEach { hold[it] = null } }
            }
            body()
        }
    }

    private companion object {
        const val COINS = "obj.coins"
        const val SKIFF = 1
        const val SELECTION_BOATS = "component.sailing_boat_selection:boats_click_layer"
        val PORT_WIZARDS =
            setOf("npc.sailing_port_wizard_1", "npc.sailing_port_wizard_2", "npc.sailing_port_wizard_3")
    }
}
