package org.rsmod.content.skills.construction.rooms

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.rsmod.api.enums.PohBookcaseBookEnums
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onPlayerInvChanged
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The bookcase hands out another copy of every book the player has found before. */
class BookcaseActions : PluginScript() {

    override fun ScriptContext.startup() {
        for (bookcase in BOOKCASES) {
            val id = PohLocResolver.requireLocId(bookcase, op = 1, action = "Search")
            onProtectedEvent<LocEvents.Op1>(id) { openBookcase() }
        }
        onIfModalButton("component.poh_bookcase:books") { clickBook(it) }
        // UNVERIFIED: what makes a book count as found
        onPlayerInvChanged {
            for (delta in deltas) {
                if (delta.delta > 0) FoundBooks.add(player, delta.obj)
            }
        }
    }

    private fun ProtectedAccess.openBookcase() {
        FoundBooks.show(player)
        ifOpenMainModal("interface.poh_bookcase")
        val lines = 0 until FoundBooks.BOOKS.size
        ifSetEvents("component.poh_bookcase:books", lines, IfEvent.Op1, IfEvent.Op10)
    }

    private fun ProtectedAccess.clickBook(button: IfModalButton) {
        val book = FoundBooks.BOOKS[button.comsub] ?: return
        if (button.op == IfButtonOp.Op10) {
            if (FoundBooks.has(player, button.comsub)) mes(book.examine)
            return
        }
        val refusal = takeBook(player, inv, button.comsub)
        if (refusal != null) {
            mes(refusal)
            return
        }
        spam("You take: <col=ef1020>${PohBookcaseBookEnums.poh_bookcase_book_names[book]}</col>")
        anim("seq.poh_larder_examine")
        soundSynth("synth.pick2", delay = 5)
    }

    private companion object {
        val BOOKCASES =
            listOf(
                "loc.poh_bookcase1",
                "loc.poh_bookcase2",
                "loc.poh_bookcase3",
                "loc.poh_bookcase_scrolls1",
                "loc.poh_bookcase_scrolls2",
                "loc.poh_bookcase_scrolls3",
            )
    }
}

/** Puts a copy of the book on [line] in [inv]. Returns why not when it can't. */
internal fun takeBook(player: Player, inv: Inventory, line: Int): String? {
    val book = FoundBooks.BOOKS.getValue(line)
    return when {
        !FoundBooks.has(player, line) -> "You have not found that book yet."
        book in inv -> "You're already carrying a copy of that book."
        !exchange(player, inv, take = emptyList(), give = listOf(some(book))) ->
            "You don't have enough inventory space to do that."
        else -> null
    }
}
