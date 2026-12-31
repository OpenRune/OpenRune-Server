package org.rsmod.content.minigames.arceuuslibrary

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.table.ArceuusLibraryBooksRow
import org.rsmod.api.table.BooksRow
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LibraryBookScript
@Inject
constructor(private val books: LibraryBooks, private val quest: DepthsOfDespairQuest) :
    PluginScript() {
    private var Player.leftPage by intVarp("varp.pagepos")

    override fun ScriptContext.startup() {
        for (book in books.all) {
            onOpHeld1(book.book) {
                if (book.id == books.envoy.id) {
                    quest.advance(
                        player,
                        DepthsOfDespairQuest.STAGE_FIND_ENVOY,
                        DepthsOfDespairQuest.STAGE_FIND_ARTUR,
                    )
                }
                when (book.bookGameval) {
                    in LETTERS -> readLetter(book.text)
                    in POEMS -> readPoem(book.text)
                    else -> readBook(book.text)
                }
            }
            onOpHeld5(book.book) { discard(book, it.slot) }
        }
        val accord = books.all.first { it.bookGameval == "obj.arceuus_library_twillaccord" }
        onOpHeld1(DepthsOfDespairQuest.ACCORD) { readBook(accord.text) }
    }

    private fun ProtectedAccess.discard(book: ArceuusLibraryBooksRow, slot: Int) {
        if (invDel(inv, book.bookGameval, slot = slot).success) {
            soundSynth("synth.put_down")
        }
    }

    // UNVERIFIED: that the player does not hold up the letters and the poems like a book.
    private fun ProtectedAccess.readLetter(book: BooksRow) {
        val lines = book.pages.single().split(LINE_BREAK)
        ifSetText("component.letterscroll:lj_title", "<col=3f3f3f>${book.title}</col>")
        for ((index, component) in LETTER_LINES.withIndex()) {
            ifSetText(component, lines.getOrElse(index) { "" })
        }
        ifOpenMainModal("interface.letterscroll")
    }

    private fun ProtectedAccess.readPoem(book: BooksRow) {
        ifOpenMainModal("interface.longscroll")
        runClientScript(
            "clientscript.[clientscript,longscroll_setup]".asRSCM(RSCMType.CLIENTSCRIPT),
            book.title,
            book.pages.single(),
        )
    }

    private suspend fun ProtectedAccess.readBook(book: BooksRow) {
        player.leftPage = 0
        anim("seq.human_readbook")
        openPages(book)
        while (true) {
            // The page buttons close the book on the client, so every turn opens it again.
            when (pauseButton().component) {
                PAGE_LEFT -> turnPage(book, forward = false)
                PAGE_RIGHT -> turnPage(book, forward = true)
                else -> openPages(book)
            }
        }
    }

    private fun ProtectedAccess.turnPage(book: BooksRow, forward: Boolean) {
        val target = player.leftPage + if (forward) 2 else -2
        if (target in book.pages.indices) {
            player.leftPage = target
            if (forward) {
                spotanim("spotanim.readbook_spotanim_turnright", height = TURN_HEIGHT)
                anim("seq.human_readbook_turnright")
            } else {
                spotanim("spotanim.readbook_spotanim_turnleft", height = TURN_HEIGHT)
                anim("seq.human_readbook_turnleft")
            }
        }
        openPages(book)
    }

    private fun ProtectedAccess.openPages(book: BooksRow) {
        val left = player.leftPage
        ifSetText("component.book:title", book.title)
        ifSetText("component.book:page_left_number", "${left + 1}")
        ifSetText("component.book:page_right_number", "${left + 2}")
        writePage(LEFT_LINES, LEFT_MODELS, book.pages.getOrNull(left))
        writePage(RIGHT_LINES, RIGHT_MODELS, book.pages.getOrNull(left + 1))
        ifSetHide(PAGE_RIGHT, left + 2 >= book.pages.size)
        ifSetHide(PAGE_LEFT, left == 0)
        ifOpenMainModal("interface.book")
    }

    private fun ProtectedAccess.writePage(
        lines: List<String>,
        models: List<String>,
        page: String?,
    ) {
        val text = page.orEmpty().split(LINE_BREAK)
        for ((index, line) in lines.withIndex()) {
            ifSetText(line, text.getOrElse(index) { "" })
            ifSetHide(models[index], true)
        }
    }

    private companion object {
        const val LINE_BREAK = "<br>"
        const val TURN_HEIGHT = 92
        const val PAGE_LEFT = "component.book:page_left_button"
        const val PAGE_RIGHT = "component.book:page_right_button"
        val LETTERS = setOf("obj.arceuus_library_hosidiusletter", "obj.arceuus_library_byrnespeech")
        val POEMS =
            setOf(
                "obj.arceuus_library_killingking",
                "obj.arceuus_library_radajourney",
                "obj.arceuus_library_tristessatragedy",
            )
        val LEFT_LINES =
            listOf(
                "component.book:page_left_text_1",
                "component.book:page_left_text_2",
                "component.book:page_left_text_3",
                "component.book:page_left_text_4",
                "component.book:page_left_text_5",
                "component.book:page_left_text_6",
                "component.book:page_left_text_7",
                "component.book:page_left_text_8",
                "component.book:page_left_text_9",
                "component.book:page_left_text_10",
                "component.book:page_left_text_11",
                "component.book:page_left_text_12",
                "component.book:page_left_text_13",
                "component.book:page_left_text_14",
                "component.book:page_left_text_15",
            )
        val RIGHT_LINES =
            listOf(
                "component.book:page_right_text_1",
                "component.book:page_right_text_2",
                "component.book:page_right_text_3",
                "component.book:page_right_text_4",
                "component.book:page_right_text_5",
                "component.book:page_right_text_6",
                "component.book:page_right_text_7",
                "component.book:page_right_text_8",
                "component.book:page_right_text_9",
                "component.book:page_right_text_10",
                "component.book:page_right_text_11",
                "component.book:page_right_text_12",
                "component.book:page_right_text_13",
                "component.book:page_right_text_14",
                "component.book:page_right_text_15",
            )
        val LEFT_MODELS =
            listOf(
                "component.book:page_left_model_1",
                "component.book:page_left_model_2",
                "component.book:page_left_model_3",
                "component.book:page_left_model_4",
                "component.book:page_left_model_5",
                "component.book:page_left_model_6",
                "component.book:page_left_model_7",
                "component.book:page_left_model_8",
                "component.book:page_left_model_9",
                "component.book:page_left_model_10",
                "component.book:page_left_model_11",
                "component.book:page_left_model_12",
                "component.book:page_left_model_13",
                "component.book:page_left_model_14",
                "component.book:page_left_model_15",
            )
        val RIGHT_MODELS =
            listOf(
                "component.book:page_right_model_1",
                "component.book:page_right_model_2",
                "component.book:page_right_model_3",
                "component.book:page_right_model_4",
                "component.book:page_right_model_5",
                "component.book:page_right_model_6",
                "component.book:page_right_model_7",
                "component.book:page_right_model_8",
                "component.book:page_right_model_9",
                "component.book:page_right_model_10",
                "component.book:page_right_model_11",
                "component.book:page_right_model_12",
                "component.book:page_right_model_13",
                "component.book:page_right_model_14",
                "component.book:page_right_model_15",
            )
        val LETTER_LINES =
            listOf(
                "component.letterscroll:lj1",
                "component.letterscroll:lj2",
                "component.letterscroll:lj3",
                "component.letterscroll:lj4",
                "component.letterscroll:lj5",
                "component.letterscroll:lj6",
                "component.letterscroll:lj7",
                "component.letterscroll:lj8",
                "component.letterscroll:lj9",
                "component.letterscroll:lj10",
                "component.letterscroll:lj11",
                "component.letterscroll:lj12",
                "component.letterscroll:lj13",
                "component.letterscroll:lj14",
                "component.letterscroll:lj15",
                "component.letterscroll:lj16",
                "component.letterscroll:lj17",
                "component.letterscroll:lj18",
                "component.letterscroll:lj19",
                "component.letterscroll:lj20",
                "component.letterscroll:lj21",
                "component.letterscroll:lj22",
                "component.letterscroll:lj23",
                "component.letterscroll:lj24",
                "component.letterscroll:lj25",
                "component.letterscroll:lj26",
                "component.letterscroll:lj27",
                "component.letterscroll:lj28",
                "component.letterscroll:lj29",
                "component.letterscroll:lj30",
                "component.letterscroll:lj31",
                "component.letterscroll:lj32",
                "component.letterscroll:lj33",
                "component.letterscroll:lj34",
                "component.letterscroll:lj35",
                "component.letterscroll:lj36",
                "component.letterscroll:lj37",
                "component.letterscroll:lj38",
                "component.letterscroll:lj39",
                "component.letterscroll:lj40",
            )
    }
}
