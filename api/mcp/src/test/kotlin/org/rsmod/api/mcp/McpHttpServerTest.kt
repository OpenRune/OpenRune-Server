package org.rsmod.api.mcp

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import java.net.Socket
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class McpHttpServerTest {
    private val double =
        object : McpTool("double", "Doubles.", listOf(McpField.integer("x", "A number.", true))) {
            override fun call(args: McpArgs): Any = mapOf("doubled" to args.int("x") * 2)
        }
    private val server = McpHttpServer(0, McpProtocol(listOf(double)), DashboardFiles(), ClientLink(1))

    @BeforeEach fun start() = server.start()

    @AfterEach fun stop() = server.stop()

    @Test
    fun `turns away other web pages`() {
        val body = call("double", """{"x": 2}""")
        assertEquals(403, send("POST /mcp", body, "Origin" to "https://evil.example").status)
        assertEquals(403, send("GET /log", host = "evil.example:${server.port}").status)
        assertEquals(403, send("GET /log", host = "127.0.0.1.evil.example").status)
        assertEquals(0, send("GET /log").json["entries"].size())

        val own = "http://localhost:${server.port}"
        assertEquals(200, send("POST /mcp", body, "Origin" to own).status)
    }

    @Test
    fun `answers calls and logs all but the quiet ones`() {
        val good = send("POST /mcp", call("double", """{"x": 21}""")).json["result"]
        assertEquals("""{"doubled":42}""", good["content"][0]["text"].asText())
        assertEquals(false, good["isError"].asBoolean())

        val bad = send("POST /mcp", call("double", "{}")).json["result"]
        assertEquals("x is required.", bad["content"][0]["text"].asText())
        assertTrue(bad["isError"].asBoolean())

        val quiet = """{"openrune/dashboard": true, "openrune/quiet": true}"""
        send("POST /mcp", call("double", """{"x": 1}""", quiet))

        val log = send("GET /log?after=1").json
        assertEquals(2, log["last"].asInt())
        assertEquals(listOf(true), log["entries"].map { it["isError"].asBoolean() })
    }

    @Test
    fun `serves nothing outside the dashboard`() {
        assertEquals(200, send("GET /").status)
        for (path in listOf("/../McpService.class", "/%2e%2e/McpService.class", "/core/")) {
            assertEquals(404, send("GET $path").status, path)
        }
    }

    @Test
    fun `passes requests on to a client, if one is running`() {
        assertEquals(204, send("GET /client/log").status)

        val page = McpHttpServer(0, McpProtocol(listOf()), DashboardFiles(), ClientLink(server.port))
        page.start()
        try {
            val host = "127.0.0.1:${page.port}"
            val body = call("double", """{"x": 4}""")
            val answer = send("POST /client/mcp", body, host = host, port = page.port)
            assertEquals("""{"doubled":8}""", answer.json["result"]["content"][0]["text"].asText())
            val log = send("GET /client/log?after=0", host = host, port = page.port)
            assertEquals(1, log.json["entries"].size())
        } finally {
            page.stop()
        }
    }

    private fun call(tool: String, args: String, meta: String = "{}"): String =
        """{"jsonrpc": "2.0", "id": 1, "method": "tools/call",
            "params": {"name": "$tool", "arguments": $args, "_meta": $meta}}"""

    /** Java's own HTTP clients refuse to send a made-up Host header, so this talks plain HTTP. */
    private fun send(
        request: String,
        body: String = "",
        vararg headers: Pair<String, String>,
        host: String = "127.0.0.1:${server.port}",
        port: Int = server.port,
    ): Response =
        Socket("127.0.0.1", port).use { socket ->
            val lines =
                listOf("$request HTTP/1.1", "Host: $host", "Connection: close") +
                    "Content-Length: ${body.toByteArray().size}" +
                    headers.map { (name, value) -> "$name: $value" }
            val message = lines.joinToString("\r\n") + "\r\n\r\n" + body
            socket.getOutputStream().write(message.toByteArray())
            val answer = socket.getInputStream().readBytes().decodeToString()
            Response(answer.substring(9, 12).toInt(), answer.substringAfter("\r\n\r\n"))
        }

    private class Response(val status: Int, private val body: String) {
        val json: JsonNode
            get() = ObjectMapper().readTree(body)
    }
}
