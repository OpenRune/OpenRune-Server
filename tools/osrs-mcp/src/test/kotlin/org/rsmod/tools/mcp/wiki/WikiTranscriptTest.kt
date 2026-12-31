package org.rsmod.tools.mcp.wiki

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class WikiTranscriptTest {
    @Test
    fun `prefixes Transcript when the title is a quest or npc name`() {
        assertEquals("Transcript:Cook's Assistant", WikiTranscript.titleFor("Cook's Assistant"))
        assertEquals("Transcript:Cook", WikiTranscript.titleFor("Transcript:Cook"))
    }

    @Test
    fun `keeps transcript line breaks and marks the source wiki-only`() {
        val output =
            WikiTranscript.format(
                title = "Transcript:Cook's Assistant",
                source = "* '''Cook:''' What am I to do?\n* '''Player:''' What's wrong?",
                lastEdited = "2026-07-14T17:06:32Z",
                revisionId = "15263168",
            )
        assertContains(output, "wiki-only")
        assertContains(output, "Cook:''' What am I to do?")
        assertContains(output, "What's wrong?")
        assertContains(output, "2026-07-14T17:06:32Z")
    }
}
