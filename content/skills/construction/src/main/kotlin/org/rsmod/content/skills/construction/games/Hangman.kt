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
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.games.GamesRoom.awardPrizeKey
import org.rsmod.content.skills.construction.rooms.PohLocResolver
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Hangman
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val npcRepo: NpcRepository,
    private val objRepo: ObjRepository,
) :
    PluginScript() {

    private class Word(val word: String, val setterSlot: Int)

    private class Guess(val word: String, val ownerSlot: Int, val boardCoords: CoordGrid) {
        val revealed = mutableSetOf<Char>()
        val wrongLetters = mutableSetOf<Char>()
        var wrong = 0
        var figureNpc: Npc? = null
    }

    private val houseWords = HashMap<Int, Word>()
    private val guessers = HashMap<Int, Guess>()

    override fun ScriptContext.startup() {
        val boardId = PohLocResolver.requireLocId("loc.poh_hangman_chest", op = 1, action = "Play hangman")
        onProtectedEvent<LocEvents.Op1>(boardId) { operateBoard(it.loc.coords) }
        for (index in 0 until 26) {
            val letter = 'A' + index
            onIfModalButton("component.poh_hangman:poh_hangman_letter${index + 1}") {
                guessLetter(letter)
            }
        }
        onIfClose("interface.poh_hangman") {
            guessers.remove(player.slotId)?.let { despawnFigure(it) }
        }
    }

    private suspend fun ProtectedAccess.operateBoard(boardCoords: CoordGrid) {
        val ownerSlot = pohInstance.sessionOf(player)?.ownerSlot
        if (ownerSlot == null) {
            mes("You can only play hangman inside a house.")
            return
        }
        val existing = houseWords[ownerSlot]
        if (existing == null) {
            val word = stringDialog("Enter a word for others to guess:").uppercase().trim()
            if (word.isEmpty() || word.length > MAX_LEN || !word.all { it in 'A'..'Z' }) {
                mes("That isn't a valid word. Use letters only (max $MAX_LEN).")
                return
            }
            houseWords[ownerSlot] = Word(word, player.slotId)
            mes("You set the hangman word. Operate the board again to play it.")
            return
        }
        if (existing.setterSlot == player.slotId) {
            mes("You set this word. Someone else must guess it.")
            return
        }
        guessers.remove(player.slotId)?.let { despawnFigure(it) }
        val guess = Guess(existing.word, ownerSlot, boardCoords)
        guessers[player.slotId] = guess
        ifOpenSub("interface.poh_hangman", "component.chatbox:chatmodal", IfSubType.Modal)
        for (index in 0 until 26) {
            ifSetEvents("component.poh_hangman:poh_hangman_letter${index + 1}", 0..0, IfEvent.Op1)
        }
        renderState(guess)
    }

    private fun ProtectedAccess.guessLetter(letter: Char) {
        val guess = guessers[player.slotId] ?: return
        if (letter in guess.revealed || letter in guess.wrongLetters) {
            return
        }
        if (letter in guess.word) {
            guess.revealed.add(letter)
            if (guess.word.toSet().all { it in guess.revealed }) {
                renderState(guess)
                mes("You guessed the word: ${guess.word}!")
                awardPrizeKey(objRepo)
                houseWords.remove(guess.ownerSlot)
                guessers.remove(player.slotId)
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
                guessers.remove(player.slotId)
                despawnFigure(guess)
                ifClose()
                return
            }
        }
        renderState(guess)
    }

    private fun spawnFigure(guess: Guess, stage: Int) {
        despawnFigure(guess)
        val npcId = RSCM.getRSCM("npc.poh_hangman_armour${stage.coerceIn(1, FIGURE_STAGES)}")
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
        const val FIGURE_STAGES = 10
    }
}
