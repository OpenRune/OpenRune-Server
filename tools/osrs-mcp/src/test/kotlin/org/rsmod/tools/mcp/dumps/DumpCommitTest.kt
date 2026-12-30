package org.rsmod.tools.mcp.dumps

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DumpCommitTest {
    @Test
    fun `parses revision and OpenRS2 cache id from the commit message`() {
        val commit =
            DumpCommit.parse(
                sha = "81fea55e41a2c35b05cc213e228df13ac6d17221",
                message = "2026-12-16b-rev243\n\nref: https://archive.openrs2.org/caches/runescape/2807",
            )
        assertNotNull(commit)
        assertEquals(243, commit.revision)
        assertEquals(2807, commit.cacheId)
        assertEquals("2026-12-16b-rev243", commit.label)
    }

    @Test
    fun `rejects commits that do not name a revision`() {
        assertNull(DumpCommit.parse("abc", "random cleanup"))
    }

    @Test
    fun `pins the newest dump for the game revision`() {
        val older =
            DumpCommit.parse(
                sha = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                message = "2026-12-01-rev243\n\nref: https://archive.openrs2.org/caches/runescape/2777",
            )!!
        val newer =
            DumpCommit.parse(
                sha = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
                message = "2026-12-16b-rev243\n\nref: https://archive.openrs2.org/caches/runescape/2807",
            )!!
        val otherRev =
            DumpCommit.parse(
                sha = "cccccccccccccccccccccccccccccccccccccccc",
                message = "2026-12-20-rev244\n\nref: https://archive.openrs2.org/caches/runescape/2810",
            )!!
        val picked = DumpCommit.latestForRevision(listOf(newer, older, otherRev), 243)
        assertEquals(newer.sha, picked?.sha)
    }
}
