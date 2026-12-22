package org.rsmod.content.skills.woodcutting

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.rsmod.content.skills.woodcutting.scripts.entLogs

class EntLogsTest {
    @Test
    fun `better logs open up at the documented levels`() {
        val dragonAxe = 61
        fun possible(level: Int) = (1..level + dragonAxe).mapNotNull { entLogs(level, it) }.toSet()

        assertEquals(null, entLogs(level = 99, roll = 10))
        assertFalse("obj.cert_yew_logs" in possible(60))
        assertEquals("obj.cert_yew_logs", entLogs(level = 61, roll = 76))
        assertFalse("obj.cert_magic_logs" in possible(74))
        assertEquals("obj.cert_magic_logs", entLogs(level = 75, roll = 76))
        assertFalse("obj.cert_logs" in possible(46))
    }
}
