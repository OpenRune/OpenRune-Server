package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

@Execution(ExecutionMode.SAME_THREAD)
class PuzzleEventsTest {
    @Test
    fun GameTestState.`a rebuilt beehive pays once and ends the room`() = runPuzzleTest { deps ->
        openHive(deps)
        solveHive()

        click(BeekeeperRandomEvent.CONFIRM)
        click(BeekeeperRandomEvent.CONFIRM)
        repeat(2) { continueDialogue() }
        advance(ticks = 6)

        assertTrue(deps.rooms.room(player) == null)
        assertEquals(START, player.coords)
        assertEquals(1, outfitPieces())
        assertEquals(1, player.inv.count(GenieRandomEvent.LAMP))
    }

    @Test
    fun GameTestState.`a wrong beehive costs an attempt and keeps the player in the room`() =
        runPuzzleTest { deps ->
            openHive(deps)

            click(BeekeeperRandomEvent.CONFIRM)

            val room = checkNotNull(deps.rooms.room(player))
            assertEquals(BeekeeperRandomEvent.ATTEMPTS - 1, room.state)
            assertEquals(0, outfitPieces())
        }

    @Test
    fun GameTestState.`four right answers in a row give one prize`() = runPuzzleTest { deps ->
        accept(deps, "quiz_master", QuizMasterRandomEvent.INVITATION)
        advance(ticks = 5)
        assertTrue(checkNotNull(deps.rooms.room(player)).region != null)
        repeat(3) { continueDialogue() }
        val quiz = checkNotNull(deps.rooms.room(player)).state as QuizMasterRandomEvent.Quiz

        repeat(QuizMasterRandomEvent.ROUNDS) {
            val odd = checkNotNull(quiz.odd)
            click(QuizMasterRandomEvent.BUTTONS, odd)
            click(QuizMasterRandomEvent.BUTTONS, odd)
            continueDialogue()
        }
        assertTrue(deps.rooms.room(player) != null)
        chooseOption(1)

        assertTrue(deps.rooms.room(player) == null)
        assertEquals(QuizMasterRandomEvent.PRIZE_COINS, player.inv.count("obj.coins"))
    }

    @Test
    fun GameTestState.`every pillory lock opened gives one gift`() = runPuzzleTest { deps ->
        accept(deps, "pillory", PilloryRandomEvent.GUARD)
        advance(ticks = 3)
        finishDialogue()
        val pillory = checkNotNull(deps.rooms.room(player)).state as PilloryRandomEvent.Pillory

        repeat(PilloryRandomEvent.START_LOCKS) {
            val slot = pillory.keys.indexOf(pillory.lock)
            click(PilloryRandomEvent.BUTTONS[slot])
        }

        assertTrue(deps.rooms.room(player) == null)
        assertEquals(1, player.inv.filterNotNull().size)
    }

    @Test
    fun GameTestState.`three matched card sets pass the exam once`() = runPuzzleTest { deps ->
        accept(deps, "surprise_exam", SurpriseExamRandomEvent.INVITATION)
        advance(ticks = 3)
        finishDialogue()
        val exam = checkNotNull(deps.rooms.room(player)).state as SurpriseExamRandomEvent.Exam

        repeat(SurpriseExamRandomEvent.QUESTIONS) { round ->
            val answer = exam.question.answer
            for (card in SurpriseExamRandomEvent.SELECTS.indices) {
                if (answer and (1 shl card) != 0) click(SurpriseExamRandomEvent.SELECTS[card])
            }
            click(SurpriseExamRandomEvent.CONFIRM)
            if (round < SurpriseExamRandomEvent.QUESTIONS - 1) continueDialogue()
        }

        assertTrue(exam.passed)
        assertEquals(0, player.inv.count(SurpriseExamRandomEvent.BOOK))
        assertTrue(deps.rooms.leave(player))
        assertFalse(deps.rooms.leave(player))
        assertEquals(1, player.inv.count(SurpriseExamRandomEvent.BOOK))
    }

