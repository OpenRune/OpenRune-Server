package org.rsmod.content.events.randomevents

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfSubType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.player.midiJingle
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpHeld1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class QuizMasterRandomEvent
@Inject
constructor(
    events: RandomEvents,
    private val support: RoomSupport,
    private val protectedAccess: ProtectedAccessLauncher,
) : RandomEvent("quiz_master", INVITATION, null, events) {
    private val eventRooms = support.rooms
    private lateinit var models: Map<Int, List<Int>>
    private lateinit var zooms: Map<Int, Int>

    override fun greeting(name: String): String = "Hey $name! It's your lucky day!"

    override fun callouts(name: String): List<String> =
        listOf(
            "Wakey-wakey, $name!",
            "You're in for a treat, $name!",
            "Come along with me, $name!",
        )

    override fun strangerLine(owner: Player): String =
        "Sorry, it's ${owner.displayName} that's having the lucky day."

    override fun ScriptContext.eventStartup() {
        models = support.grouped(MODELS)
        zooms = requireEnum(ZOOMS)
        onIfModalButton(BUTTONS) { answer(it.comsub) }
        onOpHeld1(MYSTERY_BOX) { openBox() }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        val accepted =
            invite(
                npc,
                "It's your lucky day, ${player.displayName}! You've got a chance to win big " +
                    "prizes in my quiz show. Would you like to play?",
                "Yes please, I'm so excited!",
                "Quiz shows are stupid. Go away.",
            )
        if (!accepted) return
        val room =
            eventRooms.enter(player, KIND, SQUARE_X, SQUARE_Z, STUDIO_SEAT, TIME_LIMIT_TICKS)
                ?: return mes("Nothing happens.")
        eventRooms.spawn(room, HOST, HOST_TILE)
        val quiz = Quiz()
        room.state = quiz
        room.onTick = { player -> resume(player) }
        room.onExit = { it.resetAnim() }
        anim(SIT)
        mes("Answer four questions correctly in a row to be teleported back where you came from.")
        delay(3)
        speak("WELCOME to the GREATEST QUIZ SHOW in the entire of Gielinor!")
        speak(
            "<col=800000>O <col=000080>D <col=800000>D <col=000000>! <col=000080>O " +
                "<col=800000>N <col=000080>E <col=000000>! <col=800000>O <col=000080>U " +
                "<col=800000>T <col=000000>!",
        )
        speak(
            "Please welcome our newest contestant: <col=800000>${player.displayName}" +
                "<col=000000>! Four questions right, and then you win! You know the rules, so " +
                "let's begin!",
        )
        ask(quiz)
    }

    private fun resume(player: Player) {
        if (player.ui.modals.isNotEmpty()) return
        protectedAccess.launch(player) {
            val quiz = quiz() ?: return@launch
            anim(SIT)
            if (quiz.streak >= ROUNDS) prize(quiz) else ask(quiz)
        }
    }

    private fun ProtectedAccess.quiz(): Quiz? =
        eventRooms.room(player)?.takeIf { it.kind == KIND }?.state as? Quiz

    private suspend fun ProtectedAccess.speak(text: String) {
        val host = eventRooms.room(player)?.npcs?.firstOrNull() ?: return
        anim(SIT)
        startDialogue(host) { chatNpc(happy, text) }
    }

    private fun ProtectedAccess.ask(quiz: Quiz) {
        val categories = support.shuffled(models.keys)
        val pair = support.shuffled(models.getValue(categories[0])).take(2)
        val odd = support.random.pick(models.getValue(categories[1]))
        val shown = support.shuffled(pair + odd)
        quiz.odd = shown.indexOf(odd)
        ifOpenSub(INTERFACE, CHATBOX, IfSubType.Modal)
        runClientScript(
            "clientscript.[clientscript,quiz_init]".asRSCM(RSCMType.CLIENTSCRIPT),
            BUTTONS.asRSCM(RSCMType.COMPONENT),
            *shown.flatMap { listOf(it, zooms.getValue(it)) }.toTypedArray(),
        )
        ifSetEvents(BUTTONS, shown.indices, IfEvent.Op1)
    }

    private suspend fun ProtectedAccess.answer(slot: Int) {
        val quiz = quiz() ?: return
        val odd = quiz.odd ?: return
        quiz.odd = null
        ifCloseChat()
        if (slot != odd) {
            quiz.streak = 0
            speak("${support.random.pick(WRONG_LINES)} $NEXT_QUESTION")
            ask(quiz)
            return
        }
        quiz.streak++
        soundSynth(CORRECT_SOUND)
        if (quiz.streak < ROUNDS) {
            speak("${support.random.pick(RIGHT_LINES)} $NEXT_QUESTION")
            ask(quiz)
            return
        }
        eventRooms.room(player)?.reward = { winner, tile ->
            val count = if (quiz.prize == RoomSupport.COINS) PRIZE_COINS else 1
            support.rewards.give(winner, quiz.prize, count, dropTile = tile)
        }
        midiSong(SILENCE)
        player.midiJingle(WIN_JINGLE, WIN_JINGLE_MILLIS)
        speak(
            "<col=000080>CONGRATULATIONS<col=000000>! You are a <col=800000>WINNER" +
                "<col=000000>! Please choose your <col=000080>PRIZE<col=000000>!",
        )
        prize(quiz)
    }

    private suspend fun ProtectedAccess.prize(quiz: Quiz) {
        val prize = choice2("1,000 Coins", RoomSupport.COINS, "Mystery Box", MYSTERY_BOX, PRIZE_TITLE)
        if (quiz() !== quiz) return
        quiz.prize = prize
        eventRooms.leave(player)
    }

    private suspend fun ProtectedAccess.openBox() {
        if (invDel(inv, MYSTERY_BOX).failure) return
        val found = contents()
        if (CLUE_BOXES.any { it in found }) {
            mesbox("Inside the box you find a clue scroll! Amazing!")
        }
    }

    /** A clue that is withheld and an empty rare drop are rolled again. */
    private fun ProtectedAccess.contents(): List<String> {
        repeat(MAX_BOX_ROLLS) {
            val found =
                support.rewards.roll(
                    player,
                    RandomEventDropTables.MYSTERY_BOX_PREROLL,
                    RandomEventDropTables.MYSTERY_BOX,
                )
            if (found.isNotEmpty()) return found
        }
        support.rewards.give(player, GenieRandomEvent.LAMP)
        return listOf(GenieRandomEvent.LAMP)
    }

    /** Somebody who wins and is gone before choosing a [prize] gets the coins. */
    class Quiz(var streak: Int = 0, var odd: Int? = null, var prize: String = RoomSupport.COINS)

    companion object {
        const val KIND = "quiz_master"
        const val INVITATION = "npc.macro_magneson_invitation"
        const val HOST = "npc.macro_magneson"
        const val INTERFACE = "interface.macro_quizshow"
        const val BUTTONS = "component.macro_quizshow:buttons"
        const val CHATBOX = "component.chatbox:chatmodal"
        const val SIT = "seq.quiz_sit"
        const val MYSTERY_BOX = "obj.macro_quiz_mystery_box"
        const val MODELS = "enum.random_event_quiz_models"
        const val ZOOMS = "enum.random_event_quiz_zooms"
        const val SQUARE_X = 30
        const val SQUARE_Z = 74
        private const val PRIZE_TITLE = "Select Your Prize"
        private const val NEXT_QUESTION = "Okay, next question!"
        private const val CORRECT_SOUND = "synth.quiz_correct"
        private const val SILENCE = "midi.silence"
        private const val WIN_JINGLE = "jingle.game_win"
        private const val WIN_JINGLE_MILLIS = 6656
        private const val MAX_BOX_ROLLS = 20
        private val CLUE_BOXES =
            listOf(ClueTier.Easy.boxObj, ClueTier.Medium.boxObj, ClueTier.Hard.boxObj)
        private val RIGHT_LINES =
            listOf(
                "DING DING DING! That's RIGHT! Good for you!",
                "Absolutely RIGHT! Keep going for the win!",
                "COR-RECT!",
                "Hey, you're good at this! CORRECT!",
                "Wow, you're a smart one! You're absolutely RIGHT!",
                "YES! You're RIGHT!",
            )
        private val WRONG_LINES =
            listOf(
                "WRONG! That's just WRONG!",
                "BZZZZZZZ! WRONG!",
                "No, you're WRONG!",
                "No, sorry. Try harder!",
                "Better luck next time!",
                "Nope, that's not it.",
                "Huh...? Didn't you know that one?",
                "No, no, no... That's completely WRONG!",
                "WRONG WRONG WRONG!",
            )
        const val ROUNDS = 4
        const val PRIZE_COINS = 1000
        const val TIME_LIMIT_TICKS = 3000
        val STUDIO_SEAT = CoordGrid(1952, 4764, 1)
        val HOST_TILE = CoordGrid(1952, 4768, 1)
    }
}
