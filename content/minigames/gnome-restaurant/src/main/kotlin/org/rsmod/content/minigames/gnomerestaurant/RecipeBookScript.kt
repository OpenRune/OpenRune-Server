package org.rsmod.content.minigames.gnomerestaurant

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.table.BooksRow
import org.rsmod.game.entity.Player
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
        onIfClose("interface.indexed_book") { putDown(player) }
    }

    /** Other books share the interface. */
    private fun putDown(player: Player) {
        if (player.isReadingRecipes) {
            player.isReadingRecipes = false
            player.resetAnim()
        }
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
                val forward = spread > previous
                anim(if (forward) TURN_RIGHT else TURN_LEFT)
                spotanim(if (forward) RIGHT_PAGE else LEFT_PAGE, height = TURN_HEIGHT)
            }
        }
    }

    private fun links(contents: List<List<String>>): List<String> =
        contents.flatMapIndexed { side, lines ->
            lines.withIndex().filter { isLink(it.value) }.map { SIDES[side].links[it.index] }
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
        player.isReadingRecipes = true
        runClientScript(
            "clientscript.[clientscript,book_indexed_init]".asRSCM(RSCMType.CLIENTSCRIPT),
            *BUTTONS.map { it.asRSCM(RSCMType.COMPONENT) }.toTypedArray(),
        )
        ifSetText("component.indexed_book:title", title)
        for ((index, side) in SIDES.withIndex()) {
            val page = spreads[spread].getOrElse(index) { emptyList() }
            for ((line, link) in side.links.withIndex()) {
                val text = page.getOrElse(line) { "" }
                val linked = spread == 0 && link in links
                ifSetHide(link, !linked)
                ifSetText(link, if (linked) text else "")
                ifSetText(side.lines[line], if (linked) "" else text)
                if (linked) {
                    ifSetEvents(link, -1..-1, IfEvent.PauseButton)
                    runClientScript(
                        "clientscript.[clientscript,book_indexed_index_init]"
                            .asRSCM(RSCMType.CLIENTSCRIPT),
                        link.asRSCM(RSCMType.COMPONENT),
                    )
                }
            }
            ifSetText(side.number, "${spread * 2 + index + 1}")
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

    /** The components of a page: its lines, the links in their place and the page number. */
    private class Side(val lines: List<String>, val links: List<String>, val number: String)

    private companion object {
        const val LINE_BREAK = "<br>"
        const val HEADING = "<col="
        const val TURN_LEFT = "seq.human_readbook_turnleft"
        const val TURN_RIGHT = "seq.human_readbook_turnright"
        const val LEFT_PAGE = "spotanim.readbook_spotanim_turnleft"
        const val RIGHT_PAGE = "spotanim.readbook_spotanim_turnright"
        const val TURN_HEIGHT = 92
        const val PICTURE = "component.indexed_book:page_left_model_5"
        const val PICTURE_ZOOM = 200
        const val PAGE_LEFT = "component.indexed_book:page_left_button"
        const val PAGE_RIGHT = "component.indexed_book:page_right_button"
        const val FIRST_PAGE = "component.indexed_book:index_jump_button"
        val SIDES =
            listOf(
                Side(
                    lines =
                        listOf(
                            "component.indexed_book:page_left_text_1",
                            "component.indexed_book:page_left_text_2",
                            "component.indexed_book:page_left_text_3",
                            "component.indexed_book:page_left_text_4",
                            "component.indexed_book:page_left_text_5",
                            "component.indexed_book:page_left_text_6",
                            "component.indexed_book:page_left_text_7",
                            "component.indexed_book:page_left_text_8",
                            "component.indexed_book:page_left_text_9",
                            "component.indexed_book:page_left_text_10",
                            "component.indexed_book:page_left_text_11",
                            "component.indexed_book:page_left_text_12",
                            "component.indexed_book:page_left_text_13",
                            "component.indexed_book:page_left_text_14",
                            "component.indexed_book:page_left_text_15",
                        ),
                    links =
                        listOf(
                            "component.indexed_book:page_left_index_1",
                            "component.indexed_book:page_left_index_2",
                            "component.indexed_book:page_left_index_3",
                            "component.indexed_book:page_left_index_4",
                            "component.indexed_book:page_left_index_5",
                            "component.indexed_book:page_left_index_6",
                            "component.indexed_book:page_left_index_7",
                            "component.indexed_book:page_left_index_8",
                            "component.indexed_book:page_left_index_9",
                            "component.indexed_book:page_left_index_10",
                            "component.indexed_book:page_left_index_11",
                            "component.indexed_book:page_left_index_12",
                            "component.indexed_book:page_left_index_13",
                            "component.indexed_book:page_left_index_14",
                            "component.indexed_book:page_left_index_15",
                        ),
                    number = "component.indexed_book:page_left_number",
                ),
                Side(
                    lines =
                        listOf(
                            "component.indexed_book:page_right_text_1",
                            "component.indexed_book:page_right_text_2",
                            "component.indexed_book:page_right_text_3",
                            "component.indexed_book:page_right_text_4",
                            "component.indexed_book:page_right_text_5",
                            "component.indexed_book:page_right_text_6",
                            "component.indexed_book:page_right_text_7",
                            "component.indexed_book:page_right_text_8",
                            "component.indexed_book:page_right_text_9",
                            "component.indexed_book:page_right_text_10",
                            "component.indexed_book:page_right_text_11",
                            "component.indexed_book:page_right_text_12",
                            "component.indexed_book:page_right_text_13",
                            "component.indexed_book:page_right_text_14",
                            "component.indexed_book:page_right_text_15",
                        ),
                    links =
                        listOf(
                            "component.indexed_book:page_right_index_1",
                            "component.indexed_book:page_right_index_2",
                            "component.indexed_book:page_right_index_3",
                            "component.indexed_book:page_right_index_4",
                            "component.indexed_book:page_right_index_5",
                            "component.indexed_book:page_right_index_6",
                            "component.indexed_book:page_right_index_7",
                            "component.indexed_book:page_right_index_8",
                            "component.indexed_book:page_right_index_9",
                            "component.indexed_book:page_right_index_10",
                            "component.indexed_book:page_right_index_11",
                            "component.indexed_book:page_right_index_12",
                            "component.indexed_book:page_right_index_13",
                            "component.indexed_book:page_right_index_14",
                            "component.indexed_book:page_right_index_15",
                        ),
                    number = "component.indexed_book:page_right_number",
                ),
            )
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
