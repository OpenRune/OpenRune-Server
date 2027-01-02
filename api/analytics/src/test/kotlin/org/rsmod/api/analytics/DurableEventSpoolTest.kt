package org.rsmod.api.analytics

import java.nio.file.Files
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DurableEventSpoolTest {
    @Test
    fun `replays unacked events after reopen`() {
        val dir = Files.createTempDirectory("analytics-spool")
        val spool = DurableEventSpool(dir)
        spool.open()
        spool.append { seq ->
            AnalyticsEvent("e1", seq, "PLAYER_LOGIN", 1L, "main", 1, 2, "{}")
        }
        spool.append { seq ->
            AnalyticsEvent("e2", seq, "XP_GAIN", 2L, "main", 1, 2, """{"xp":10}""")
        }
        spool.acknowledge(1)

        val reopened = DurableEventSpool(dir)
        reopened.open()
        val pending = reopened.pending(10)
        assertEquals(1, pending.size)
        assertEquals(2L, pending[0].sequence)
        assertEquals("XP_GAIN", pending[0].eventType)
        assertTrue(reopened.pendingCount() >= 1)
    }

    @Test
    fun `does not drop events when acknowledging a later sequence only after contiguous ack`() {
        val dir = Files.createTempDirectory("analytics-spool-ack")
        val spool = DurableEventSpool(dir)
        spool.open()
        spool.append { seq -> AnalyticsEvent("a", seq, "PLAYER_LOGIN", 1L, "main", 1, 1, "{}") }
        spool.append { seq -> AnalyticsEvent("b", seq, "PLAYER_LOGOUT", 2L, "main", 1, 1, "{}") }
        spool.acknowledge(2)
        assertEquals(0, spool.pending(10).size)
    }

    @Test
    fun `replays payload text that contains braces`() {
        val dir = Files.createTempDirectory("analytics-spool-json")
        val spool = DurableEventSpool(dir)
        spool.open()
        spool.append { seq ->
            AnalyticsEvent(
                "chat",
                seq,
                "CHAT_PUBLIC",
                1L,
                "main",
                1,
                2,
                """{"message":"hello {world} and }too{"}""",
            )
        }
        val pending = spool.pending(1)
        assertEquals(1, pending.size)
        assertTrue(pending[0].payloadJson.contains("hello {world} and }too{"))
    }
}
