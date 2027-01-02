package org.rsmod.content.skills.construction.games

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.interf.IfSubType
import jakarta.inject.Inject
import org.rsmod.api.enums.PohEnums
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.HouseSession
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.rooms.PohLocResolver
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Hangman
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val npcRepo: NpcRepository,
    private val worldRepo: WorldRepository,
    private val prizeChest: PrizeChest,
    private val playerList: PlayerList,
    private val worldQueues: WorldQueueList,
    private val random: GameRandom,
) : PluginScript() {

    private class Round(val session: HouseSession, val figure: Npc, val word: HangmanWord) {
        /** The letters that players are putting together for a guess. */
        val guesses = HashMap<PlayerUid, String>()
        var lastTurn: PlayerUid? = null
        var isOver = false
    }

    private val rounds = HashMap<HouseSession, Round>()

    override fun ScriptContext.startup() {
        val board =
            PohLocResolver.requireLocId("loc.poh_hangman_chest", op = 1, action = "Play hangman")
        onProtectedEvent<LocEvents.Op1>(board) { activate(it.loc.coords) }
        for (figure in FIGURES) {
            onOpNpc1(figure) { openLetters() }
            onOpNpc3(figure) { banish() }
        }
        for ((index, button) in LETTERS.withIndex()) {
            onIfModalButton(button) { pickLetter('A' + index) }
        }
        onIfModalButton(GUESS_BUTTON) { pressGuess() }
        pohInstance.addCloseListener { rounds[it]?.let(::remove) }
    }

    private suspend fun ProtectedAccess.activate(coords: CoordGrid) {
        val session = pohInstance.sessionOf(player) ?: return
        if (session in rounds) return
        val figure = Npc(FIGURES.first(), coords)
        figure.mode = NpcMode.None
        figure.respawns = false
        npcRepo.add(figure, duration = Int.MAX_VALUE)
        val words = PohEnums.poh_hangman_words.values.filterNotNull()
        val round = Round(session, figure, HangmanWord(random.pick(words)))
        rounds[session] = round
        announceWord(round, round.word.shown)
        spam("You activate the hangman game.")
        with(prizeChest) { offerPrize(PrizeGame.Hangman) }
    }

    private fun ProtectedAccess.banish() {
        val round = pohInstance.sessionOf(player)?.let(rounds::get) ?: return
        if (!pohInstance.isOwner(player)) {
            // UNVERIFIED: wording
            mes("Only the host can do that.")
            return
        }
        remove(round)
    }

    private fun ProtectedAccess.openLetters() {
        val round = pohInstance.sessionOf(player)?.let(rounds::get) ?: return
        if (round.lastTurn == player.uid && round.session.occupants.size > 1) {
            mes("You've just had your turn.")
            announceWord(round, round.word.shown)
            return
        }
        round.guesses -= player.uid
        ifSetText("component.poh_hangman:poh_hangman_wordbox", round.word.shown)
        showLetters(guessing = false)
    }

    private fun ProtectedAccess.showLetters(guessing: Boolean) {
        ifSetHide("component.poh_hangman:poh_hangman_guess_instructions_layer", !guessing)
        ifOpenSub("interface.poh_hangman", "component.chatbox:chatmodal", IfSubType.Modal)
        for (button in LETTERS + GUESS_BUTTON) ifSetEvents(button, 0..0, IfEvent.Op1)
    }

    private suspend fun ProtectedAccess.pickLetter(letter: Char) {
        val round = pohInstance.sessionOf(player)?.let(rounds::get)
        if (round == null || round.isOver) {
            ifClose()
            mes("It's gone!")
            return
        }
        val guess = round.guesses[player.uid]
        if (guess == null) {
            ifClose()
            say("~$letter")
            soundSynth("synth.poh_select")
            solve(round, letter, player)
            return
        }
        if (guess.length == MAX_GUESS) {
            mesbox("You can only guess five letters.")
        } else {
            soundArea(worldRepo, player, "synth.poh_select")
            round.guesses[player.uid] = guess + letter
            ifSetText("component.poh_hangman:poh_hangman_guessbox", guess + letter)
        }
        showLetters(guessing = true)
    }

    private fun ProtectedAccess.pressGuess() {
        val round = pohInstance.sessionOf(player)?.let(rounds::get) ?: return
        val guess = round.guesses.remove(player.uid)
        if (guess == null) {
            round.guesses[player.uid] = ""
            ifSetText("component.poh_hangman:poh_hangman_guessbox", "")
            showLetters(guessing = true)
            return
        }
        ifClose()
        say("~Guess: $guess")
        if (round.isOver) return
        val name = player.displayName
        if (round.word.guess(guess)) {
            announceNextTick(round, player)
        } else {
            soundArea(worldRepo, player, "synth.poh_wrong")
            worldQueues.add(1) { round.figure.say("$name guessed wrongly.") }
        }
    }

    private fun solve(round: Round, letter: Char, player: Player) {
        round.lastTurn = player.uid
        if (!round.word.pick(letter)) {
            val next = FIGURES.getOrNull(round.word.mistakes)
            if (next == null) {
                round.figure.say("Game over")
                round.figure.anim("seq.hangman_hangs")
                finish(round, LOSS_TICKS)
                return
            }
            val stage = checkNotNull(ServerCacheManager.getNpc(next))
            round.figure.transmog(stage, duration = Int.MAX_VALUE)
        }
        announceNextTick(round, player)
    }

    private fun announceNextTick(round: Round, player: Player) {
        val winner = player.takeIf { round.word.isSolved }
        val text = round.word.shown + winner?.let { "! ${it.displayName} is the winner!" }.orEmpty()
        if (winner != null) finish(round, WIN_TICKS)
        worldQueues.add(1) {
            announceWord(round, text)
            winner?.let { prizeChest.award(it, PrizeGame.Hangman) }
        }
    }

    private fun announceWord(round: Round, text: String) {
        round.figure.say(text)
        for (uid in round.session.occupants) {
            uid.resolve(playerList)?.mes("Hangman word: $text")
        }
    }

    private fun finish(round: Round, ticks: Int) {
        round.isOver = true
        worldQueues.add(ticks) { if (rounds[round.session] === round) remove(round) }
    }

    private fun remove(round: Round) {
        rounds -= round.session
        prizeChest.endOffer(round.session, PrizeGame.Hangman)
        npcRepo.del(round.figure, duration = Int.MAX_VALUE)
    }

    private companion object {
        const val MAX_GUESS = 5
        const val WIN_TICKS = 5
        const val LOSS_TICKS = 10
        const val GUESS_BUTTON = "component.poh_hangman:poh_hangman_guessbutton"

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
