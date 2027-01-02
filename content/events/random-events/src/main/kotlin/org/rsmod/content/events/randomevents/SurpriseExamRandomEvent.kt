package org.rsmod.content.events.randomevents

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class SurpriseExamRandomEvent
@Inject
constructor(
    events: RandomEvents,
    private val support: RoomSupport,
    private val npcRepo: NpcRepository,
) :
    RandomEvent("surprise_exam", INVITATION, null, events) {
    private val eventRooms = support.rooms
    private lateinit var cardModels: Map<Int, List<Int>>
    private lateinit var hints: Map<Int, String>
    private lateinit var pupils: Map<NpcServerType, CoordGrid>

    override fun greeting(name: String): String = "Psst, $name! Over here!"

    override fun callouts(name: String): List<String> =
        listOf("Hey, $name!", "Class is starting, $name!", "Ehem... $name?")

    override fun ScriptContext.eventStartup() {
        cardModels = support.grouped(CARD_MODELS)
        hints = requireEnum(HINTS)
        pupils = requireEnum(PUPILS)
        onOpNpc1(TEACHER) { talkTeacher() }
        for (door in DOORS) {
            onOpLoc1(door) { leaveClassroom() }
        }
        onOpHeld1(BOOK) { redeemLamp(BOOK, BOOK_XP_PER_LEVEL) }
        onIfModalButton(CONFIRM) { confirm() }
        for ((index, select) in SELECTS.withIndex()) {
            onIfModalButton(select) { toggle(index) }
        }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        val accepted =
            invite(
                npc,
                "Hello, ${player.displayName}! Mr. Mordaut is giving a surprise exam and you're " +
                    "invited. Shall I take you there?",
                "Yes, take me to the exam.",
                "No thanks.",
            )
        if (!accepted) return
        val room =
            eventRooms.enter(player, KIND, SQUARE_X, SQUARE_Z, ARRIVAL, TIME_LIMIT_TICKS)
                ?: return mes("Nothing happens.")
        val teacher = seat(room, TEACHER, TEACHER_TILE)
        for ((pupil, desk) in pupils) {
            seat(room, pupil.gameval, desk)
        }
        val exam = Exam(question())
        room.state = exam
        room.reward = { pupil, tile -> if (exam.passed) reward(pupil, tile) }
        delay(2)
        faceSquare(player.coords.translate(0, -1))
        startDialogue(teacher) {
            chatNpc(
                neutral,
                "Ah, it's you ${player.displayName}. You've been slacking in your studies, so " +
                    "it's time for an exam.",
            )
            chatNpc(
                neutral,
                "I will present you with fifteen cards and a hint. Discover three cards related " +
                    "to the hint, select them and confirm.",
            )
        }
        open(exam)
    }

    /**
     * The map blocks the tiles under the desks, so [EventRooms.spawn] would move their npcs away.
     * The teacher's model is built back to front, so south turns him to the class as well.
     */
    private fun seat(room: EventRooms.Room, type: String, static: CoordGrid): Npc {
        val npc = Npc(type, eventRooms.local(room, static))
        npc.mode = NpcMode.None
        // A dialogue puts an npc back in its default mode, which is wandering.
        npc.wanderRange = 0
        npc.respawnDir = Direction.South
        npc.lockFacingDirection(Direction.South)
        npcRepo.add(npc, Int.MAX_VALUE)
        npc.respawns = false
        room.npcs += npc
        return npc
    }

    private fun ProtectedAccess.exam(): Exam? =
        eventRooms.room(player)?.takeIf { it.kind == KIND }?.state as? Exam

    private suspend fun ProtectedAccess.talkTeacher() {
        val exam = exam() ?: return
        if (exam.over) speak(EXIT_LINE) else open(exam)
    }

    private suspend fun ProtectedAccess.leaveClassroom() {
        val exam = exam() ?: return
        if (!exam.over) {
            val leave =
                choice2(
                    "Leave without a reward.",
                    true,
                    "Stay here.",
                    false,
                    "You haven't passed the exam yet.",
                )
            if (!leave || exam() !== exam) return
        }
        eventRooms.leave(player)
    }

    /** Only one book can be owned at a time. */
    private fun reward(player: Player, tile: CoordGrid) {
        if (player.roomCarries(BOOK)) {
            support.gift(player, tile)
        } else {
            support.rewards.give(player, BOOK, dropTile = tile)
        }
    }

    private fun ProtectedAccess.open(exam: Exam) {
        VarPlayerIntMapSetter.set(player, SELECTION, 0)
        ifOpenMainModal(INTERFACE)
        for ((index, model) in exam.question.cards.withIndex()) {
            runClientScript(
                "clientscript.[clientscript,pattern_cards_setmodel]".asRSCM(RSCMType.CLIENTSCRIPT),
                CARDS[index].asRSCM(RSCMType.COMPONENT),
                model,
            )
        }
        ifSetText(HINT, exam.question.hint)
        for (component in SELECTS + CONFIRM) {
            ifSetEvents(component, -1..-1, IfEvent.Op1)
        }
    }

    private fun ProtectedAccess.toggle(card: Int) {
        if (exam() == null) return
        VarPlayerIntMapSetter.set(player, SELECTION, player.vars[SELECTION] xor (1 shl card))
    }

    private suspend fun ProtectedAccess.confirm() {
        val exam = exam()?.takeUnless { it.over } ?: return
        val selection = player.vars[SELECTION]
        if (selection.countOneBits() != PICKS) return
        ifClose()
        val right = selection == exam.question.answer
        if (right) exam.solved++ else exam.mistakes++
        when {
            exam.passed -> {
                speak(if (player.roomCarries(BOOK)) PASSED_WITH_BOOK else PASSED)
                speak(EXIT_LINE)
                return
            }
            exam.over -> {
                speak(FAILED)
                speak(EXIT_LINE)
                return
            }
            right -> speak(support.random.pick(RIGHT_LINES))
            else -> speak(support.random.pick(WRONG_LINES))
        }
        exam.question = question()
        exam()?.let { open(it) }
    }

    private suspend fun ProtectedAccess.speak(text: String) {
        val teacher = eventRooms.room(player)?.npcs?.firstOrNull() ?: return
        startDialogue(teacher) { chatNpc(neutral, text) }
    }

    private fun question(): Question {
        val category = support.random.pick(hints.keys.toList())
        val matching = support.shuffled(cardModels.getValue(category)).take(PICKS)
        val others =
            support.shuffled(cardModels.filterKeys { it != category }.values.flatten())
                .take(CARDS.size - PICKS)
        val cards = support.shuffled(matching + others)
        val answer = matching.sumOf { 1 shl cards.indexOf(it) }
        return Question(hints.getValue(category), cards, answer)
    }

    class Question(val hint: String, val cards: List<Int>, val answer: Int)

    class Exam(var question: Question, var solved: Int = 0, var mistakes: Int = 0) {
        val passed: Boolean
            get() = solved >= QUESTIONS

        val over: Boolean
            get() = passed || mistakes >= MAX_MISTAKES
    }

    companion object {
        const val KIND = "surprise_exam"
        const val INVITATION = "npc.pattern_invitation"
        const val TEACHER = "npc.pattern_teacher"
        const val BOOK = "obj.pattern_reward"
        const val BOOK_XP_PER_LEVEL = 15
        const val PASSED =
            "WELL DONE! You've proven your aptitude for pattern recognition. You'll receive a " +
                "book once you leave the classroom. It is a Book of Knowledge to further your " +
                "education."
        private const val PASSED_WITH_BOOK =
            "WELL DONE! You've proven your aptitude for pattern recognition. Hmm, you already " +
                "appear to have a Book of Knowledge. You should read that! Still, I will reward " +
                "you for your work once you leave the room."
        private const val FAILED =
            "How unfortunate, you FAILED. You'd better hit the books and study up for next time."
        private const val EXIT_LINE = "To exit, use any of the doors in this room."
        private val RIGHT_LINES =
            listOf(
                "Wonderful! Keep up the good work. Next question.",
                "Finally, a pupil using their brains rather than trying to eat them. Next question.",
                "That's correct! Next question.",
            )
        private val WRONG_LINES =
            listOf(
                "No. No, that's not right at all. Okay, next question.",
                "That's WRONG. Take your time and think about the next question.",
                "No, no, no... That's WRONG! Okay, next question.",
            )
        const val INTERFACE = "interface.pattern_cards"
        const val HINT = "component.pattern_cards:hint"
        const val CONFIRM = "component.pattern_cards:confirm"
        const val SELECTION = "varbit.pattern_card_overview"
        const val CARD_MODELS = "enum.random_event_exam_cards"
        const val HINTS = "enum.random_event_exam_hints"
        const val PUPILS = "enum.random_event_exam_pupils"
        const val QUESTIONS = 3
        const val MAX_MISTAKES = 3
        const val PICKS = 3
        const val SQUARE_X = 29
        const val SQUARE_Z = 78
        const val TIME_LIMIT_TICKS = 3000
        val ARRIVAL = CoordGrid(1886, 5025)
        val TEACHER_TILE = CoordGrid(1884, 5020)
        val DOORS =
            listOf(
                "loc.pattern_door_a",
                "loc.pattern_door_b",
                "loc.pattern_door_c",
                "loc.pattern_door_d",
            )
        val CARDS =
            listOf(
                "component.pattern_cards:card_0",
                "component.pattern_cards:card_1",
                "component.pattern_cards:card_2",
                "component.pattern_cards:card_3",
                "component.pattern_cards:card_4",
                "component.pattern_cards:card_5",
                "component.pattern_cards:card_6",
                "component.pattern_cards:card_7",
                "component.pattern_cards:card_8",
                "component.pattern_cards:card_9",
                "component.pattern_cards:card_10",
                "component.pattern_cards:card_11",
                "component.pattern_cards:card_12",
                "component.pattern_cards:card_13",
                "component.pattern_cards:card_14",
            )
        val SELECTS =
            listOf(
                "component.pattern_cards:select_0",
                "component.pattern_cards:select_1",
                "component.pattern_cards:select_2",
                "component.pattern_cards:select_3",
                "component.pattern_cards:select_4",
                "component.pattern_cards:select_5",
                "component.pattern_cards:select_6",
                "component.pattern_cards:select_7",
                "component.pattern_cards:select_8",
                "component.pattern_cards:select_9",
                "component.pattern_cards:select_10",
                "component.pattern_cards:select_11",
                "component.pattern_cards:select_12",
                "component.pattern_cards:select_13",
                "component.pattern_cards:select_14",
            )
    }
}
