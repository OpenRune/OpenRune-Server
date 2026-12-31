package org.rsmod.tools.mcp

const val EVIDENCE_INSTRUCTIONS: String =
    "Evidence order: recordings, then cache, then wiki. Cite the pinned dump. " +
        "One tick is 0.6s. recording_* captures, dump_* osrs-dumps, cache_search LIVE/SERVER, wiki_* last. " +
        "dump_lookup type=npc|obj|loc|seq|param|enum|struct|dbrow|dbtable|inv|varbit|varp."

const val LIVE_SERVER_INSTRUCTIONS: String =
    "Live OpenRune server. Writes change the world. client_* talks to the game client. " +
        EVIDENCE_INSTRUCTIONS
