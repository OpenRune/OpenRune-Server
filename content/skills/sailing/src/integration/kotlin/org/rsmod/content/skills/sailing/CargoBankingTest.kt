@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.QuestRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.crew.Crew
import org.rsmod.content.skills.sailing.crew.CrewDeck
import org.rsmod.content.skills.sailing.crew.Crewmate
import org.rsmod.content.skills.sailing.scripts.CrewDeckScript
import org.rsmod.content.skills.sailing.scripts.CrewScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

@Execution(ExecutionMode.SAME_THREAD)
class CargoBankingTest {
    @Test
    fun GameTestState.`saying no to banking leaves the hold and the bank as they were`() = runBankingTest { holds ->
        val jim = Crew.byKey("generic_1")
        waitWith(jim)
        bankCargo(jim, option = 2)

        assertEquals(50, holds.first.count("obj.mcannonball"))
        assertEquals(30, holds.second.count("obj.bronze_cannonball"))
        assertEquals(0, bank().count("obj.mcannonball"))
    }

    @Test
    fun GameTestState.`saying yes banks the last sailed boat's hold and keeps what can't be banked`() = runBankingTest { holds ->
        val jim = Crew.byKey("generic_1")
        waitWith(jim)
        bankCargo(jim, option = 1)

        assertEquals(0, holds.first.count("obj.mcannonball"))
        assertEquals(50, bank().count("obj.mcannonball"))
        assertEquals(1, holds.first.count(NO_BANK))
        assertEquals(0, bank().count(NO_BANK))
        assertEquals(30, holds.second.count("obj.bronze_cannonball"))
        assertEquals(0, bank().count("obj.bronze_cannonball"))
    }

    @Test
    fun GameTestState.`bank cargo follows the last sailed boat, not the first`() = runBankingTest { holds ->
        val jim = Crew.byKey("generic_1")
        waitWith(jim)
        lastSailed(2)
        bankCargo(jim, option = 1)

        assertEquals(50, holds.first.count("obj.mcannonball"))
        assertEquals(0, holds.second.count("obj.bronze_cannonball"))
        assertEquals(30, bank().count("obj.bronze_cannonball"))
    }

    @Test
    fun GameTestState.`bank cargo leaves the other boats alone when the last sailed one is elsewhere`() = runBankingTest { holds ->
        val jim = Crew.byKey("generic_1")
        waitWith(jim)
        PlayerBoats.markLost(player, 1)
        player.opNpc3(dockNpc(jim))
        advance(5)

        assertFalse(player.ui.containsModal("interface.chatmenu"))
        assertFalse(player.ui.containsModal(BoatSelection.INTERFACE))
        assertEquals(50, holds.first.count("obj.mcannonball"))
        assertEquals(30, holds.second.count("obj.bronze_cannonball"))
    }

    @Test
    fun GameTestState.`asking in conversation banks the boat chosen in the window`() = runBankingTest { holds ->
        val jim = Crew.byKey("generic_1")
        waitWith(jim)
        askAboutCargo(jim)
        chooseBoat(2)
        answer(option = 1)

        assertEquals(50, holds.first.count("obj.mcannonball"))
        assertEquals(0, holds.second.count("obj.bronze_cannonball"))
        assertEquals(30, bank().count("obj.bronze_cannonball"))
    }

    @Test
    fun GameTestState.`any crewmate on the dock can bank the boat chosen in the window`() = runBankingTest { holds ->
        val ada = Crew.byKey("generic_2")
        waitWith(ada)
        player.opNpc1(dockNpc(ada))
        chooseOption(1)
        chooseBoat(2)
        answer(option = 1)

        assertEquals(50, holds.first.count("obj.mcannonball"))
        assertEquals(0, holds.second.count("obj.bronze_cannonball"))
        assertEquals(30, bank().count("obj.bronze_cannonball"))
    }

    @Test
    fun GameTestState.`closing the window without choosing a boat banks nothing`() = runBankingTest { holds ->
        val jim = Crew.byKey("generic_1")
        waitWith(jim)
        askAboutCargo(jim)
        awaitWindow()
        player.ifClose()
        advance(2)

        assertFalse(player.ui.containsModal("interface.chatmenu"))
        assertEquals(50, holds.first.count("obj.mcannonball"))
        assertEquals(30, holds.second.count("obj.bronze_cannonball"))
        assertEquals(0, bank().count("obj.mcannonball"))
    }

    @Test
    fun GameTestState.`a dock without a deposit box banks nothing`() = runBankingTest(depositBox = false) { holds ->
        val jim = Crew.byKey("generic_1")
        waitWith(jim)
        player.opNpc3(dockNpc(jim))
        advanceUntilMessage("There's no bank deposit box at this dock for your crew to use.")

        assertEquals(50, holds.first.count("obj.mcannonball"))
        assertEquals(0, bank().count("obj.mcannonball"))
    }

    @Test
    fun GameTestState.`a crew with nobody handy enough on deck banks nothing`() = runBankingTest { holds ->
        val weak = Crew.ALL.filter { crew -> crew.deckhandiness < 2 }
        assumeTrue(weak.isNotEmpty()) { "Every crewmate has Deckhandiness 2 or more" }
        VarPlayerIntMapSetter.set(player, WHIRLPOOL_SURPRISE, 0)
        clearCrew()
        waitWith(weak.first())
        player.opNpc3(dockNpc(weak.first()))
        advanceUntilMessage("Your crew needs a Deckhandiness of at least 2 to bank your cargo.")

        assertMessageNotSent("There's no bank deposit box at this dock for your crew to use.")
        assertEquals(50, holds.first.count("obj.mcannonball"))
        assertEquals(0, bank().count("obj.mcannonball"))
    }

