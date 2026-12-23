package org.rsmod.content.areas.misc.fossilisland

import org.rsmod.api.config.constants
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.table.FossilIslandNoteRow
import org.rsmod.api.table.FossilIslandNotebookRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The notebook that fills up as its owner explores the island, and the loose notes to add to it. */
class IslandNotebook : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(NOTEBOOK) { readBook("Fossil Island Research Notes", pages()) }
        for (note in FossilIslandNoteRow.all()) {
            onOpHeld1(note.noteGameval) { readNote(note) }
            onOpHeldU(note.noteGameval, NOTEBOOK) { addNote(note, it.firstSlot) }
        }
    }

    fun ProtectedAccess.addNote(note: FossilIslandNoteRow, slot: Int) {
        if (vars[note.varbit] != 0) {
            mes(constants.dm_default)
            return
        }
        if (invDel(inv, note.noteGameval, 1, slot = slot).success) {
            vars[note.varbit] = 1
            mes("You add the page to your notebook.")
        }
    }

    private fun ProtectedAccess.readNote(note: FossilIslandNoteRow) {
        val text = note.text.split(LINE_BREAK)
        val first = (SCROLL_LINES.size - text.size) / 2
        ifOpenMainModal("interface.messagescroll_handwriting")
        for ((index, component) in SCROLL_LINES.withIndex()) {
            ifSetText(component, text.getOrElse(index - first) { "" })
        }
    }

    private fun ProtectedAccess.pages(): List<List<String>> {
        val lines = MutableList(PAGE_COUNT * LINE_COUNT) { "" }
        lines[0] = "Information and things I"
        lines[1] = "found on Fossil Island."
        lines[5] = "by ${player.displayName}"
        for (entry in FossilIslandNotebookRow.all()) {
            if (entry.varbits.none { vars[it] != 0 }) {
                continue
            }
            val start = (entry.page - 1) * LINE_COUNT + entry.line - 1
            for ((index, text) in entry.text.split(LINE_BREAK).withIndex()) {
                lines[start + index] = text
            }
        }
        return lines.chunked(LINE_COUNT).map { page ->
            if (page.all(String::isEmpty)) listOf("This page is empty.") else page
        }
    }

    private companion object {
        const val NOTEBOOK = "obj.fossil_note_book"
        const val LINE_BREAK = "<br>"
        const val PAGE_COUNT = 18
        const val LINE_COUNT = 15

        val SCROLL_LINES =
            listOf(
                "component.messagescroll_handwriting:messagescroll1_hw",
                "component.messagescroll_handwriting:messagescroll2_hw",
                "component.messagescroll_handwriting:messagescroll3_hw",
                "component.messagescroll_handwriting:messagescroll4_hw",
                "component.messagescroll_handwriting:messagescroll5_hw",
                "component.messagescroll_handwriting:messagescroll6_hw",
                "component.messagescroll_handwriting:messagescroll7_hw",
                "component.messagescroll_handwriting:messagescroll8_hw",
                "component.messagescroll_handwriting:messagescroll9_hw",
                "component.messagescroll_handwriting:messagescroll10_hw",
                "component.messagescroll_handwriting:messagescroll11_hw",
            )
    }
}
