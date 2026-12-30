package org.rsmod.api.mcp

public class McpArgs internal constructor(private val values: Map<String, Any?>) {
    public fun int(name: String): Int = intOrNull(name) ?: missing(name)

    public fun string(name: String): String = stringOrNull(name) ?: missing(name)

    public fun boolean(name: String, default: Boolean = false): Boolean {
        val value = stringOrNull(name) ?: return default
        return value.toBooleanStrictOrNull()
            ?: throw IllegalArgumentException("$name must be true or false.")
    }

    public fun intOrNull(name: String): Int? {
        val value = stringOrNull(name) ?: return null
        return value.toIntOrNull()
            ?: throw IllegalArgumentException("$name must be a whole number.")
    }

    public fun stringOrNull(name: String): String? = values[name]?.toString()

    private fun missing(name: String): Nothing =
        throw IllegalArgumentException("$name is required.")
}
