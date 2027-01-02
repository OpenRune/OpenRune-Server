package org.rsmod.content.events.randomevents

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import dev.openrune.types.aconverted.interf.IfSubType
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

    override fun greeting(name: String): String = "You're in for a treat, $name!"

    override fun callouts(name: String): List<String> =
        listOf("A contestant, $name?", "Step right up, $name!", "Ehem... $name?")

    override fun ScriptContext.eventStartup() {
        onIfModalButton(BUTTONS) { answer(it.comsub) }
        onOpHeld1(MYSTERY_BOX) { openBox() }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        var accepted = false
        startDialogue(npc) {
            chatNpc(
                happy,
                "It's your lucky day, ${player.displayName}! You've got a chance to win big " +
                    "prizes in my quiz show. Would you like to play?",
            )
            accepted =
                choice2(
                    "Yes please, I'm so excited!",
                    true,
                    "Quiz shows are stupid. Go away.",
                    false,
                )
        }
        if (!accepted) return
        val room =
            eventRooms.enter(player, KIND, -1, -1, STUDIO_SEAT, TIME_LIMIT_TICKS)
                ?: return mes("Nothing happens.")
        eventRooms.spawn(room, HOST, HOST_TILE)
        val quiz = Quiz()
        room.state = quiz
        room.onTick = { player -> resume(player) }
        anim(SIT)
        mes("Answer four questions correctly in a row to be teleported back where you came from.")
        delay(3)
        speak("WELCOME to the GREATEST QUIZ SHOW in the entire of Gielinor!")
        speak("O D D ! O N E ! O U T !")
        speak(
            "Please welcome our newest contestant: ${player.displayName}! Four questions right, " +
                "and then you win! You know the rules, so let's begin!"
        )
        ask(quiz)
    }

    private fun resume(player: Player) {
        if (player.ui.modals.isNotEmpty()) return
        protectedAccess.launch(player) {
            val quiz = quiz() ?: return@launch
            if (quiz.streak >= ROUNDS) prize() else ask(quiz)
        }
    }

    private fun ProtectedAccess.quiz(): Quiz? =
        eventRooms.room(player)?.takeIf { it.kind == KIND }?.state as? Quiz

    private suspend fun ProtectedAccess.speak(text: String) {
        val host = eventRooms.room(player)?.npcs?.firstOrNull() ?: return
        startDialogue(host) { chatNpc(happy, text) }
    }

    private fun ProtectedAccess.ask(quiz: Quiz) {
        val byCategory =
            enum<Int, Int>(MODELS)
                .backing
                .entries
                .mapNotNull { (model, category) -> category?.let { it to model } }
                .groupBy({ it.first }, { it.second })
        val zooms = enum<Int, Int>(ZOOMS).backing
        val categories = support.shuffled(byCategory.keys)
        val pair = support.shuffled(byCategory.getValue(categories[0])).take(2)
        val odd = support.random.pick(byCategory.getValue(categories[1]))
        val shown = support.shuffled(pair + odd)
        quiz.odd = shown.indexOf(odd)
        ifOpenSub(INTERFACE, CHATBOX, IfSubType.Modal)
        runClientScript(
            "clientscript.[clientscript,quiz_init]".asRSCM(RSCMType.CLIENTSCRIPT),
            BUTTONS.asRSCM(RSCMType.COMPONENT),
            *shown.flatMap { listOf(it, zooms.getValue(it)!!) }.toTypedArray(),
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
            speak("WRONG! Never mind, the count starts again. Next question!")
        } else {
            quiz.streak++
            if (quiz.streak >= ROUNDS) {
                speak("CONGRATULATIONS! You are a WINNER! Please choose your PRIZE!")
                prize()
                return
            }
            speak("YES! You're RIGHT! Okay, next question!")
        }
        ask(quiz)
    }

    private suspend fun ProtectedAccess.prize() {
        val coins = choice2("1,000 Coins", true, "Mystery Box", false, "Select Your Prize")
        if (!eventRooms.leave(player)) return
        resetAnim()
        if (coins) {
            support.rewards.give(player, RoomSupport.COINS, PRIZE_COINS)
        } else {
            support.rewards.give(player, MYSTERY_BOX)
        }
    }

    private suspend fun ProtectedAccess.openBox() {
        if (invDel(inv, MYSTERY_BOX).failure) return
        support.rewards.give(player, support.rewards.pick(BOX_CONTENTS))
    }

    class Quiz(var streak: Int = 0, var odd: Int? = null)

    companion object {
        const val KIND = "quiz_master"
        const val INVITATION = "npc.macro_magneson_invitation"
        const val HOST = "npc.macro_magneson"
        const val INTERFACE = "interface.macro_quizshow"
        const val BUTTONS = "component.macro_quizshow:buttons"
        const val CHATBOX = "component.chatbox:chatmodal"
        const val SIT = "seq.quiz_sit"
        const val MYSTERY_BOX = "obj.macro_quiz_mystery_box"
        const val MODELS = "random_event_quiz_models"
        const val ZOOMS = "random_event_quiz_zooms"
        const val BOX_CONTENTS = "random_event_mystery_box"
        const val ROUNDS = 4
        const val PRIZE_COINS = 1000
        const val TIME_LIMIT_TICKS = 3000
        val STUDIO_SEAT = CoordGrid(1952, 4764, 1)
        val HOST_TILE = CoordGrid(1952, 4768, 1)
    }
}
