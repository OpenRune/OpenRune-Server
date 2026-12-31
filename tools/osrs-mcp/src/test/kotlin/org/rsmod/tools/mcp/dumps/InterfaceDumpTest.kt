package org.rsmod.tools.mcp.dumps

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import org.rsmod.tools.mcp.EvidenceRuntime

class InterfaceDumpTest {
    @Test
    fun `parses dump if3 components ops and onload`() {
        val dump =
            InterfaceDump(
                EvidenceRuntime(
                    HttpClient(MockEngine { respond("") }),
                ),
            )
        val text =
            """
            // 12:3
            [title]
            type=text
            y=6
            width=476
            height=24
            layer=universe
            text=Bank
            op1=Close
            onload=bankmain_init
            """.trimIndent()
        val components = dump.parseComponents(text)
        assertEquals(1, components.size)
        val title = components.single()
        assertEquals("12:3", title.id)
        assertEquals("title", title.name)
        assertEquals("text", title.type)
        assertEquals("universe", title.parent)
        assertEquals("Bank", title.text)
        assertContains(title.ops, "Close")
        assertEquals("bankmain_init", title.onLoad)
    }
}
