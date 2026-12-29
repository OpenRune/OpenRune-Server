package org.rsmod.content.minigames.gnomerestaurant

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.table.BooksRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The cook book and the cocktail guide. Every plain line on the first two pages is a link, the
 * first one to the first recipe and so on. A recipe fills two pages.
 */
class RecipeBookScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(COOK_BOOK) { read("dbrow.giannes_cook_book") }
        onOpHeld1(COCKTAIL_GUIDE) { read("dbrow.blurberry_cocktail_guide") }
        onIfClose("interface.indexed_book") { player.resetAnim() }
    }

    private suspend fun ProtectedAccess.read(row: String) {
        val book = BooksRow.getRow(row)
        val pictures = book.picturesGamevals
        val spreads = book.pages.map { it.split(LINE_BREAK) }.chunked(2)
        val links = links(spreads.first())
        var spread = 0
        open(book.title, spreads, spread, links, pictures)
        anim("seq.human_readbook")
        while (true) {
            // The buttons close the book on the client, so every turn opens it again.
            val target =
                when (val pressed = pauseButton().component) {
                    PAGE_LEFT -> spread - 1
                    PAGE_RIGHT -> spread + 1
                    FIRST_PAGE -> 0
                    else -> if (spread == 0) links.indexOf(pressed) + 1 else spread
                }
            val previous = spread
            spread = target.coerceIn(spreads.indices)
            open(book.title, spreads, spread, links, pictures)
            if (spread != previous) {
                // UNVERIFIED: that this kind of book turns its pages like the others.
                val direction = if (spread > previous) "right" else "left"
                anim("seq.human_readbook_turn$direction")
                spotanim("spotanim.readbook_spotanim_turn$direction", height = TURN_HEIGHT)
            }
        }
    }

    private fun links(contents: List<List<String>>): List<String> =
        contents.flatMapIndexed { side, lines ->
            lines.withIndex().filter { isLink(it.value) }.map { index(side, it.index + 1) }
        }

    private fun isLink(line: String): Boolean = line.isNotEmpty() && !line.startsWith(HEADING)

    private fun ProtectedAccess.open(
        title: String,
        spreads: List<List<List<String>>>,
        spread: Int,
        links: List<String>,
        pictures: List<String>,
    ) {
        ifOpenMainModal("interface.indexed_book")
        runClientScript(
            "clientscript.[clientscript,book_indexed_init]".asRSCM(RSCMType.CLIENTSCRIPT),
            *BUTTONS.map { it.asRSCM(RSCMType.COMPONENT) }.toTypedArray(),
        )
        ifSetText("component.indexed_book:title", title)
        for ((side, name) in SIDES.withIndex()) {
            val page = spreads[spread].getOrElse(side) { emptyList() }
            for (line in 1..LINES_PER_PAGE) {
                val text = page.getOrElse(line - 1) { "" }
                val link = index(side, line)
                val linked = spread == 0 && link in links
                ifSetHide(link, !linked)
                ifSetText(link, if (linked) text else "")
                ifSetText("component.indexed_book:page_${name}_text_$line", if (linked) "" else text)
                if (linked) {
                    ifSetEvents(link, -1..-1, IfEvent.PauseButton)
                    runClientScript(
                        "clientscript.[clientscript,book_indexed_index_init]"
                            .asRSCM(RSCMType.CLIENTSCRIPT),
                        link.asRSCM(RSCMType.COMPONENT),
                    )
                }
            }
            ifSetText("component.indexed_book:page_${name}_number", "${spread * 2 + side + 1}")
        }
        val picture = pictures.getOrNull(spread - 1)
        ifSetHide(PICTURE, picture == null)
        if (picture != null) {
            ifSetObj(PICTURE, picture, PICTURE_ZOOM)
        }
        for (button in listOf(PAGE_LEFT, PAGE_RIGHT, FIRST_PAGE)) {
            ifSetEvents(button, -1..-1, IfEvent.PauseButton)
        }
        ifSetHide(PAGE_LEFT, spread == 0)
        ifSetHide(PAGE_RIGHT, spread == spreads.lastIndex)
        ifSetHide(FIRST_PAGE, spread == 0)
    }

    private fun index(side: Int, line: Int) =
        "component.indexed_book:page_${SIDES[side]}_index_$line"

    private companion object {
        const val LINE_BREAK = "<br>"
        const val HEADING = "<col="
        const val LINES_PER_PAGE = 15
        const val TURN_HEIGHT = 92
        const val PICTURE = "component.indexed_book:page_left_model_5"
        const val PICTURE_ZOOM = 200
        const val PAGE_LEFT = "component.indexed_book:page_left_button"
        const val PAGE_RIGHT = "component.indexed_book:page_right_button"
        const val FIRST_PAGE = "component.indexed_book:index_jump_button"
        val SIDES = listOf("left", "right")
        val BUTTONS =
            listOf(
                "component.indexed_book:close_button",
                "component.indexed_book:close_graphic",
                PAGE_LEFT,
                "component.indexed_book:page_left_graphic",
                PAGE_RIGHT,
                "component.indexed_book:page_right_graphic",
                FIRST_PAGE,
            )
    }
}
