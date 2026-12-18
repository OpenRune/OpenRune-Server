package org.rsmod.content.quest.area.corsaircove

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.content.quest.manager.journalLines

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class CorsairCurseJournalTest {
    @Test
    fun `completed journal matches captured layout`() {
        val raw =
            CorsairCurseJournal.build(
                progress = CorsairCurseStage.Complete,
                cabinBoy = CorsairCurseCounts.ColinReassured,
                cook = CorsairCurseCounts.GnocciReassured,
                thief = CorsairCurseCounts.ArsenReassured,
                navigator = CorsairCurseCounts.IthoiInterviewed,
                traitorFlags = TraitorGnocci or TraitorArsen,
                completed = true,
            ).joinToString("\n")
        val lines = journalLines(raw)

        assertEquals(75, lines.size)
        assertEquals(
            "<str>I met the Corsair Captain at the crossroads north of Port",
            lines[0],
        )
        assertEquals(
            "<str>He challenged me to prove he was faking his own illness.",
            lines[58],
        )
        assertEquals(
            "<col=000080>For helping the Corsairs, I received <col=800000>2 Quest Points" +
                "<col=000080> and",
            lines[70],
        )
        assertEquals(
            "<col=000080>access to the facilities of <col=800000>Corsair Cove<col=000080>.",
            lines[71],
        )
        assertEquals(
            "<col=000080>I can travel to <col=800000>Corsair Cove<col=000080> via the " +
                "Corsairs' ship, which is",
            lines[73],
        )
        assertEquals(
            "<col=000080>moored west of <col=800000>Rimmington<col=000080>.",
            lines[74],
        )
    }

    @Test
    fun `confessed block wraps colours like the capture`() {
        val raw =
            CorsairCurseJournal.build(
                progress = CorsairCurseStage.IthoiConfessed,
                cabinBoy = CorsairCurseCounts.ColinReassured,
                cook = CorsairCurseCounts.GnocciReassured,
                thief = CorsairCurseCounts.ArsenReassured,
                navigator = CorsairCurseCounts.IthoiInterviewed,
                traitorFlags = TraitorGnocci or TraitorArsen,
                completed = false,
            ).joinToString("\n")
        val lines = journalLines(raw)

        assertEquals(58, lines.size)
        assertEquals(
            "<col=800000>Ithoi the Navigator<col=000080> admitted " +
                "<col=800000>poisoning the dinner<col=000080> and",
            lines[54],
        )
        assertEquals(
            "<col=000080><col=800000>pretending to be sick<col=000080> so that the " +
                "<col=800000>Corsairs<col=000080> would think they",
            lines[55],
        )
        assertEquals(
            "<col=000080>were <col=800000>cursed<col=000080>, and would therefore want him " +
                "to stay on the",
            lines[56],
        )
        assertEquals("<col=000080>crew.", lines[57])
    }

    @Test
    fun `challenged block is reworded only when struck`() {
        val active =
            CorsairCurseJournal.build(
                progress = CorsairCurseStage.IthoiChallenged,
                cabinBoy = CorsairCurseCounts.ColinReassured,
                cook = CorsairCurseCounts.GnocciReassured,
                thief = CorsairCurseCounts.ArsenReassured,
                navigator = CorsairCurseCounts.IthoiInterviewed,
                traitorFlags = TraitorGnocci or TraitorArsen,
                completed = false,
            ).joinToString("\n")
        assertTrue(
            active.contains(
                "He challenged me to <red>prove</red> that he was faking his own " +
                    "<red>illness</red>."
            )
        )
        assertFalse(active.contains("<red>prove</red> he was faking"))

        val struck =
            CorsairCurseJournal.build(
                progress = CorsairCurseStage.IthoiExposed,
                cabinBoy = CorsairCurseCounts.ColinReassured,
                cook = CorsairCurseCounts.GnocciReassured,
                thief = CorsairCurseCounts.ArsenReassured,
                navigator = CorsairCurseCounts.IthoiInterviewed,
                traitorFlags = TraitorGnocci or TraitorArsen,
                completed = false,
            ).joinToString("\n")
        assertTrue(struck.contains("<str>He challenged me to prove he was faking his own illness.</str>"))
    }

    @Test
    fun `traitor reports render in the order they were heard`() {
        fun reportIndexes(flags: Int): Pair<Int, Int> {
            val lines =
                journalLines(
                    CorsairCurseJournal.build(
                        progress = CorsairCurseStage.ArsenNamedMotive,
                        cabinBoy = CorsairCurseCounts.ColinReassured,
                        cook = CorsairCurseCounts.GnocciReassured,
                        thief = CorsairCurseCounts.ArsenReassured,
                        navigator = CorsairCurseCounts.IthoiInterviewed,
                        traitorFlags = flags,
                        completed = false,
                    ).joinToString("\n")
                )
            val gnocci = lines.indexOfFirst { it.contains("had prepared the") }
            val arsen = lines.indexOfFirst { it.contains("might be about to get") }
            assertTrue(gnocci >= 0)
            assertTrue(arsen >= 0)
            return gnocci to arsen
        }

        val (gnocciFirst, arsenFirst) = reportIndexes(TraitorGnocci or TraitorArsen)
        assertTrue(gnocciFirst < arsenFirst)

        val (gnocciSecond, arsenSecond) =
            reportIndexes(TraitorGnocci or TraitorArsen or TraitorArsenFirst)
        assertTrue(arsenSecond < gnocciSecond)
    }

    @Test
    fun `unstarted journal has the start sentence`() {
        val raw =
            CorsairCurseJournal.build(
                progress = 0,
                cabinBoy = 0,
                cook = 0,
                thief = 0,
                navigator = 0,
                traitorFlags = 0,
                completed = false,
            )
        assertEquals(
            listOf(
                "<blue>I can start this quest by talking to <red>Captain Tock</red> north of " +
                    "<red>Port Sarim</red>.</blue>"
            ),
            raw,
        )
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(241).close()
        }
    }
}
