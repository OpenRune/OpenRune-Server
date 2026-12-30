package org.rsmod.api.mcp

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import com.fasterxml.jackson.module.kotlin.convertValue
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper

/** Answers MCP's JSON-RPC messages. */
internal class McpProtocol(
    tools: Collection<McpTool>,
    private val client: ClientLink? = null,
) {
    private val tools = tools.sortedBy(McpTool::name).associateBy(McpTool::name)
    private val log = McpActivityLog()
    private val startedAt = System.currentTimeMillis()

    @Volatile private var clientReady = false
    @Volatile private var clientToolsCache: Pair<Long, List<Map<String, Any>>>? = null

    /** The response to a message or a batch of them, null when there is nothing to answer. */
    fun handle(body: ByteArray): JsonNode? {
        val message =
            runCatching { JSON.readTree(body) }.getOrNull()
                ?: return error(id = null, PARSE_ERROR, "The request is not valid JSON.")
        if (!message.isArray) {
            return answer(message)
        }
        val answers = message.mapNotNull(::answer)
        return if (answers.isEmpty()) null else JSON.createArrayNode().addAll(answers)
    }

    /** What the dashboard polls: calls after [lastId] and what the server is. */
    fun activitySince(lastId: Long): JsonNode {
        val (last, calls) = log.since(lastId)
        return JSON.valueToTree(
            mapOf(
                "last" to last,
                "entries" to calls,
                "tools" to tools.keys,
                "server" to SERVER_NAME,
                "version" to VERSION,
                "startedAt" to startedAt,
            )
        )
    }

    private fun answer(message: JsonNode): ObjectNode? {
        val id = message.get("id")
        val params = message.path("params")
        return when (val method = message.path("method").asText()) {
            "" -> error(id, INVALID_REQUEST, "The request names no method.")
            "initialize" -> result(id, initialize(params))
            "ping" -> result(id, emptyMap<String, Any>())
            "tools/list" -> result(id, mapOf("tools" to listedTools()))
            "tools/call" -> callTool(id, params)
            else -> if (id == null) null else error(id, UNKNOWN_METHOD, "No method $method.")
        }
    }

    private fun initialize(params: JsonNode): Map<String, Any> =
        mapOf(
            "protocolVersion" to params.path("protocolVersion").asText(PROTOCOL_VERSION),
            "capabilities" to mapOf("tools" to emptyMap<String, Any>()),
            "serverInfo" to mapOf("name" to SERVER_NAME, "version" to VERSION),
            "instructions" to INSTRUCTIONS,
        )

    private fun listedTools(): List<Map<String, Any>> {
        val server = tools.values.map(::describe)
        val remote = clientTools()
        return server + remote
    }

    private fun clientTools(): List<Map<String, Any>> {
        val link = client ?: return emptyList()
        val cached = clientToolsCache
        if (cached != null && System.currentTimeMillis() - cached.first < 5_000) {
            return cached.second
        }
        ensureClient(link)
        val body =
            """{"jsonrpc":"2.0","id":1,"method":"tools/list","params":{}}""".toByteArray()
        val answer = link.rpc(body) ?: return emptyList()
        val tools = runCatching { JSON.readTree(answer).path("result").path("tools") }.getOrNull()
        if (tools == null || !tools.isArray) {
            return emptyList()
        }
        val listed = tools.mapNotNull { tool ->
            val name = tool.path("name").asText()
            if (name.isBlank()) {
                return@mapNotNull null
            }
            mapOf(
                "name" to "client_$name",
                "description" to
                    ("Client: " + tool.path("description").asText("Game client tool.")),
                "inputSchema" to
                    (JSON.convertValue(tool.path("inputSchema"), Map::class.java)
                        ?: mapOf("type" to "object")),
                "annotations" to mapOf("readOnlyHint" to false),
            )
        }
        clientToolsCache = System.currentTimeMillis() to listed
        return listed
    }

    private fun describe(tool: McpTool): Map<String, Any> =
        mapOf(
            "name" to tool.name,
            "description" to tool.description,
            "inputSchema" to
                mapOf(
                    "type" to "object",
                    "properties" to
                        tool.fields.associate { it.name to describe(it) },
                    "required" to tool.fields.filter(McpField::required).map(McpField::name),
                ),
            "annotations" to mapOf("readOnlyHint" to tool.readOnly),
        )

    private fun describe(field: McpField): Map<String, Any> {
        val schema = mapOf("type" to field.type, "description" to field.help)
        return if (field.options.isEmpty()) schema else schema + ("enum" to field.options)
    }

    private fun callTool(id: JsonNode?, params: JsonNode): ObjectNode {
        val name = params.path("name").asText()
        if (name.startsWith(CLIENT_PREFIX)) {
            return callClient(id, params, name.removePrefix(CLIENT_PREFIX))
        }
        val tool = tools[name] ?: return error(id, INVALID_PARAMS, "No tool called '$name'.")
        val args: Map<String, Any?> = JSON.convertValue(params.path("arguments")) ?: emptyMap()
        val meta = params.path("_meta")

        val start = System.nanoTime()
        val answer = runCatching { tool.call(McpArgs(args)) }
        val text =
            answer.fold(
                onSuccess = { it as? String ?: JSON.writeValueAsString(it) },
                onFailure = { it.message ?: it.toString() },
            )
        val fromDashboard = meta.path("openrune/dashboard").asBoolean()
        // The dashboard's own background reads would only bury the calls worth seeing.
        if (!fromDashboard || !meta.path("openrune/quiet").asBoolean()) {
            val durationMs = (System.nanoTime() - start) / 1_000_000
            val outcome =
                McpActivityLog.Outcome(text, answer.isFailure, durationMs, fromDashboard)
            log.record(tool, args, outcome)
        }
        val content = listOf(mapOf("type" to "text", "text" to text))
        return result(id, mapOf("content" to content, "isError" to answer.isFailure))
    }

    private fun callClient(id: JsonNode?, params: JsonNode, name: String): ObjectNode {
        val link = client ?: return error(id, INVALID_PARAMS, "No client MCP is linked.")
        ensureClient(link)
        val payload =
            JSON.createObjectNode()
                .put("jsonrpc", "2.0")
                .put("id", 1)
                .put("method", "tools/call")
        val callParams = JSON.createObjectNode().put("name", name)
        callParams.set<JsonNode>("arguments", params.path("arguments"))
        payload.set<JsonNode>("params", callParams)
        val answer =
            link.rpc(JSON.writeValueAsBytes(payload))
                ?: return error(id, INVALID_PARAMS, "No game client with the developer plugin is running.")
        val tree = runCatching { JSON.readTree(answer) }.getOrNull()
            ?: return error(id, INVALID_PARAMS, "The client MCP returned invalid JSON.")
        val result = tree.get("result")
        if (result != null) {
            return result(id, JSON.convertValue(result, Map::class.java) ?: emptyMap<String, Any>())
        }
        val message = tree.path("error").path("message").asText("The client tool failed.")
        return error(id, INVALID_PARAMS, message)
    }

    private fun ensureClient(link: ClientLink) {
        if (clientReady) {
            return
        }
        val init =
            """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-03-26","capabilities":{},"clientInfo":{"name":"openrune-server","version":"dev"}}}"""
        if (link.rpc(init.toByteArray()) != null) {
            clientReady = true
        }
    }

    private fun result(id: JsonNode?, result: Any): ObjectNode =
        response(id).set("result", JSON.valueToTree(result))

    private fun error(id: JsonNode?, code: Int, message: String): ObjectNode =
        response(id)
            .set("error", JSON.valueToTree(mapOf("code" to code, "message" to message)))

    private fun response(id: JsonNode?): ObjectNode =
        JSON.createObjectNode().put("jsonrpc", "2.0").set("id", id ?: JSON.nullNode())

    private companion object {
        private val JSON = jacksonObjectMapper()

        private const val PROTOCOL_VERSION = "2025-03-26"
        private const val SERVER_NAME = "openrune-server"
        private val VERSION = McpProtocol::class.java.`package`.implementationVersion ?: "dev"
        private const val INSTRUCTIONS =
            org.rsmod.tools.mcp.LIVE_SERVER_INSTRUCTIONS + "\n\n" + org.rsmod.tools.mcp.EVIDENCE_INSTRUCTIONS

        private const val PARSE_ERROR = -32700
        private const val INVALID_REQUEST = -32600
        private const val UNKNOWN_METHOD = -32601
        private const val INVALID_PARAMS = -32602
        private const val CLIENT_PREFIX = "client_"
    }
}