    @Test
    fun GameTestState.`one handy crewmate aboard is enough even when the one on the dock isn't`() = runBankingTest { holds ->
        val weak = Crew.ALL.firstOrNull { it.deckhandiness < 2 }
        val handy = Crew.ALL.firstOrNull { it.deckhandiness >= 2 }
        assumeTrue(weak != null && handy != null) { "No crewmate pair for this case" }
        VarPlayerIntMapSetter.set(player, WHIRLPOOL_SURPRISE, 0)
        clearCrew()
        waitWith(checkNotNull(weak))
        Crew.recruit(player, checkNotNull(handy))
        bankCargo(weak, option = 1)

        assertEquals(0, holds.first.count("obj.mcannonball"))
        assertEquals(50, bank().count("obj.mcannonball"))
    }

    /** Each tick drops the last one's messages, so this looks after every tick. */
    private fun GameTestScope.advanceUntilMessage(text: String) =
        advanceUntil({ text in client.mapOf(MessageGame::message) }, timeoutTicks = 5) {
            "Message not sent: $text"
        }

    private fun GameTestScope.lastSailed(boat: Int) {
        VarPlayerIntMapSetter.set(player, "varbit.sailing_last_personal_boat_boarded", boat)
    }

    private fun GameTestScope.clearCrew() {
        for (slot in 0 until Crew.MAX_SLOTS) {
            Crew.setSlot(player, slot, 0)
        }
    }

    private fun GameTestScope.awaitWindow() {
        advanceUntil({ player.ui.containsModal(BoatSelection.INTERFACE) }, timeoutTicks = 5)
        assertEquals(BoatSelectionMode.BankCargo.value, player.vars["varbit.sailing_boat_selection_type"])
    }

    private fun GameTestScope.chooseBoat(slot: Int) {
        awaitWindow()
        player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.sailing_boat_selection:boats_click_layer", slot))
    }

    private fun GameTestScope.bankCargo(crew: Crewmate, option: Int) {
        player.opNpc3(dockNpc(crew))
        answer(option)
    }

    /** Talks to [crew] on the dock up to the boat selection window. */
    private fun GameTestScope.askAboutCargo(crew: Crewmate) {
        player.opNpc1(dockNpc(crew))
        advanceUntil({ player.ui.containsModal("interface.chat_left") }, timeoutTicks = 5)
        player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.chat_left:continue", -1))
        chooseOption(1)
    }

    private fun GameTestScope.chooseOption(option: Int) {
        advanceUntil({ player.ui.containsModal("interface.chatmenu") }, timeoutTicks = 5)
        player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.chatmenu:options", option))
    }

    /** Answers the crew's yes or no, then reads what they say. */
    private fun GameTestScope.answer(option: Int) {
        chooseOption(option)
        repeat(10) {
            advance(1)
            val coroutine = player.activeCoroutine ?: return
            val input =
                when {
                    player.ui.containsModal("interface.chat_left") -> ResumePauseButtonInput("component.chat_left:continue", -1)
                    player.ui.containsModal("interface.chat_right") -> ResumePauseButtonInput("component.chat_right:continue", -1)
                    player.ui.containsModal("interface.messagebox") -> ResumePauseButtonInput("component.messagebox:continue", -1)
                    else -> null
                }
            input?.let { coroutine.resumeWith(it) }
        }
    }

    private fun GameTestScope.dockNpc(crew: Crewmate) =
        spawnNpc(port.landing.translate(1, 0), checkNotNull(ServerCacheManager.getNpc(crew.dockNpc.asRSCM(RSCMType.NPC))))

    private fun GameTestScope.waitWith(crew: Crewmate) {
        Crew.recruit(player, crew)
        VarPlayerIntMapSetter.set(player, Crew.VARBIT_ON_DOCK, crew.id)
    }

    private fun GameTestScope.bank(): Inventory = player.invMap.getOrPut("inv.bank")

    private fun GameTestState.runBankingTest(
        depositBox: Boolean = true,
        body: GameTestScope.(Pair<Inventory, Inventory>) -> Unit,
    ) =
        runInjectedGameTest(CrewDeck::class, null, SailingScript::class, CrewDeckScript::class, CrewScript::class) {
            VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", QuestRow.getRow("dbrow.quest_pandemonium").endstate)
            VarPlayerIntMapSetter.set(player, WHIRLPOOL_SURPRISE, 1)
            player.setBaseLevel("stat.sailing", 99)
            player.setCurrentLevel("stat.sailing", 99)
            allocZoneCollision(port.landing)
            if (depositBox) {
                placeMapLoc(port.landing.translate(3, 0), "loc.sarim_deposit_box")
            }
            player.placeAt(port.landing)
            PlayerBoats.add(player, 1, BoatType.Skiff, port)
            PlayerBoats.add(player, 2, BoatType.Skiff, port)
            val first = CargoHold.inventory(player, 1).also { hold -> hold.indices.forEach { hold[it] = null } }
            val second = CargoHold.inventory(player, 2).also { hold -> hold.indices.forEach { hold[it] = null } }
            first[0] = InvObj("obj.mcannonball", 50)
            first[1] = InvObj(NO_BANK, 1)
            second[0] = InvObj("obj.bronze_cannonball", 30)
            bank().indices.forEach { bank()[it] = null }
            VarPlayerIntMapSetter.set(player, "varbit.bank_capacity", 800)
            lastSailed(1)
            body(first to second)
        }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))

    private companion object {
        const val NO_BANK = "obj.sailing_bull_shark_jaw"
        const val WHIRLPOOL_SURPRISE = "varbit.sailing_sidepanel_whirlpool_surprise_active"
    }
}
