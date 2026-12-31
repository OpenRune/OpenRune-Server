package org.rsmod.tools.mcp

data class EvidenceField(
    val name: String,
    val type: String,
    val help: String,
    val required: Boolean = false,
)

data class EvidenceTool(
    val name: String,
    val description: String,
    val fields: List<EvidenceField> = emptyList(),
    val call: suspend (Map<String, Any?>) -> String,
)

fun evidenceTools(runtime: EvidenceRuntime): List<EvidenceTool> =
    listOf(
        EvidenceTool("evidence_status", "Revision, dump pin, recording cache.") {
            runtime.awaitDumps()
            runtime.status()
        },
        EvidenceTool("dumps_sync", "Re-download the osrs-dumps pin for game.yml.") {
            runtime.dumps.sync(force = true)
            runtime.dumps.status()
        },
        EvidenceTool(
            name = "dump_lookup",
            description = "Pinned dump field. type=npc|obj|loc|seq|param|enum|struct|dbrow|dbtable|inv|varbit|varp.",
            fields =
                listOf(
                    EvidenceField("type", "string", "Dump type.", true),
                    EvidenceField("id", "integer", "Definition id."),
                    EvidenceField("query", "string", "Name or text."),
                    EvidenceField("limit", "integer", "Max hits, default 5."),
                ),
        ) { args ->
            runtime.awaitDumps()
            runtime.dumps.lookup(
                type = args.string("type"),
                id = args.intOrNull("id"),
                query = args.stringOrNull("query"),
                limit = args.intOrNull("limit") ?: 5,
            )
        },
        EvidenceTool(
            name = "dump_file",
            description = "Read a pinned dump file.",
            fields = listOf(EvidenceField("path", "string", "Path in the pin.", true)),
        ) { args ->
            runtime.awaitDumps()
            runtime.dumps.readFile(args.string("path"))
        },
        EvidenceTool(
            name = "recording_list",
            description = "Normal-world RSProx recordings for this revision.",
            fields =
                listOf(
                    EvidenceField("text", "string", "Description contains."),
                    EvidenceField("tag", "string", "Required tag."),
                    EvidenceField("page", "integer", "Page, default 1."),
                    EvidenceField("size", "integer", "25, 50 or 100."),
                    EvidenceField("world_type", "string", "Default normal."),
                ),
        ) { args ->
            runtime.recordings.list(
                text = args.stringOrNull("text"),
                tag = args.stringOrNull("tag"),
                page = args.intOrNull("page") ?: 1,
                size = args.intOrNull("size") ?: 25,
                worldType = args.stringOrNull("world_type"),
            )
        },
        EvidenceTool(
            name = "recording_search",
            description =
                "Search RSProx. Dialogue, messages and searches without a kind are answered from " +
                    "the downloaded recordings of any revision if one has the text. Everything " +
                    "else comes from rsprox.com for this revision, so name the kind to get it.",
            fields =
                listOf(
                    EvidenceField("query", "string", "Words to search.", true),
                    EvidenceField("kind", "string", "dialogue, message, quest_var, …"),
                    EvidenceField("page", "integer", "Page, default 1."),
                ),
        ) { args ->
            runtime.recordings.search(
                query = args.string("query"),
                kind = args.stringOrNull("kind"),
                page = args.intOrNull("page") ?: 1,
            )
        },
        EvidenceTool(
            name = "recording_conditions",
            description = "Recordings that contain an npc, obj, loc, varbit, …",
            fields =
                listOf(
                    EvidenceField("type", "string", "npc, obj, loc, varbit, …", true),
                    EvidenceField("query", "string", "Name, id, or prefix*.", true),
                    EvidenceField("page", "integer", "Page, default 1."),
                ),
        ) { args ->
            runtime.recordings.conditions(
                type = args.string("type"),
                query = args.string("query"),
                page = args.intOrNull("page") ?: 1,
            )
        },
        EvidenceTool(
            name = "recording_get",
            description =
                "One recording. from/to ticks (max 200) add varp, varbit, inv, stat, npc, " +
                    "script, interface, dialogue and message lines.",
            fields =
                listOf(
                    EvidenceField("id", "string", "Recording id.", true),
                    EvidenceField("from", "integer", "Start tick."),
                    EvidenceField("to", "integer", "End tick."),
                ),
        ) { args ->
            runtime.recordings.get(
                id = args.string("id"),
                from = args.intOrNull("from"),
                to = args.intOrNull("to"),
            )
        },
        EvidenceTool(
            name = "recording_packets",
            description = "Grouped sequence, spotanim, projectile, sound, message, interface packets.",
            fields =
                listOf(
                    EvidenceField("id", "string", "Recording id.", true),
                    EvidenceField("from", "integer", "Start tick.", true),
                    EvidenceField("to", "integer", "End tick.", true),
                ),
        ) { args ->
            runtime.recordings.packets(
                id = args.string("id"),
                from = args.intOrNull("from") ?: throw IllegalArgumentException("from is required."),
                to = args.intOrNull("to") ?: throw IllegalArgumentException("to is required."),
            )
        },
        EvidenceTool(
            name = "recording_timing",
            description = "Ticks between two events. One tick is 0.6s.",
            fields =
                listOf(
                    EvidenceField("id", "string", "Recording id.", true),
                    EvidenceField("from", "integer", "Range start.", true),
                    EvidenceField("to", "integer", "Range end.", true),
                    EvidenceField("start", "string", "Start tick or text.", true),
                    EvidenceField("end", "string", "End tick or text.", true),
                ),
        ) { args ->
            runtime.recordings.timing(
                id = args.string("id"),
                from = args.intOrNull("from") ?: throw IllegalArgumentException("from is required."),
                to = args.intOrNull("to") ?: throw IllegalArgumentException("to is required."),
                start = args.string("start"),
                end = args.string("end"),
            )
        },
        EvidenceTool("recording_sync", "Refresh the weekly RSProx index.") {
            runtime.recordings.sync(force = true)
            runtime.recordings.status()
        },
        EvidenceTool(
            name = "recording_dialogue",
            description = "Dialogue from one recording. Omit ticks for highlights.",
            fields =
                listOf(
                    EvidenceField("id", "string", "Recording id.", true),
                    EvidenceField("from", "integer", "Start tick."),
                    EvidenceField("to", "integer", "End tick."),
                ),
        ) { args ->
            runtime.recordings.dialogue(
                id = args.string("id"),
                from = args.intOrNull("from"),
                to = args.intOrNull("to"),
            )
        },
        EvidenceTool("recording_download_all", "Download every sanitized RSProx bin. Large.") {
            runtime.recordings.downloadAllBins()
        },
    )

internal fun Map<String, Any?>.string(name: String): String =
    stringOrNull(name) ?: throw IllegalArgumentException("$name is required.")

internal fun Map<String, Any?>.stringOrNull(name: String): String? =
    this[name]?.toString()?.trim()?.takeIf { it.isNotEmpty() }

internal fun Map<String, Any?>.intOrNull(name: String): Int? {
    val raw = stringOrNull(name) ?: return null
    return raw.toIntOrNull() ?: throw IllegalArgumentException("$name must be a whole number.")
}
