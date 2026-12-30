package org.rsmod.api.mcp

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import com.fasterxml.jackson.module.kotlin.convertValue
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper

/** Answers MCP's JSON-RPC messages. */
internal class McpProtocol(tools: Collection<McpTool>) {
    private val tools = tools.sortedBy(McpTool::name).associateBy(McpTool::name)
    private val log = McpActivityLog()
    private val startedAt = System.currentTimeMillis()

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
            "tools/list" -> result(id, mapOf("tools" to tools.values.map(::describe)))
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
            "Reads and controls a running OpenRune game server. Changes happen in the live world."

        private const val PARSE_ERROR = -32700
        private const val INVALID_REQUEST = -32600
        private const val UNKNOWN_METHOD = -32601
        private const val INVALID_PARAMS = -32602
    }
}
