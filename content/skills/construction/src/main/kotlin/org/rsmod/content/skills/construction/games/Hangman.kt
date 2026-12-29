package org.rsmod.content.skills.construction.games

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.interf.IfSubType
import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.HouseSession
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.rooms.PohLocResolver
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Hangman
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val npcRepo: NpcRepository,
    private val prizeChest: PrizeChest,
) :
    PluginScript() {

    private class Word(val word: String, val setter: PlayerUid)

    private class Guess(
        val word: String,
        val session: HouseSession,
        val boardCoords: CoordGrid,
    ) {
        val revealed = mutableSetOf<Char>()
        val wrongLetters = mutableSetOf<Char>()
        var wrong = 0
        var figureNpc: Npc? = null
    }

    private val houseWords = HashMap<HouseSession, Word>()
    private val guessers = HashMap<PlayerUid, Guess>()

    override fun ScriptContext.startup() {
        val boardId = PohLocResolver.requireLocId("loc.poh_hangman_chest", op = 1, action = "Play hangman")
        onProtectedEvent<LocEvents.Op1>(boardId) { operateBoard(it.loc.coords) }
        for ((index, button) in LETTERS.withIndex()) {
            onIfModalButton(button) { guessLetter('A' + index) }
        }
        onIfClose("interface.poh_hangman") {
            guessers.remove(player.uid)?.let { despawnFigure(it) }
        }
        pohInstance.addCloseListener { houseWords.remove(it) }
    }

    private suspend fun ProtectedAccess.operateBoard(boardCoords: CoordGrid) {
        val session = pohInstance.sessionOf(player)
        if (session == null) {
            mes("You can only play hangman inside a house.")
            return
        }
        val existing = houseWords[session]
        if (existing == null) {
            val word = stringDialog("Enter a word for others to guess:").uppercase().trim()
            if (word.isEmpty() || word.length > MAX_LEN || !word.all { it in 'A'..'Z' }) {
                mes("That isn't a valid word. Use letters only (max $MAX_LEN).")
                return
            }
            houseWords[session] = Word(word, player.uid)
            mes("You set the hangman word. Operate the board again to play it.")
            return
        }
        if (existing.setter == player.uid) {
            mes("You set this word. Someone else must guess it.")
            return
        }
        guessers.remove(player.uid)?.let { despawnFigure(it) }
        val guess = Guess(existing.word, session, boardCoords)
        guessers[player.uid] = guess
        ifOpenSub("interface.poh_hangman", "component.chatbox:chatmodal", IfSubType.Modal)
        for (button in LETTERS) ifSetEvents(button, 0..0, IfEvent.Op1)
        renderState(guess)
    }

    private fun ProtectedAccess.guessLetter(letter: Char) {
        val guess = guessers[player.uid] ?: return
        if (letter in guess.revealed || letter in guess.wrongLetters) {
            return
        }
        if (letter in guess.word) {
            guess.revealed.add(letter)
            if (guess.word.toSet().all { it in guess.revealed }) {
                renderState(guess)
                mes("You guessed the word: ${guess.word}!")
                prizeChest.award(player)
                houseWords.remove(guess.session)
                guessers.remove(player.uid)
                despawnFigure(guess)
                ifClose()
                return
            }
        } else {
            guess.wrongLetters.add(letter)
            guess.wrong++
            spawnFigure(guess, guess.wrong)
            if (guess.wrong >= MAX_WRONG) {
                mes("The hangman is complete. You lose! The word was: ${guess.word}.")
                guessers.remove(player.uid)
                despawnFigure(guess)
                ifClose()
                return
            }
        }
        renderState(guess)
    }

    private fun spawnFigure(guess: Guess, stage: Int) {
        despawnFigure(guess)
        val npcId = RSCM.getRSCM(FIGURES[stage.coerceIn(1, FIGURES.size) - 1])
        val npcType = ServerCacheManager.getNpc(npcId) ?: return
        val npc = Npc(npcType, guess.boardCoords)
        npcRepo.add(npc, duration = Int.MAX_VALUE)
        npc.respawns = false
        npc.mode = NpcMode.None
        guess.figureNpc = npc
    }

    private fun despawnFigure(guess: Guess) {
        guess.figureNpc?.let { npcRepo.del(it, duration = Int.MAX_VALUE) }
        guess.figureNpc = null
    }

    private fun ProtectedAccess.renderState(guess: Guess) {
        val masked = guess.word.map { if (it in guess.revealed) it else '_' }.joinToString(" ")
        ifSetText("component.poh_hangman:poh_hangman_wordbox", masked)
        ifSetText(
            "component.poh_hangman:poh_hangman_guess_instructions_layer",
            "Wrong guesses: ${guess.wrong} / $MAX_WRONG",
        )
    }

    private companion object {
        const val MAX_LEN = 20
        const val MAX_WRONG = 10

        val LETTERS =
            listOf(
                "component.poh_hangman:poh_hangman_letter1",
                "component.poh_hangman:poh_hangman_letter2",
                "component.poh_hangman:poh_hangman_letter3",
                "component.poh_hangman:poh_hangman_letter4",
                "component.poh_hangman:poh_hangman_letter5",
                "component.poh_hangman:poh_hangman_letter6",
                "component.poh_hangman:poh_hangman_letter7",
                "component.poh_hangman:poh_hangman_letter8",
                "component.poh_hangman:poh_hangman_letter9",
                "component.poh_hangman:poh_hangman_letter10",
                "component.poh_hangman:poh_hangman_letter11",
                "component.poh_hangman:poh_hangman_letter12",
                "component.poh_hangman:poh_hangman_letter13",
                "component.poh_hangman:poh_hangman_letter14",
                "component.poh_hangman:poh_hangman_letter15",
                "component.poh_hangman:poh_hangman_letter16",
                "component.poh_hangman:poh_hangman_letter17",
                "component.poh_hangman:poh_hangman_letter18",
                "component.poh_hangman:poh_hangman_letter19",
                "component.poh_hangman:poh_hangman_letter20",
                "component.poh_hangman:poh_hangman_letter21",
                "component.poh_hangman:poh_hangman_letter22",
                "component.poh_hangman:poh_hangman_letter23",
                "component.poh_hangman:poh_hangman_letter24",
                "component.poh_hangman:poh_hangman_letter25",
                "component.poh_hangman:poh_hangman_letter26",
            )
        val FIGURES =
            listOf(
                "npc.poh_hangman_armour1",
                "npc.poh_hangman_armour2",
                "npc.poh_hangman_armour3",
                "npc.poh_hangman_armour4",
                "npc.poh_hangman_armour5",
                "npc.poh_hangman_armour6",
                "npc.poh_hangman_armour7",
                "npc.poh_hangman_armour8",
                "npc.poh_hangman_armour9",
                "npc.poh_hangman_armour10",
            )
    }
}
