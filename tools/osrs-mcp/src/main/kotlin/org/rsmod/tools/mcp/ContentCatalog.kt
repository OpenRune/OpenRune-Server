package org.rsmod.tools.mcp

import org.rsmod.tools.mcp.content.ContentLookup
import org.rsmod.tools.mcp.dumps.InterfaceDump
import org.rsmod.tools.mcp.dumps.LocPlacementDump
import org.rsmod.tools.mcp.wiki.WikiTool

fun contentTools(runtime: EvidenceRuntime, wiki: WikiTool): List<EvidenceTool> {
    val lookup = ContentLookup(wiki, runtime)
    val locs = LocPlacementDump(wiki)
    val interfaces = InterfaceDump(runtime)
    return listOf(
        EvidenceTool(
            name = "dump_locs",
            description = "Map tiles a loc stands on. Symbols, ids, or x1:z1:x2:z2.",
            fields =
                listOf(
                    EvidenceField("locs", "string", "loc.symbol, id, or box.", true),
                    EvidenceField("limit", "integer", "Max placements, default 30."),
                ),
        ) { args ->
            locs.dump(args.string("locs"), args.intOrNull("limit")?.coerceIn(1, 200) ?: 30)
        },
        EvidenceTool(
            name = "dump_interface",
            description = "Pinned interface components, ops, positions, onload.",
            fields = listOf(EvidenceField("name", "string", "Interface name or id.", true)),
        ) { args ->
            runtime.awaitDumps()
            interfaces.dumpInterface(args.string("name"))
        },
        EvidenceTool(
            name = "dump_cs2",
            description = "Pinned clientscripts matching a name.",
            fields =
                listOf(
                    EvidenceField("name", "string", "Script name or fragment.", true),
                    EvidenceField("limit", "integer", "Max scripts, default 2."),
                ),
        ) { args ->
            runtime.awaitDumps()
            interfaces.dumpCs2(args.string("name"), args.intOrNull("limit") ?: 2)
        },
        EvidenceTool(
            name = "drop_lookup",
            description = "Drop tables in content/drops.",
            fields =
                listOf(
                    EvidenceField("query", "string", "npc, obj, or table.", true),
                    EvidenceField("limit", "integer", "Max tables, default 5."),
                ),
        ) { args ->
            lookup.dropLookup(args.string("query"), args.intOrNull("limit") ?: 5)
        },
        EvidenceTool(
            name = "shop_lookup",
            description = "Shop opens in content and dump.inv.",
            fields =
                listOf(
                    EvidenceField("query", "string", "NPC, inv, or title.", true),
                    EvidenceField("limit", "integer", "Max hits, default 8."),
                ),
        ) { args ->
            runtime.awaitDumps()
            lookup.shopLookup(args.string("query"), args.intOrNull("limit") ?: 8)
        },
        EvidenceTool(
            name = "handler_lookup",
            description = "Content handlers mentioning an npc or loc symbol.",
            fields =
                listOf(
                    EvidenceField("symbol", "string", "npc.bob or loc.winch.", true),
                    EvidenceField("limit", "integer", "Max hits, default 12."),
                ),
        ) { args ->
            lookup.handlerLookup(args.string("symbol"), args.intOrNull("limit") ?: 12)
        },
        EvidenceTool(
            name = "travel_coverage",
            description = "Last travelReport of unimplemented travel ops.",
            fields =
                listOf(
                    EvidenceField("query", "string", "Filter."),
                    EvidenceField("limit", "integer", "Max rows, default 15."),
                ),
        ) { args ->
            lookup.travelCoverage(args.stringOrNull("query"), args.intOrNull("limit") ?: 15)
        },
        EvidenceTool(
            name = "check_gamevals",
            description = "Quoted gameval literals no table defines.",
            fields =
                listOf(
                    EvidenceField("path", "string", "Repo path, default content."),
                    EvidenceField("limit", "integer", "Max missing, default 15."),
                ),
        ) { args ->
            lookup.checkGamevals(args.stringOrNull("path"), args.intOrNull("limit") ?: 15)
        },
    )
}
