@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.util.UncheckedType
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.QuestRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.crew.Crew
import org.rsmod.content.skills.sailing.scripts.CrewScript
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class CrewTest {
    @Test
    fun GameTestState.`every crewmate's varbits, NPCs and the crew interface are in the cache`() = runGameTest {
        assertEquals(10, Crew.ALL.size)
        assertEquals(Crew.ALL.map { it.id }, (1..10).toList())
        for (crew in Crew.ALL) {
            crew.varbitMet?.let { player.vars[it] }
            player.vars[crew.varbitUnlocked]
            player.vars[crew.varbitVisibility]
            val world = npc(NPC_CREW_WORLD.getValue("${crew.key}"))
            assertTrue(world.actions.getOpOrNull(0) == "Talk-to") { crew.key }
            assertEquals(crew.name, world.name)
            // Their spots show the world form: the recruit spot until recruited, the Pandemonium after.
            crew.recruitNpc?.let { assertTrue(world.id in npc(it).multiNpc.map { id -> id.toInt() }) { it } }
            assertTrue(world.id in npc(crew.pandemoniumNpc).multiNpc.map { it.toInt() }) { crew.pandemoniumNpc }
        }
        assertNull(Crew.byKey("captain_siad").varbitMet)
        for (slot in 0 until Crew.MAX_SLOTS) {
            player.vars[Crew.slotVarbit(slot)]
            player.vars[Crew.positionVarbit(slot)]
        }
        player.vars[Crew.VARP_TEMPOROSS_KILLS]
        assertEquals("Manage-crew", npc(CrewScript.REGISTRAR_MANAGE).actions.getOpOrNull(2))
        assertEquals("Talk-to", npc("npc.capt_siad_vis").actions.getOpOrNull(0))
        for (component in listOf("crew_list", "recruits_list", "assign", "clear")) {
            ServerCacheManager.fromComponent("component.sailing_crew:$component")
        }
    }

    @Test
    fun GameTestState.`jobless jim joins the crew and heads off in search of the boat`() = runCrewTest {
        sailing(40)
        val jim = Crew.byKey("generic_1")
        val npc = spawn(checkNotNull(jim.recruitNpc))
        player.opNpc1(npc)
        talkUntilChoice()
        assertEquals(1, player.vars[checkNotNull(jim.varbitMet)])
        choose(1)
        val messages = talkUntilDone()
        assertTrue(messages.any { it.contains("You have recruited Jobless Jim as a crew member.") }) { messages.toString() }
        assertTrue(Crew.isRecruited(player, jim))
        assertEquals(jim.id, Crew.slot(player, 0))
        assertEquals(Crew.AT_PANDEMONIUM, player.vars[jim.varbitVisibility])

        // Met again before recruiting, he skips the story: here, at the Pandemonium, he's recruited.
        player.opNpc1(npc)
        continueChat()
        continueChat()
        continueChat()
        advance(2)
        assertEquals(jim.id, Crew.slot(player, 0))
    }

    @Test
    fun GameTestState.`below 40 sailing jim won't be hired yet, and ada needs 55`() = runCrewTest {
        sailing(39)
        val jim = Crew.byKey("generic_1")
        player.opNpc1(spawn(checkNotNull(jim.recruitNpc)))
        val low = talkUntilDone()
        assertTrue(Crew.NEED_40 in low) { low.toString() }
        assertFalse(Crew.isRecruited(player, jim))

        sailing(50)
        val ada = Crew.byKey("generic_2")
        player.opNpc1(spawn(ada.pandemoniumNpc, CoordGrid(3201, 3201, 0)))
        talkUntilChoice()
        choose(1)
        val refused = talkUntilDone()
        assertTrue(Crew.REQUIRE + "Level 55 Sailing." in refused) { refused.toString() }
        assertFalse(Crew.isRecruited(player, ada))
        assertTrue(Crew.hasMet(player, ada))
    }

    @Test
    fun GameTestState.`zarah needs the fremennik diaries, and a full crew sends recruits to the pandemonium`() = runCrewTest {
        sailing(99)
        val zarah = Crew.byKey("fremennik")
        assertFalse(Crew.meetsRequirements(player, zarah))
        for (diary in zarah.diaries) {
            VarPlayerIntMapSetter.set(player, diary, 1)
        }
        assertTrue(Crew.meetsRequirements(player, zarah))

        val virginia = Crew.byKey("spirit_angler")
        assertFalse(Crew.meetsRequirements(player, virginia))
        VarPlayerIntMapSetter.set(player, Crew.VARP_TEMPOROSS_KILLS, 100)
        assertTrue(Crew.meetsRequirements(player, virginia))

        // Five slots at 95, all taken: the next recruit waits at the Pandemonium.
        assertEquals(5, Crew.slotLimit(player))
        for ((slot, crew) in Crew.ALL.take(5).withIndex()) {
            VarPlayerIntMapSetter.set(player, crew.varbitUnlocked, 1)
            Crew.setSlot(player, slot, crew.id)
        }
        assertEquals(-1, Crew.recruit(player, zarah))
        assertTrue(Crew.isRecruited(player, zarah))
        assertEquals(-1, Crew.slotOf(player, zarah))
    }

    @Test
    fun GameTestState.`jenkins needs ghostspeak to be understood`() = runCrewTest {
        sailing(99)
        val jenkins = Crew.byKey("ghost_jenkins")
        Crew.refreshVisibility(player)
        assertEquals(1, player.vars[Crew.VARBIT_JENKINS_CRANDOR])
        val npc = spawn(checkNotNull(jenkins.recruitNpc))
        player.opNpc1(npc)
        talkUntilDone()
        assertFalse(Crew.hasMet(player, jenkins))

        player.worn[2] = org.rsmod.game.inv.InvObj("obj.amulet_of_ghostspeak".asRSCM(RSCMType.OBJ), 1)
        assertTrue(Crew.hearsGhosts(player))
        player.opNpc1(npc)
        talkUntilChoice()
        choose(1)
        talkUntilDone()
        assertTrue(Crew.isRecruited(player, jenkins))
        assertEquals(0, player.vars[Crew.VARBIT_JENKINS_CRANDOR])
        assertEquals(Crew.AT_PANDEMONIUM, player.vars[jenkins.varbitVisibility])
    }

    @Test
    fun GameTestState.`the crew registrar assigns and clears recruited crewmates`() = runCrewTest {
        sailing(55)
        val jim = Crew.byKey("generic_1")
        val ada = Crew.byKey("generic_2")
        VarPlayerIntMapSetter.set(player, jim.varbitUnlocked, 1)

        player.opNpc3(spawn(CrewScript.REGISTRAR_MANAGE))
        advanceUntil({ player.ui.containsModal(CrewScript.INTERFACE) }, timeoutTicks = 10)
        assertEquals(1, player.vars[CrewScript.VARBIT_BUSY])

        // Not recruited: Ada can't be assigned.
        button("recruits_list", 1)
        button("crew_list", 1)
        val refused = collect { button("assign") }
        assertTrue(CrewScript.NOT_RECRUITED in refused) { refused.toString() }
        assertEquals(0, Crew.slot(player, 1))

        button("recruits_list", 0)
        button("assign")
        assertEquals(jim.id, Crew.slot(player, 1))
        // Into another slot, he moves.
        button("crew_list", 0)
        button("assign")
        assertEquals(jim.id, Crew.slot(player, 0))
        assertEquals(0, Crew.slot(player, 1))
        // A slot above the player's level can't be filled.
        button("crew_list", 2)
        button("assign")
        assertEquals(0, Crew.slot(player, 2))
        button("crew_list", 0)
        button("clear")
        assertEquals(0, Crew.slot(player, 0))
        assertFalse(Crew.isRecruited(player, ada))
    }

    /* Helpers */

    private fun npc(name: String) = checkNotNull(ServerCacheManager.getNpc(name.asRSCM(RSCMType.NPC))) { name }

    private fun GameTestScope.spawn(name: String, at: CoordGrid = player.coords.translate(1, 0)): Npc {
        allocZoneCollision(at)
        return spawnNpc(at, npc(name))
    }

    private fun GameTestScope.button(component: String, comsub: Int? = null) {
        player.ifButton(ServerCacheManager.fromComponent("component.sailing_crew:$component"), comsub = comsub, op = IfButtonOp.Op1)
        advance(1)
    }

    private fun GameTestScope.collect(action: () -> Unit): List<String> {
        client.mapOf(MessageGame::message)
        action()
        return client.mapOf(MessageGame::message)
    }

    private val boxes =
        listOf(
            "interface.chat_left" to "component.chat_left:continue",
            "interface.chat_right" to "component.chat_right:continue",
            "interface.messagebox" to "component.messagebox:continue",
        )

    /** Every game message sent while talking, kept as it's sent since the client's log clears each tick. */
    private val heard = ArrayList<String>()

    private fun GameTestScope.hear() {
        heard += client.mapOf(MessageGame::message)
    }

    private fun GameTestScope.tick() {
        advance(1)
        hear()
    }

    private fun GameTestScope.resume(component: String, sub: Int) {
        player.activeCoroutine?.resumeWith(ResumePauseButtonInput(component, sub))
        hear()
    }

    private fun GameTestScope.continueChat() {
        advanceUntil({ hear(); boxes.any { player.ui.containsModal(it.first) } }, timeoutTicks = 10)
        val (_, component) = boxes.first { player.ui.containsModal(it.first) }
        resume(component, -1)
        tick()
    }

    private fun GameTestScope.choose(option: Int) {
        advanceUntil({ hear(); player.ui.containsModal("interface.chatmenu") }, timeoutTicks = 10)
        resume("component.chatmenu:options", option)
        tick()
    }

    /** Sets the player's Sailing level, base and current alike. */
    private fun GameTestScope.sailing(level: Int) {
        player.setBaseLevel("stat.sailing", level)
        player.setCurrentLevel("stat.sailing", level)
    }

    /** Continues every chat box until a menu of options opens. */
    private fun GameTestScope.talkUntilChoice() {
        repeat(40) {
            advanceUntil({ hear(); player.ui.containsModal("interface.chatmenu") || boxes.any { player.ui.containsModal(it.first) } }, timeoutTicks = 10)
            if (player.ui.containsModal("interface.chatmenu")) {
                return
            }
            continueChat()
        }
        error("No choice came")
    }

    /** Continues every chat box until the conversation ends, returning every game message heard. */
    private fun GameTestScope.talkUntilDone(): List<String> {
        var idle = 0
        while (idle < 8) {
            tick()
            val box = boxes.firstOrNull { player.ui.containsModal(it.first) }
            if (box != null && player.activeCoroutine != null) {
                resume(box.second, -1)
                idle = 0
            } else {
                idle++
            }
        }
        val all = heard.toList()
        heard.clear()
        return all
    }

    private fun GameTestState.runCrewTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(SailingBoats::class, null, CrewScript::class) { _ ->
            VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", QuestRow.getRow("dbrow.quest_pandemonium").endstate)
            allocZoneCollision(player.coords)
            body()
        }
}

private val NPC_CREW_WORLD: Map<String, String> =
    mapOf(
        "werewolf" to "npc.sailing_crew_werewolf_world",
        "fremennik" to "npc.sailing_crew_fremennik_world",
        "generic_1" to "npc.sailing_crew_generic_1_world",
        "generic_2" to "npc.sailing_crew_generic_2_world",
        "generic_3" to "npc.sailing_crew_generic_3_world",
        "generic_4" to "npc.sailing_crew_generic_4_world",
        "generic_5" to "npc.sailing_crew_generic_5_world",
        "captain_siad" to "npc.sailing_crew_captain_siad_world",
        "ghost_jenkins" to "npc.sailing_crew_ghost_jenkins_world",
        "spirit_angler" to "npc.sailing_crew_spirit_angler_world",
    )
