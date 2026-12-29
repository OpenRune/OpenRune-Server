package org.rsmod.content.minigames.valetotems

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.table.BooksRow
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

const val NOTEBOOK = "obj.ent_totems_intro_book"

/** Ranulph's notebook. Its second page counts what the player did in the valley. */
class NotebookScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(NOTEBOOK) { read() }
    }

    private suspend fun ProtectedAccess.read() {
        val book = BooksRow.getRow("dbrow.sacraments_of_ent_folk")
        val contents = book.pages.first().split(LINE_BREAK)
        val notes = book.pages.drop(1).map { it.split(LINE_BREAK) }
        val pages = listOf(contents, ownNotes(player)) + notes
        var left = 0
        open(book.title, pages, left)
        anim("seq.human_readbook")
        while (true) {
            // The page buttons close the book on the client, so every turn opens it again.
            val step =
                when (pauseButton().component) {
                    PAGE_LEFT -> -2
                    PAGE_RIGHT -> 2
                    else -> 0
                }
            if (step == 0 || left + step !in pages.indices) {
                open(book.title, pages, left)
                continue
            }
            left += step
            open(book.title, pages, left)
            val direction = if (step > 0) "right" else "left"
            anim("seq.human_readbook_turn$direction")
            spotanim("spotanim.readbook_spotanim_turn$direction", height = TURN_HEIGHT)
        }
    }

    private fun ProtectedAccess.open(title: String, pages: List<List<String>>, left: Int) {
        ifOpenMainModal("interface.book")
        runClientScript(
            "clientscript.[clientscript,book_init]".asRSCM(RSCMType.CLIENTSCRIPT),
            *BUTTONS.map { it.asRSCM(RSCMType.COMPONENT) }.toTypedArray(),
        )
        ifSetEvents(PAGE_LEFT, -1..-1, IfEvent.PauseButton)
        ifSetEvents(PAGE_RIGHT, -1..-1, IfEvent.PauseButton)
        ifSetText("component.book:title", title)
        for ((offset, side) in listOf("left", "right").withIndex()) {
            val page = pages.getOrElse(left + offset) { emptyList() }
            for (line in 1..LINES_PER_PAGE) {
                ifSetText("component.book:page_${side}_text_$line", page.getOrElse(line - 1) { "" })
            }
            ifSetText("component.book:page_${side}_number", "${left + offset + 1}")
        }
        ifSetHide(PAGE_LEFT, left == 0)
        ifSetHide(PAGE_RIGHT, left + 2 >= pages.size)
    }

    private fun ownNotes(player: Player): List<String> {
        val totems = if (player.totemsBuilt == 1) "Totem" else "Totems"
        return listOf(
            "<u>My Notes</u>",
            "",
            "Since observing the ents with",
            "Ranulph, I have been",
            "conducting my own research.",
            "To date, I've built",
            "$FIGURE${player.totemsBuilt} Vale $totems</col> and",
            "rummaged through ${FIGURE}Vale</col>",
            "${FIGURE}Offerings ${player.offeringsRummaged}</col> times. I've",
            "also earned $FIGURE${player.researchPoints} Vale</col>",
            "${FIGURE}Research Points</col> which",
            "Ranulph will exchange for",
            "items he finds around the",
            "Auburn Valley.",
        )
    }

    private companion object {
        const val LINE_BREAK = "<br>"
        const val LINES_PER_PAGE = 15
        const val TURN_HEIGHT = 92
        const val FIGURE = "<col=004d05>"
        const val PAGE_LEFT = "component.book:page_left_button"
        const val PAGE_RIGHT = "component.book:page_right_button"
        val BUTTONS =
            listOf(
                "component.book:close_button",
                "component.book:close_graphic",
                PAGE_LEFT,
                "component.book:page_left_graphic",
                PAGE_RIGHT,
                "component.book:page_right_graphic",
            )
    }
}
