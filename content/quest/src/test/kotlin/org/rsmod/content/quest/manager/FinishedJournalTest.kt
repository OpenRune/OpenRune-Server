package org.rsmod.content.quest.manager

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FinishedJournalTest {
    @Test
    fun `strikes text lines and leaves blank and coloured ones alone`() {
        val journal =
            buildFinishedJournal(
                """
                I helped the dwarves.

                <blue>I can now buy a cannon.</blue>
                """,
                spaced = true,
                miniquest = false,
                after = listOf("", "<blue>Reward</blue>"),
            )
        assertEquals(
            listOf(
                "<str>I helped the dwarves.</str>",
                "",
                "<blue>I can now buy a cannon.</blue>",
                "",
                "<col=ff0000>QUEST COMPLETE!",
                "",
                "<blue>Reward</blue>",
            ),
            journal.lines(),
        )
    }

    @Test
    fun `unspaced miniquest journal puts its heading straight after the text`() {
        val journal =
            buildFinishedJournal("Done.", spaced = false, miniquest = true, after = emptyList())
        assertEquals(
            listOf("<str>Done.</str>", "<col=ff0000>MINIQUEST COMPLETE!"),
            journal.lines(),
        )
    }
}
