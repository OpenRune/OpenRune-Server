package org.rsmod.tools.mcp.wiki

object WikiTranscript {
    fun titleFor(name: String): String {
        val trimmed = name.trim()
        return if (trimmed.startsWith("Transcript:", ignoreCase = true)) {
            trimmed
        } else {
            "Transcript:$trimmed"
        }
    }

    fun format(title: String, source: String, lastEdited: String?, revisionId: String?): String =
        buildString {
            append("wiki-only $title")
            lastEdited?.let { append(" $it") }
            revisionId?.let { append(" rev $it") }
            appendLine()
            append(source.trimEnd())
        }
}
