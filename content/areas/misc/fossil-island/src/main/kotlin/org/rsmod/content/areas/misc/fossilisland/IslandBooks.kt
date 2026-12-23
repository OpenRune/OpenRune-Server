package org.rsmod.content.areas.misc.fossilisland

import dev.openrune.definition.type.widget.IfEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.table.BooksRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private const val PAGE_LEFT = "component.book:page_left_button"
private const val PAGE_RIGHT = "component.book:page_right_button"
private const val TURN_SPOTANIM_HEIGHT = 92

private val LEFT_LINES =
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
private val RIGHT_LINES =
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

internal fun ProtectedAccess.owns(obj: String): Boolean = obj in inv || obj in bank

/** Shows a book of up to 15 lines a page and turns its pages until the player closes it. */
internal suspend fun ProtectedAccess.readBook(title: String, pages: List<List<String>>) {
    val spreads = pages.chunked(2)
    var spread = 0
    showSpread(title, spreads, spread)
    anim("seq.human_readbook")
    while (true) {
        val forward = pauseButton().component == PAGE_RIGHT
        val turned = if (forward) spread + 1 else spread - 1
        if (turned !in spreads.indices) {
            showSpread(title, spreads, spread)
            continue
        }
        spread = turned
        showSpread(title, spreads, spread)
        if (forward) {
            anim("seq.human_readbook_turnright")
            spotanim("spotanim.readbook_spotanim_turnright", height = TURN_SPOTANIM_HEIGHT)
        } else {
            anim("seq.human_readbook_turnleft")
            spotanim("spotanim.readbook_spotanim_turnleft", height = TURN_SPOTANIM_HEIGHT)
        }
    }
}

private fun ProtectedAccess.showSpread(
    title: String,
    spreads: List<List<List<String>>>,
    spread: Int,
) {
    ifOpenMainModal("interface.book")
    ifSetText("component.book:title", title)
    ifSetEvents(PAGE_LEFT, -1..-1, IfEvent.PauseButton)
    ifSetEvents(PAGE_RIGHT, -1..-1, IfEvent.PauseButton)
    for ((side, lines) in listOf(LEFT_LINES, RIGHT_LINES).withIndex()) {
        val page = spreads[spread].getOrElse(side) { emptyList() }
        for ((index, line) in lines.withIndex()) {
            ifSetText(line, page.getOrElse(index) { "" })
        }
    }
    ifSetText("component.book:page_left_number", "${spread * 2 + 1}")
    ifSetText("component.book:page_right_number", "${spread * 2 + 2}")
    ifSetHide(PAGE_LEFT, spread == 0)
    ifSetHide(PAGE_RIGHT, spread == spreads.lastIndex)
}

/** The two diaries that are lying around on the island. */
class IslandBooks : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.fossil_swamp_corrupted_archaeologist") { searchCharles() }
        onOpLoc1("loc.fossil_lab_books_searchable") { searchBooks() }
        onOpHeld1(CHARLES_DIARY) { readDiary("dbrow.book_archaeologists_diary") }
        onOpHeld1(ANCIENT_DIARY) { readDiary("dbrow.book_ancient_diary") }
    }

    suspend fun ProtectedAccess.searchCharles() {
        if (owns(CHARLES_DIARY)) {
            mesbox("Doesn't look like he knows I'm here.")
            return
        }
        if (take(CHARLES_DIARY)) {
            vars["varbit.fossil_task_charles_diary"] = 1
            mes("You take the Archaeologist's diary.")
        }
    }

    suspend fun ProtectedAccess.searchBooks() {
        if (owns(ANCIENT_DIARY)) {
            mes("You search the pile of books but find nothing of interest.")
            return
        }
        if (take(ANCIENT_DIARY)) {
            vars["varbit.fossil_task_ancient_diary"] = 1
            soundSynth("synth.pick2")
            objbox(ANCIENT_DIARY, "You take an interesting looking book from the pile.")
        }
    }

    private fun ProtectedAccess.take(diary: String): Boolean {
        if (invAdd(inv, diary).success) {
            return true
        }
        // UNVERIFIED: no recording searches for a diary with a full inventory.
        mes("You don't have enough inventory space.")
        return false
    }

    private suspend fun ProtectedAccess.readDiary(row: String) {
        val book = BooksRow.getRow(row)
        readBook(book.title, book.pages.map { it.split("<br>") })
    }

    private companion object {
        const val CHARLES_DIARY = "obj.fossil_swamp_diary"
        const val ANCIENT_DIARY = "obj.fossil_dragonkin_diary"
    }
}
