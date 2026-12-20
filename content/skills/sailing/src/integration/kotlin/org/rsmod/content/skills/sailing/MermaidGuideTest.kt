package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePCountDialogInput
import org.rsmod.api.player.input.ResumePObjDialogInput
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.charting.ChartingType
import org.rsmod.content.skills.sailing.scripts.MermaidGuideScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
class MermaidGuideTest {
    @Test
    fun GameTestState.`every diving task has its guide and a riddle with answers`() = runGameTest {
        val spots = Charting.spotsOf(ChartingType.MermaidGuide)
        assertTrue(spots.isNotEmpty())
        for (spot in spots) {
            val riddle = checkNotNull(spot.data.mermaid) { spot.key }
            assertTrue(riddle.guide in 1..5) { spot.key }
            assertTrue(riddle.answers.isNotEmpty() && riddle.answers.all { it.isNotEmpty() }) { spot.key }
            riddle.counts?.let { assertTrue(riddle.answers.size == it.size) { spot.key } }
        }
        val khazard = checkNotNull(Charting.spot("mermaid_guide_strait_of_khazard")?.data?.mermaid)
        assertEquals(listOf(5), khazard.counts)
    }

    @Test
    fun GameTestState.`a dive needs 38 Sailing and diving gear, and charts on the right answer`() =
        runGameTest(MermaidGuideScript::class) {
            val spot = checkNotNull(Charting.spot("mermaid_guide_kharidian_sea"))
            val riddle = checkNotNull(spot.data.mermaid)
            allocZoneCollision(riddle.at)
            val mermaid = spawnNpc(riddle.at, npcType(riddle.guide))
            player.placeAt(riddle.at.translate(1, 0))

            player.setBaseLevel("stat.sailing", 37)
            player.setCurrentLevel("stat.sailing", 37)
            dive(mermaid)
            play()
            assertFalse(Charting.isCharted(player, spot))

            player.setBaseLevel("stat.sailing", 38)
            player.setCurrentLevel("stat.sailing", 38)
            dive(mermaid)
            play()
            assertFalse(Charting.isCharted(player, spot))

            player.worn[0] = InvObj("obj.hundred_pirate_diving_helmet".asRSCM(RSCMType.OBJ), 1)
            player.worn[1] = InvObj("obj.hundred_pirate_diving_backpack".asRSCM(RSCMType.OBJ), 1)
            val xp = player.statMap.getXP("stat.sailing")
            dive(mermaid)
            // A wrong answer hears the riddle again; then willow stock.
            play(answers = listOf(1933, 9444))
            assertTrue(Charting.isCharted(player, spot))
            assertEquals(xp + 175, player.statMap.getXP("stat.sailing"))
        }

    @Test
    fun GameTestState.`a riddle with quantities needs the right count`() =
        runGameTest(MermaidGuideScript::class) {
            val spot = checkNotNull(Charting.spot("mermaid_guide_strait_of_khazard"))
            val riddle = checkNotNull(spot.data.mermaid)
            allocZoneCollision(riddle.at)
            val mermaid = spawnNpc(riddle.at, npcType(riddle.guide))
            player.placeAt(riddle.at.translate(0, 1))
            player.setBaseLevel("stat.sailing", 99)
            player.setCurrentLevel("stat.sailing", 99)
            player.worn[0] = InvObj("obj.hundred_pirate_diving_helmet".asRSCM(RSCMType.OBJ), 1)
            player.worn[1] = InvObj("obj.hundred_pirate_diving_backpack".asRSCM(RSCMType.OBJ), 1)

            dive(mermaid)
            // Cabbage seeds: four is wrong, five is right.
            play(answers = listOf(5324, 5324), counts = listOf(4, 5))
            assertTrue(Charting.isCharted(player, spot))
        }

    @Test
    fun GameTestState.`a mermaid is spoken to from the deck, within its reach`() =
        runInjectedGameTest(SailingBoats::class, null, SailingScript::class, MermaidGuideScript::class) { boats ->
            board(boats)
            val boat = checkNotNull(boats.boatOf(player))
            val root = boat.entity.deckToRoot(player.coords)
            val near = spawnNpc(root.translate(4, 0), npcType(2))
            // Talk-to: this one waits at no task, so only her greeting.
            dive(near, op = "Talk-to")
            assertTrue(player.activeCoroutine != null) { "no dialogue from the deck" }
            assertTrue(player.ui.containsModal("interface.chat_left")) { "no mermaid line" }
        }

    private fun GameTestScope.board(boats: SailingBoats) {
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
        checkNotNull(boats.boatOf(player))
    }

    private fun npcType(guide: Int) =
        checkNotNull(ServerCacheManager.getNpc(NPC_CHARTING_MERMAID_GUIDE.getValue("$guide").asRSCM(RSCMType.NPC)))

    private fun GameTestScope.dive(npc: Npc, op: String = "Dive") {
        val index =
            (0 until 5).first { npc.type.actions.getOpOrNull(it).equals(op, ignoreCase = true) } + 1
        when (index) {
            1 -> player.opNpc1(npc)
            2 -> player.opNpc2(npc)
            3 -> player.opNpc3(npc)
            4 -> player.opNpc4(npc)
            else -> player.opNpc5(npc)
        }
        advance(2)
    }

    /** Plays the dialogue to its end, giving [answers] (and [counts]) at each search in turn. */
    private fun GameTestScope.play(answers: List<Int> = emptyList(), counts: List<Int> = emptyList()) {
        var answer = 0
        var count = 0
        repeat(80) {
            val coroutine = player.activeCoroutine ?: return
            val modal =
                CONTINUES.entries.firstOrNull { player.ui.containsModal(it.key) }?.value
            when {
                coroutine.isAwaiting(ResumePObjDialogInput::class) -> {
                    val type = checkNotNull(ServerCacheManager.getItem(answers[answer++]))
                    coroutine.resumeWith(ResumePObjDialogInput(type))
                }
                coroutine.isAwaiting(ResumePCountDialogInput::class) ->
                    coroutine.resumeWith(ResumePCountDialogInput(counts[count++]))
                coroutine.isAwaiting(ResumePauseButtonInput::class) && modal != null ->
                    coroutine.resumeWith(ResumePauseButtonInput(modal, -1))
                coroutine.isAwaiting(ResumePauseButtonInput::class) &&
                    player.ui.containsModal("interface.chatmenu") ->
                    coroutine.resumeWith(ResumePauseButtonInput("component.chatmenu:options", 2))
            }
            advance(1)
        }
        error("The dialogue never ended")
    }

    private companion object {
        val CONTINUES =
            mapOf(
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
                "interface.messagebox" to "component.messagebox:continue",
                "interface.objectbox" to "component.objectbox:universe",
            )
    }
}

private val NPC_CHARTING_MERMAID_GUIDE: Map<String, String> =
    mapOf(
        "1" to "npc.sailing_charting_mermaid_guide_1",
        "2" to "npc.sailing_charting_mermaid_guide_2",
        "3" to "npc.sailing_charting_mermaid_guide_3",
        "4" to "npc.sailing_charting_mermaid_guide_4",
        "5" to "npc.sailing_charting_mermaid_guide_5",
    )
