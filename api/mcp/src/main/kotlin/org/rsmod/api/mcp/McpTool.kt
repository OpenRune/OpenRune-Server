package org.rsmod.api.mcp

/**
 * Something an AI, or a person on the dashboard, can ask the running server to do.
 *
 * Any `PluginModule` can add one with `addSetBinding<McpTool>(MyTool::class.java)`; it then shows
 * up in the MCP tool list and gets a form on the dashboard.
 *
 * @param readOnly false for a tool that changes something in the game.
 */
public abstract class McpTool(
    public val name: String,
    public val description: String,
    public val fields: List<McpField> = emptyList(),
    public val readOnly: Boolean = true,
) {
    /**
     * Runs on a request thread, so anything belonging to the game has to be read and changed inside
     * [GameThread.call]. A [String] is passed on as it is, any other result as JSON. Whatever is
     * thrown reaches the caller as a failed call with the exception's message.
     */
    public abstract fun call(args: McpArgs): Any
}

public class McpField
private constructor(
    public val name: String,
    public val type: String,
    public val help: String,
    public val required: Boolean,
    /** The only values allowed, which the dashboard offers as a list. Empty allows any. */
    public val options: List<String>,
) {
    public companion object {
        public fun integer(name: String, help: String, required: Boolean = false): McpField =
            McpField(name, "integer", help, required, emptyList())

        public fun string(
            name: String,
            help: String,
            required: Boolean = false,
            options: List<String> = emptyList(),
        ): McpField = McpField(name, "string", help, required, options)

        public fun boolean(name: String, help: String, required: Boolean = false): McpField =
            McpField(name, "boolean", help, required, emptyList())
    }
}
