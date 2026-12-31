package org.rsmod.tools.mcp.dumps

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

data class DumpCommit(
    val sha: String,
    val message: String,
    val revision: Int,
    val cacheId: Int?,
    val label: String,
) {
    val shortSha: String
        get() = sha.take(12)

    companion object {
        private val REVISION = Regex("""rev(\d+)""", RegexOption.IGNORE_CASE)
        private val CACHE_ID = Regex("""caches/runescape/(\d+)""")
        private val LABEL = Regex("""^(\S+)""")

        fun parse(sha: String, message: String): DumpCommit? {
            val first = message.lineSequence().firstOrNull()?.trim().orEmpty()
            val revision = REVISION.find(message)?.groupValues?.get(1)?.toIntOrNull() ?: return null
            val cacheId = CACHE_ID.find(message)?.groupValues?.get(1)?.toIntOrNull()
            val label = LABEL.find(first)?.groupValues?.get(1) ?: first
            return DumpCommit(
                sha = sha,
                message = message.trim(),
                revision = revision,
                cacheId = cacheId,
                label = label,
            )
        }

        /** GitHub lists newest first, so the first commit for this revision is the one to pin. */
        fun latestForRevision(commits: List<DumpCommit>, revision: Int): DumpCommit? =
            commits.firstOrNull { it.revision == revision }
    }
}

@JsonIgnoreProperties(ignoreUnknown = true)
data class DumpPin(
    val revision: Int,
    val sha: String,
    val label: String,
    val path: String,
    val cacheId: Int? = null,
) {
    fun citation(file: String, entry: String): String = "Joshua-F/osrs-dumps@$sha $file $entry"
}
