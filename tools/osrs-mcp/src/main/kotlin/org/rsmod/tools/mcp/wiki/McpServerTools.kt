package org.rsmod.tools.mcp.wiki

import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import org.rsmod.tools.mcp.EvidenceRuntime
import org.rsmod.tools.mcp.EvidenceTool
import org.rsmod.tools.mcp.compareTools
import org.rsmod.tools.mcp.contentTools
import org.rsmod.tools.mcp.evidenceTools
import org.rsmod.tools.mcp.localDataTools

internal fun osrsMcpToolDebugEnabled(): Boolean {
    val v = System.getenv("OSRS_MCP_DEBUG_TOOLS") ?: return false
    return v.equals("true", ignoreCase = true) || v == "1" || v.equals("yes", ignoreCase = true)
}

private fun jsonValue(value: kotlinx.serialization.json.JsonElement): Any? =
    when (value) {
        is JsonPrimitive -> value.intOrNull ?: value.content
        else -> value.toString()
    }

private fun toolError(message: String): CallToolResult =
    CallToolResult(isError = true, content = listOf(TextContent(text = message)))

private fun toolOk(text: String): CallToolResult =
    CallToolResult(content = listOf(TextContent(text = text)))

private suspend inline fun runTool(
    toolName: String,
    crossinline detail: () -> String,
    crossinline block: suspend () -> String,
): CallToolResult =
    try {
        if (osrsMcpToolDebugEnabled()) {
            System.err.println("[osrs-mcp][tool] $toolName start ${detail()}")
        }
        val text = block()
        if (osrsMcpToolDebugEnabled()) {
            System.err.println("[osrs-mcp][tool] $toolName ok outputChars=${text.length}")
        }
        toolOk(text)
    } catch (e: Exception) {
        if (osrsMcpToolDebugEnabled()) {
            System.err.println(
                "[osrs-mcp][tool] $toolName ERROR ${e::class.simpleName}: ${e.message ?: "unknown"}",
            )
        }
        toolError("Tool call failed: ${e.message ?: "unknown error"}")
    }

internal suspend fun Server.registerOsrsMcpTools(
    toolService: WikiTool,
    evidence: EvidenceRuntime,
) {
    val catalog =
        evidenceTools(evidence) +
            compareTools(evidence, toolService) +
            localDataTools(toolService) +
            contentTools(evidence, toolService)
    for (tool in catalog) {
        registerCatalogTool(tool)
    }
}

private suspend fun Server.registerCatalogTool(tool: EvidenceTool) {
    addTool(
        name = tool.name,
        description = tool.description,
        inputSchema =
            ToolSchema(
                properties =
                    buildJsonObject {
                        for (field in tool.fields) {
                            put(
                                field.name,
                                buildJsonObject {
                                    put("type", field.type)
                                    put("description", field.help)
                                },
                            )
                        }
                    },
                required = tool.fields.filter { it.required }.map { it.name },
            ),
    ) { request ->
        val args = request.arguments?.entries?.associate { it.key to jsonValue(it.value) }.orEmpty()
        runTool(tool.name, { args.toString().take(160) }) { tool.call(args) }
    }
}
