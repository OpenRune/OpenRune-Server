package org.rsmod.api.mcp

import com.fasterxml.jackson.annotation.JsonProperty
import java.time.Instant

/** The latest tool calls, kept for the dashboard. */
internal class McpActivityLog {
    private val calls = ArrayDeque<Call>()
    private var lastId = 0L

    @Synchronized
    fun record(tool: McpTool, args: Map<String, Any?>, outcome: Outcome) {
        calls +=
            Call(
                id = ++lastId,
                time = Instant.now().toString(),
                tool = tool.name,
                readOnly = tool.readOnly,
                args = args,
                durationMs = outcome.durationMs,
                fromDashboard = outcome.fromDashboard,
                isError = outcome.isError,
                texts = listOf(outcome.text),
            )
        if (calls.size > MAX_CALLS) {
            calls.removeFirst()
        }
    }

    @Synchronized
    fun since(id: Long): Pair<Long, List<Call>> = lastId to calls.filter { it.id > id }

    class Outcome(
        val text: String,
        val isError: Boolean,
        val durationMs: Long,
        val fromDashboard: Boolean,
    )

    class Call(
        val id: Long,
        val time: String,
        val tool: String,
        val readOnly: Boolean,
        val args: Map<String, Any?>,
        val durationMs: Long,
        val fromDashboard: Boolean,
        @get:JsonProperty("isError") val isError: Boolean,
        val texts: List<String>,
    )

    private companion object {
        private const val MAX_CALLS = 100
    }
}
