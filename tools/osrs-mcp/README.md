# OSRS MCP Server

Stdio [MCP](https://modelcontextprotocol.io/) server for OSRS evidence: RSProx recordings, pinned Joshua-F/osrs-dumps, decoded cache, gamevals, and the wiki last. The game server MCP on port 7770 exposes the same evidence tools next to live-world tools. Full catalog, dashboards and typical flows: [docs/mcp.md](../../docs/mcp.md). Quest journals follow that order; if recordings and the OSRS wiki have none, the RS3 wiki sometimes does (e.g. [Transcript:Monk's Friend/Journal](https://runescape.wiki/w/Transcript:Monk%27s_Friend/Journal)). Before using it, check the quest's Update history on the RS3 wiki. OSRS launched in August 2007: for a quest already in at launch, use the RS3 journal only if RS3 has had no major rework since then. For a quest RS3 added later and OSRS ported afterwards, use the RS3 journal if that quest never had a major rework.

| | |
| --- | --- |
| **Gradle** | `:tools:osrs-mcp` |
| **Main** | `org.rsmod.tools.mcp.MainKt` |
| **Transport** | stdio (`StdioServerTransport`) |

## Quick start

From repo root:

```bash
./gradlew :tools:osrs-mcp:runMcp
```

Blocks until the MCP client disconnects. Jars for `java -cp`:

```bash
./gradlew :tools:osrs-mcp:installDist
```

Output: `tools/osrs-mcp/build/install/osrs-mcp/lib/`

**Wire into Cursor / VS Code / Claude / IntelliJ:** `./gradlew :tools:osrs-mcp:configureOsrsMcp` (interactive menu) or `./gradlew configureOsrsMcp`. Non-interactive: `-Pclient=cursor` (also `vscode`, `claude`, `intellij`, `all`). Depends on `installDist`.

**Refresh configs after dependency changes:** `./gradlew updateOsrsMcp` (optional `-Pclient=...`, `-PdryRun=true`).

**Remove wiring:** `./gradlew removeOsrsMcp` — strips `osrs-mcp` from `.cursor/mcp.json`, `.vscode/mcp.json`, repo Claude fragment / IntelliJ notes; optionally Claude Desktop global config (backup `.osrs-mcp.bak`). Flags: `-Pclient=`, `-PskipClaudeGlobal=true`, `-PremoveInstall=true`, `-PdryRun=true`.

Use the repo folder as the workspace root so `${workspaceFolder}` in generated JSON matches your clone.

## Client config (minimal)

Replace `<repo-root>` with your clone path. Run `installDist` first.

```json
{
  "servers": {
    "osrs-mcp": {
      "type": "stdio",
      "command": "java",
      "args": [
        "-cp",
        "<repo-root>/tools/osrs-mcp/build/install/osrs-mcp/lib/*",
        "org.rsmod.tools.mcp.MainKt"
      ],
      "env": {
        "RSPS_ROOT": "<repo-root>",
        "LOG_DIR": "<repo-root>/logs"
      }
    }
  }
}
```

If **`gameval_search`** finds nothing: set `RSPS_ROOT` to the repo root and ensure `.data/gamevals-binary/gamevals.dat` (and `gamevals_columns.dat`) exist.

## Tools (summary)

| Tool | Role |
| --- | --- |
| `evidence_status` | Revision, dump pin, recording cache, and any dump gap |
| `recording_search` | RSProx event search for this revision |
| `recording_list` | Normal-world recordings for this revision |
| `recording_get` | One recording by id; optional `from`/`to` ticks |
| `recording_packets` | Sequence, spotanim, projectile, sound, message and interface packets for a tick range |
| `recording_timing` | Tick interval between two events in a capture |
| `recording_conditions` | Recordings that contain an npc/obj/loc/… |
| `recording_sync` | Refresh the weekly RSProx index |
| `recording_download_all` | Download every sanitized recording bin |
| `dumps_sync` | Download the osrs-dumps snapshot for the game.yml revision |
| `dump_lookup` | Pinned dump field. `type` covers npc, obj, loc, seq, param, enum, struct, dbrow, dbtable, inv, varbit, varp |
| `dump_file` | Read a file from the pinned dump, including `interface/` and `script/` |
| `dump_locs` | Map placements for loc symbols, ids, or an `x1:z1:x2:z2` box |
| `dump_interface` | Structured interface components, ops and onload scripts |
| `dump_cs2` | Matching clientscripts from the pinned dump |
| `drop_lookup` | Drop tables in `content/drops` by npc, item or table name |
| `shop_lookup` | Shop opens in content and matching `dump.inv` entries |
| `handler_lookup` | Content handlers that mention an npc or loc symbol |
| `travel_coverage` | Last `travelReport` of unimplemented travel ops |
| `check_gamevals` | Scan source for quoted gameval literals that no table defines |
| `recording_dialogue` | Dialogue and conversation lines from one recording |
| `evidence_compare` | Compare one claim across recordings, dumps and the wiki |
| `cache_search` | Decoded cache (`cache`: `LIVE` \| `SERVER`, `type`: `npc`, `obj`, `loc`, …, `query` and/or `id`, `limit`) |
| `wiki_search` | Wiki last (`query`, `limit` 1–10) |
| `wiki_page` | Wiki page with last-edited time (`title`, `maxChars`) |
| `wiki_history` | Recent wiki revisions with timestamps and comments (`title`, `limit`) |
| `wiki_transcript` | Wiki transcript with line breaks kept (`title`) |
| `wiki_npc_spawns` | `{{LocLine}}` spawns + infobox NPC ids → `npc.*` via gamevals (`title`, optional `npcName`, `location`) |
| `gameval_search` | Merged gamevals (`query` and/or `id`, optional `table`, `limit`) |
| `reload_all` | Reload gamevals and drop `cache_search` indexes |

**`cache_search`:** require `cache` + `type`, and at least one of `query` or `id`. Query hits omit full field dumps; **search by `id`** for the decoded definition.

## Example output

### `wiki_npc_spawns` — `title`: `King Black Dragon`

Wiki: [King Black Dragon](https://oldschool.runescape.wiki/w/King_Black_Dragon)

```
Found 1 spawn entries on 'King Black Dragon':
1. King Black Dragon
   Location: King Black Dragon Lair (Wilderness)
   Levels: 276
   Members: Yes
   Map ID: 26
   Plane: 0
   Spawn count: 1
   Coordinates: x:3109,y:10265

== Infobox NPC IDs (resolved via loaded gamevals) ==
id:
  - id 239 -> npc.king_dragon
  - id 2642 -> npc.twocats_kbd_cutscene
```

Gameval resolution needs `.data/gamevals-binary/` (and merged content/RSCM as elsewhere in this repo).

### `cache_search` — SERVER npc id 239 (`npc.king_dragon`)

```json
{ "cache": "SERVER", "type": "npc", "id": 239 }
```

```
Cache: SERVER
Found 1 cache matches; showing 1.
1. [npc] 239 - King Black Dragon
   combat=276, size=5, hp=240
   data: id=239; name=King Black Dragon; size=5; category=347; models=[17414, 17415, 17429, 17422, 17423]; chatheadModels=null; standAnim=90; rotateLeftAnim=-1; rotateRightAnim=-1; walkAnim=4635; rotateBackAnim=-1; walkLeftAnim=-1; walkRightAnim=-1; actions=EntityOpsDefinition(ops=[1=Attack], subOps=[], conditionalOps=[], conditionalSubOps=[]); originalColours=null; modifiedColours=null; originalTextureColours=null; modifiedTextureColours=null; multiVarBit=-1; multiVarp=-1; multiDefault=-1; transforms=null; isMinimapVisible=true; combatLevel=276; widthScale=128; heightScale=128; renderPriority=0; ambient=0; contrast=0; headIconGraphics=null; headIconIndexes=null; rotation=32; ... (truncated; search by id for full data)
Rerun with narrower filters for a smaller result set.
```

Requires `.data/cache/SERVER`, repo `game.yml` with `revision:`, and root resolution (same order as below).

## Local data (`gameval_search`)

Paths under repo root:

- `.data/gamevals-binary/gamevals.dat`
- `.data/gamevals-binary/gamevals_columns.dat`

Root: parent of `LOG_DIR` if dats exist there → `RSPS_ROOT` → classpath-derived roots → cwd walk. **`reload_all`** picks up edits without restarting MCP.

## Local cache (`cache_search`)

- `.data/cache/LIVE` and/or `.data/cache/SERVER`
- `game.yml` with `revision:`

Root: parent of `LOG_DIR` if that cache dir exists → `RSPS_ROOT` → cwd walk. **`reload_all`** after replacing cache exports or bumping revision.

## Dump cache

On start, MCP reads `revision:` from `game.yml` (or `game.example.yml`) and downloads the matching [Joshua-F/osrs-dumps](https://github.com/Joshua-F/osrs-dumps) commit from GitHub into the app data dir (`%LOCALAPPDATA%\OpenRune\osrs-mcp` on Windows). The dump stays cached for that revision. If `game.yml` moves to another revision, the next start downloads the new dump.

## Logging

| | |
| --- | --- |
| Default | `logs/osrs-mcp.log` |
| Override | `LOG_DIR` |

## Code map

| File | Role |
| --- | --- |
| `Main.kt` | MCP bootstrap; starts dump and recording sync |
| `EvidenceCatalog.kt` | Recording and dump tools |
| `EvidenceRuntime.kt` | App-data sync for dumps and recordings |
| `dumps/DumpStore.kt` | Pin and cache Joshua-F/osrs-dumps by game.yml revision |
| `recordings/RecordingStore.kt` | RSProx API cache, plus local decode when the full archive is present |
| `wiki/McpServerTools.kt` | Wiki, gameval and cache tool registration |
| `wiki/WikiTool.kt` | Wiki / gameval / cache formatting |
| `wiki/WikiClient.kt` | MediaWiki HTTP |
| `wiki/WikiInfoboxNpcIds.kt` | Infobox id lines |
| `wiki/GameValTool.kt` | Gameval load + search |
| `wiki/CacheTool.kt` | Cache index + lookup |
