package org.rsmod.tools.mcp.dumps

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DumpNpcIndexTest {
    @Test
    fun `extracts a numbered dump entry`() {
        val text =
            """
            // 239 
            [king_dragon] 
            size=5 
            vislevel=276 
            name=King Black Dragon 
            
            // 240 
            [black_demon] 
            name=Black demon 
            """.trimIndent()
        val entries = DumpNpcIndex.parse(text)
        val kbd = entries.getValue(239)
        assertEquals("King Black Dragon", kbd.name)
        assertTrue(kbd.body.contains("size=5"))
        val hits = DumpNpcIndex.search(entries, query = "king black", id = null, limit = 10)
        assertEquals(listOf(239), hits.map { it.id })
    }
}
