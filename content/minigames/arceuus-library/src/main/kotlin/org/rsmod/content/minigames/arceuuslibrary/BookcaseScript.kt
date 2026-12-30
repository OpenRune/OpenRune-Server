package org.rsmod.content.minigames.arceuuslibrary

import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onGameStartup
import org.rsmod.api.script.onOpLocCategory1
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BookcaseScript
@Inject
constructor(
    private val bookcases: Bookcases,
    private val books: LibraryBooks,
    private val areaChecker: AreaChecker,
    private val worldQueues: WorldQueueList,
    private val players: PlayerList,
    private val random: GameRandom,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onGameStartup {
            bookcases.shuffle()
            scheduleShuffle()
        }
        onOpLocCategory1("category.arceuus_library_bookcase") { search(it.loc.coords) }
    }

    private fun scheduleShuffle() {
        worldQueues.add(random.of(SHUFFLE_CYCLES)) {
            bookcases.shuffle()
            for (player in players) {
                if (areaChecker.inArea("area.arceuus_library", player.coords)) {
                    player.mes(SHUFFLE_MESSAGE)
                    player.soundSynth("synth.lunar_change_spellbook")
                }
            }
            scheduleShuffle()
        }
    }

    private suspend fun ProtectedAccess.search(bookcase: CoordGrid) {
        arriveDelay()
        anim("seq.human_pickuptable", delay = 15)
        delay(2)
        val found = bookcases.booksAt(bookcase).filter { books.isAvailable(player, it) }
        val book = found.find { it.bookGameval !in inv } ?: found.firstOrNull()
        if (book == null) {
            mes("You don't find anything useful here.")
            return
        }
        // UNVERIFIED: the last line when the player has the book already, or no room for it.
        val outcome =
            when {
                book.bookGameval in inv -> "You already have a copy."
                invAdd(inv, book.bookGameval).success -> "You take a copy."
                else -> "You don't have room to take a copy."
            }
        objbox(
            book.bookGameval,
            OBJBOX_ZOOM,
            "You find:<br><col=00007f>${book.fullName}</col><br>$outcome",
        )
    }

    private companion object {
        /** 80 to 100 minutes. */
        val SHUFFLE_CYCLES = 8_000..10_000
        const val SHUFFLE_MESSAGE =
            "<col=800000>You hear the shifting of books due to a mysterious force...or are you " +
                "just hearing things?"
    }
}
