package org.rsmod.tools.mcp

import org.rsmod.tools.mcp.wiki.CacheKind
import org.rsmod.tools.mcp.wiki.CacheSearchType
import org.rsmod.tools.mcp.wiki.WikiTool

fun localDataTools(wiki: WikiTool): List<EvidenceTool> =
    listOf(
        EvidenceTool(
            name = "wiki_search",
            description = "Wiki search. Use last.",
            fields =
                listOf(
                    EvidenceField("query", "string", "Search text.", true),
                    EvidenceField("limit", "integer", "1-8, default 5."),
                ),
        ) { args ->
            wiki.wikiSearch(args.string("query"), args.intOrNull("limit")?.coerceIn(1, 8) ?: 5)
        },
        EvidenceTool(
            name = "wiki_page",
            description = "Wiki page text. Use last.",
            fields =
                listOf(
                    EvidenceField("title", "string", "Page title.", true),
                    EvidenceField("maxChars", "integer", "500-8000, default 2500."),
                ),
        ) { args ->
            wiki.wikiPage(
                args.string("title"),
                args.intOrNull("maxChars")?.coerceIn(500, 8_000) ?: 2500,
            )
        },
        EvidenceTool(
            name = "wiki_history",
            description = "Recent wiki revisions.",
            fields =
                listOf(
                    EvidenceField("title", "string", "Page title.", true),
                    EvidenceField("limit", "integer", "1-10, default 5."),
                ),
        ) { args ->
            wiki.wikiHistory(args.string("title"), args.intOrNull("limit")?.coerceIn(1, 10) ?: 5)
        },
        EvidenceTool(
            name = "wiki_transcript",
            description = "Transcript page with line breaks.",
            fields = listOf(EvidenceField("title", "string", "Quest, NPC, or Transcript:.", true)),
        ) { args ->
            wiki.wikiTranscript(args.string("title"))
        },
        EvidenceTool(
            name = "wiki_npc_spawns",
            description = "Wiki LocLine spawns and infobox NPC ids.",
            fields =
                listOf(
                    EvidenceField("title", "string", "Page title.", true),
                    EvidenceField("npcName", "string", "NPC name filter."),
                    EvidenceField("location", "string", "Location filter."),
                ),
        ) { args ->
            wiki.wikiNpcSpawns(
                title = args.string("title"),
                npcName = args.stringOrNull("npcName"),
                location = args.stringOrNull("location"),
            )
        },
        EvidenceTool(
            name = "gameval_search",
            description = "Search merged gamevals.",
            fields =
                listOf(
                    EvidenceField("query", "string", "Name or symbol."),
                    EvidenceField("table", "string", "npc, obj, loc, …"),
                    EvidenceField("id", "integer", "Numeric id."),
                    EvidenceField("limit", "integer", "1-20, default 8."),
                ),
        ) { args ->
            val query = args.stringOrNull("query")
            val id = args.intOrNull("id")
            require(query != null || id != null) { "Provide query or id." }
            wiki.gamevalSearch(
                query = query,
                table = args.stringOrNull("table"),
                id = id,
                limit = args.intOrNull("limit")?.coerceIn(1, 20) ?: 8,
            )
        },
        EvidenceTool(
            name = "cache_search",
            description = "Decoded LIVE or SERVER cache. Prefer dump_lookup for raw fields.",
            fields =
                listOf(
                    EvidenceField("cache", "string", "LIVE or SERVER.", true),
                    EvidenceField("type", "string", "npc, obj, loc, item, seq, …", true),
                    EvidenceField("query", "string", "Name or text."),
                    EvidenceField("id", "integer", "Definition id."),
                    EvidenceField("limit", "integer", "1-25, default 8."),
                ),
        ) { args ->
            val cache =
                CacheKind.parse(args.string("cache"))
                    ?: throw IllegalArgumentException("cache must be LIVE or SERVER.")
            val type =
                CacheSearchType.parse(args.string("type"))
                    ?: throw IllegalArgumentException("Unknown cache type.")
            val query = args.stringOrNull("query")
            val id = args.intOrNull("id")
            require(query != null || id != null) { "Provide query or id." }
            wiki.cacheSearch(
                cache = cache,
                type = type,
                query = query,
                id = id,
                limit = args.intOrNull("limit")?.coerceIn(1, 25) ?: 8,
            )
        },
        EvidenceTool("reload_all", "Reload gamevals and cache indexes.") {
            wiki.reloadAllLocalData()
        },
    )