    private fun GameTestScope.openHive(deps: Deps) {
        val room =
            checkNotNull(
                deps.rooms.enter(player, BeekeeperRandomEvent.KIND, -1, -1, START, TIME_LIMIT)
            )
        room.state = BeekeeperRandomEvent.ATTEMPTS
        val keeper = deps.rooms.spawn(room, BeekeeperRandomEvent.KEEPER, START.translate(1, 0))
        advance(ticks = 1)
        player.opNpc1(keeper)
        advanceUntil({ player.ui.containsModal("interface.chat_left") })
        finishDialogue()
        assertModalOpen("interface.beehive")
    }

    private fun GameTestScope.solveHive() {
        for (from in 1..4) {
            val part = player.vars["varbit.beekeeper_start_$from"]
            player.ifButtonD(
                component("component.beehive:start_$from"),
                -1,
                null,
                component("component.beehive:dest_$part"),
                -1,
                null,
            )
            advance(ticks = 1)
        }
    }

    private fun GameTestScope.accept(deps: Deps, key: String, type: String) {
        deps.cheats.execute(player, "randomevent", listOf(key))
        advance(ticks = 3)
        val npc =
            checkNotNull(
                npcRepo.findAll(ZoneKey.from(player.coords), 1).firstOrNull { it.isType(type) }
            )
        player.opNpc1(npc)
        advanceUntil({ player.ui.containsModal("interface.chat_left") })
        continueDialogue()
        chooseOption(1)
        if (player.ui.containsModal("interface.chat_right")) answerDialogue()
        advance(ticks = 1)
    }

    private fun GameTestScope.continueDialogue() {
        player.activeCoroutine?.resumeWith(ResumePauseButtonInput(NPC_CONTINUE, -1))
        advance(ticks = 1)
    }

    private fun GameTestScope.chooseOption(option: Int) {
        player.activeCoroutine?.resumeWith(ResumePauseButtonInput(CHAT_OPTIONS, option))
        advance(ticks = 1)
    }

    private fun GameTestScope.click(symbol: String, comsub: Int? = null) {
        player.ifButton(component(symbol), comsub)
        advance(ticks = 1)
    }

    private fun component(symbol: String) =
        checkNotNull(ServerCacheManager.fromComponent(symbol.asRSCM(RSCMType.COMPONENT)))

    private fun GameTestScope.outfitPieces(): Int = OUTFIT.sumOf { player.inv.count(it) }

    private fun GameTestState.runPuzzleTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            null,
            RandomEvents::class,
            EventRoomsScript::class,
            BeekeeperRandomEvent::class,
            QuizMasterRandomEvent::class,
            PilloryRandomEvent::class,
            SurpriseExamRandomEvent::class,
        ) { deps ->
            player.placeAt(START)
            val areas =
                listOf(
                    START,
                    QuizMasterRandomEvent.STUDIO_SEAT,
                    CoordGrid(2606, 3105),
                    CoordGrid(3231, 3429),
                    CoordGrid(2681, 3489),
                )
            for (area in areas) {
                for (x in -1..1) {
                    for (z in -1..1) {
                        allocZoneCollision(area.translate(x * 8, z * 8))
                    }
                }
            }
            player.clearAllInvs()
            player.modLevel = Rights.ADMINISTRATOR
            player.observerUUID = 1L
            body(deps)
        }

    class Deps
    @Inject
    constructor(val cheats: CheatCommandMap, val rooms: EventRooms)

    private companion object {
        const val CHAT_OPTIONS = "component.chatmenu:options"
        const val NPC_CONTINUE = "component.chat_left:continue"
        const val TIME_LIMIT = 1000
        val START = CoordGrid(0, 50, 50, 20, 20)
        val OUTFIT =
            listOf(
                "obj.beekeeper_hat",
                "obj.beekeeper_top",
                "obj.beekeeper_legs",
                "obj.beekeeper_gloves",
                "obj.beekeeper_boots",
            )
    }
}
