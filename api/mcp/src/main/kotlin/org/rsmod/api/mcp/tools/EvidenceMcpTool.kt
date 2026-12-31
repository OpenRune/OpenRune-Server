package org.rsmod.api.mcp.tools

import kotlinx.coroutines.runBlocking
import org.rsmod.api.mcp.McpArgs
import org.rsmod.api.mcp.McpField
import org.rsmod.api.mcp.McpTool
import org.rsmod.tools.mcp.EvidenceTool

internal class EvidenceMcpTool(private val tool: EvidenceTool) :
    McpTool(
        name = tool.name,
        description = tool.description,
        fields =
            tool.fields.map { field ->
                when (field.type) {
                    "integer" -> McpField.integer(field.name, field.help, field.required)
                    "boolean" -> McpField.boolean(field.name, field.help, field.required)
                    else -> McpField.string(field.name, field.help, field.required)
                }
            },
    ) {
    override fun call(args: McpArgs): Any {
        val values =
            tool.fields.associate { field ->
                field.name to
                    when (field.type) {
                        "integer" -> args.intOrNull(field.name)
                        "boolean" -> args.stringOrNull(field.name)?.toBooleanStrictOrNull()
                        else -> args.stringOrNull(field.name)
                    }
            }
        return runBlocking { tool.call(values) }
    }
}
