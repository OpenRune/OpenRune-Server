package org.rsmod.tools.mcp

import org.rsmod.tools.mcp.recordings.RecordingStore
import org.rsmod.tools.mcp.wiki.WikiTool

fun compareTools(runtime: EvidenceRuntime, wiki: WikiTool): List<EvidenceTool> =
    listOf(
        EvidenceTool(
            name = "evidence_compare",
            description = "Compare one claim across recordings, dump, and wiki.",
            fields =
                listOf(
                    EvidenceField("claim", "string", "Claim.", true),
                    EvidenceField("query", "string", "Search text."),
                    EvidenceField("recording", "string", "Recording id."),
                    EvidenceField("from", "integer", "Start tick."),
                    EvidenceField("to", "integer", "End tick."),
                    EvidenceField("dump_type", "string", "npc, obj, loc, seq, …"),
                    EvidenceField("dump_id", "integer", "Dump id."),
                    EvidenceField("wiki_title", "string", "Wiki title."),
                ),
        ) { args ->
            runtime.awaitDumps()
            compare(runtime, wiki, args)
        },
    )

private suspend fun compare(
    runtime: EvidenceRuntime,
    wiki: WikiTool,
    args: Map<String, Any?>,
): String {
    val claim = args.string("claim")
    val query = args.stringOrNull("query") ?: claim
    val recordingId = args.stringOrNull("recording")
    val from = args.intOrNull("from")
    val to = args.intOrNull("to")
    val dumpType = args.stringOrNull("dump_type")
    val dumpId = args.intOrNull("dump_id")
    val wikiTitle = args.stringOrNull("wiki_title")

    val recordingText =
        when {
            recordingId != null -> runtime.recordings.get(recordingId, from, to)
            else -> runtime.recordings.searchProof(query)
        }
    val dumpText =
        if (dumpType != null) {
            runtime.dumps.lookup(dumpType, dumpId, query.takeIf { dumpId == null }, 3)
        } else {
            runtime.dumps.lookup("npc", null, query, 3)
        }
    val wikiText =
        if (wikiTitle != null) {
            wiki.wikiPage(wikiTitle, 800)
        } else {
            wiki.wikiSearch(query, 3)
        }

    val recordingHit =
        if (recordingId != null) {
            runtime.recordings.provesNormalWorld(recordingText)
        } else {
            recordingHasHit(recordingText)
        }
    val dumpHit = dumpHasHit(dumpText)
    val wikiHit = wikiHasHit(wikiText)
    val conflict = recordingHit && wikiHit && !wikiAgrees(wikiText, recordingText, claim)

    return buildString {
        appendLine(claim)
        appendLine("rec: ${clip(recordingText)}")
        appendLine("dump: ${clip(dumpText)}")
        appendLine("wiki: ${clip(wikiText)}")
        append(
            when {
                conflict -> "Not compared"
                recordingHit -> "recording"
                dumpHit -> "cache"
                wikiHit -> "wiki-only"
                else -> "Not compared"
            },
        )
    }.trimEnd()
}

private fun clip(text: String): String {
    val one = text.replace('\n', ' ').trim()
    return if (one.length <= 240) one else one.take(240) + "..."
}

private fun recordingHasHit(text: String): Boolean {
    if (text.startsWith(RecordingStore.NO_SEARCH_HITS)) {
        return false
    }
    if (text.startsWith("Recording ") || text.contains(" rev ")) {
        return text.isNotBlank() && !text.startsWith("No ")
    }
    return text.lineSequence().any { line ->
        val trimmed = line.trim()
        trimmed.contains(" t") || trimmed.contains(" dialogue ")
    }
}

private fun dumpHasHit(text: String): Boolean =
    !text.startsWith("No ") && (text.contains("@") || text.contains("dump"))

private fun wikiHasHit(text: String): Boolean =
    text.startsWith("wiki-only") && !text.contains("No wiki")

private fun wikiAgrees(wikiText: String, recordingText: String, claim: String): Boolean {
    val wiki = wikiText.lowercase()
    val recording = recordingText.lowercase()
    val needle = claim.lowercase()
    if (needle.length >= 8 && wiki.contains(needle) && recording.contains(needle)) {
        return true
    }
    val recordingLines =
        recordingText.lineSequence()
            .map { it.trim() }
            .filter { it.contains(':') || it.contains(" t") }
            .map { it.substringAfter(". ").ifBlank { it } }
            .filter { it.length >= 12 }
            .take(8)
            .toList()
    return recordingLines.any { line -> wiki.contains(line.lowercase().take(40)) }
}
