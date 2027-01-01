# MCP servers

OpenRune exposes three MCP servers for AI agents. They share evidence tools, then each
adds what only that process can see.

| Server | Where | Use it for |
| --- | --- | --- |
| **Game server MCP** | `http://127.0.0.1:7770/mcp` | Live world reads and writes, plus the same evidence tools as osrs-mcp |
| **osrs-mcp** | stdio, `:tools:osrs-mcp` | Recordings, pinned dumps, cache, gamevals and wiki while the game server is down |
| **Client MCP** | `http://127.0.0.1:7780/mcp` | Drive a logged-in game client: clicks, dialogue, screenshots, widgets |

The game server MCP is the one to connect when the world is running. It answers only on
this machine, has no login, and can change the live world, so it stays off until you
enable it.

---

## Enable the game server MCP

`game.example.yml` ships with MCP off:

```yaml
mcp:
  enabled: false
  port: 7770
  client-port: 7780
  download-recordings: false
```

Turn it on with:

```bash
./gradlew enableMcp
```

That sets `mcp.enabled: true` in `game.yml`, scrapes [rsprox.com](https://rsprox.com/)
for the current recordings zip size, and asks whether to download
[the full zip](https://rsprox.com/download-all). The zip is several GB. Skipping it
leaves MCP on the RSProx API, which fetches recordings on demand and is slower.
`-PdownloadRecordings=true` or `-PdownloadRecordings=false` skips the prompt.

You can also set `enabled: true` in `game.yml` by hand. Then `gradlew run`. Success
still prints `Server ready in ...`. The MCP dashboard is at
[http://127.0.0.1:7770/](http://127.0.0.1:7770/). If the port is taken, the game world
still boots and the log says the MCP server could not start.

Connect an MCP client:

```bash
claude mcp add --transport http openrune-server http://127.0.0.1:7770/mcp
```

Cursor / VS Code use the same URL with HTTP transport.

`client-port` is where OpenRune-DeveloperTools listens in a client on this machine. When
that client is up, the server MCP lists those tools with a `client_` prefix
(`client_screenshot`, `client_walk_to`, …) and the dashboard shows both sides.

`download-recordings: true` pulls every sanitized RSProx bin on MCP start. Leave it off
unless you want the full local archive; recordings are otherwise fetched from the API
and cached by id.

When the local archive is incomplete, listing, search, conditions and get still use
rsprox.com and reuse those answers from disk. Downloaded recordings are decoded
in-process against `.data/cache/LIVE`, the OSRS client cache the recordings come from.
Every answer names its source. When local recording bins and the full archive are both
present, listing, search, conditions, get, sync and download stay on disk and do not
contact rsprox.com.
`recording_search` finds dialogue and messages in the downloaded recordings of any
revision, without asking the API. It reads them as plain text, so those hits have no tick
until `recording_get` or `recording_dialogue`. If a downloaded file has the text, a search
without `kind` does not ask the API; name the `kind` for anything else. Hits from special
worlds name their world type. Of the downloaded files, `evidence_compare` only counts
normal worlds of the `game.yml` revision.

---

## Dashboard

[http://127.0.0.1:7770/](http://127.0.0.1:7770/) is the live view of the game server MCP:

- **Activity** — every tool call, arguments, duration, result, errors
- **Tools** — run a tool from a form without an agent
- **Interfaces** — inspect the linked game client when DeveloperTools is running

The client plugin has its own dashboard at [http://127.0.0.1:7780/](http://127.0.0.1:7780/).
Client setup, example prompts and verification flows are in [AGENTS.md](../AGENTS.md).

---

## Evidence order

Apply this order separately to each OSRS claim:

1. **Recordings first.** Normal-world RSProx captures of the same action.
2. **Cache second.** Pinned Joshua-F/osrs-dumps for the `game.yml` revision, then the
   local LIVE/SERVER cache. A definition does not prove runtime behaviour.
3. **Wiki last.** Only if recordings and cache leave a gap. Identify wiki-only findings.

Call `evidence_status` before citing a dump or recording. If sources disagree, report
**Not compared**. Do not let the wiki overrule a recording or cache value.

Quest journals follow the same order. If recordings and the OSRS wiki have no journal
text, the RS3 wiki sometimes does — e.g.
[Transcript:Monk's Friend/Journal](https://runescape.wiki/w/Transcript:Monk%27s_Friend/Journal).
Before using it, open the quest's **Update history** on the RS3 wiki. OSRS launched
in August 2007: for a quest that was already in at launch, use the RS3 journal only
if RS3 has had no major rework since then. For a quest RS3 added later and OSRS
ported afterwards, use the RS3 journal if that quest never had a major rework.

One tick is 0.6 seconds. Special worlds are supplementary only.

---

## Live world tools

These exist only on the game server MCP. Reads run on the game thread. Writes change
the running world.

| Tool | What it does |
| --- | --- |
| `server_status` | World name, revision, uptime, game cycle, player and NPC counts |
| `list_players` | Online players with combat level and position. Optional `name` filter |
| `player_state` | One player's position, combat level and current public chat |
| `player_inventory` | Inventory and worn equipment, with ids, counts and gamevals |
| `player_vars` | Read `varp.*` / `varbit.*` values. Pass comma-separated symbols |
| `nearby` | NPCs and locs around a player. `radius` default 8, max 32 |
| `player_chat` | Recent public chat and game messages captured for that player |
| `handler_lookup` | Live EventBus ops for `npc.*` or `loc.*`: type, approach, content, category, unimplemented |
| `player_teleport` | Telejump a player to `x`, `z`, optional `level` |
| `player_give` | Add `obj.*` to inventory. Fails if the add cannot complete |
| `player_set_var` | Set a `varp.*` or `varbit.*` |
| `npc_spawn` | Spawn `npc.*` beside a player or on a tile. `duration` default 100 ticks |

Player tools take `name` as the display name. A unique substring is enough; several
matches fail with the list of names.

`handler_lookup` on the live server reports which ops actually have handlers. The same
name on stdio osrs-mcp only searches content source.

---

## Evidence and content tools

These run on both the game server MCP and stdio osrs-mcp.

### Status and compare

| Tool | What it does |
| --- | --- |
| `evidence_status` | Revision, dump pin, recording cache, any dump gap |
| `evidence_compare` | One claim against recordings, the pinned dump and the wiki |
| `dumps_sync` | Re-download the osrs-dumps snapshot for the current `game.yml` revision |
| `recording_sync` | Refresh the weekly RSProx index |

### Recordings

| Tool | What it does |
| --- | --- |
| `recording_search` | Search RSProx events. Optional `kind`: dialogue, message, quest_var, … |
| `recording_list` | Normal-world recordings for this revision |
| `recording_get` | One recording by id. `from`/`to` ticks (max 200) add packet lines |
| `recording_packets` | Sequence, spotanim, projectile, sound, message and interface packets for a tick range |
| `recording_timing` | Ticks between two events in a capture |
| `recording_dialogue` | Dialogue and conversation lines. Omit ticks for highlights |
| `recording_conditions` | Recordings that contain an npc, obj, loc, varbit, … |
| `recording_download_all` | Download every sanitized recording bin. Large; optional |

### Cache dumps

Dump tools pin Joshua-F/osrs-dumps to the revision in `game.yml` and cache that commit
under the app data dir (`%LOCALAPPDATA%\OpenRune\osrs-mcp` on Windows). Cite the pinned
file and entry.

| Tool | What it does |
| --- | --- |
| `dump_lookup` | Pinned dump field. `type` is `npc`, `obj`, `loc`, `seq`, `param`, `enum`, `struct`, `dbrow`, `dbtable`, `inv`, `varbit` or `varp` |
| `dump_file` | A file from the pinned dump, including `interface/*.if3` and `script/*.cs2` |
| `dump_locs` | Every map tile a loc stands on. Symbols, ids, or one `x1:z1:x2:z2` box |
| `dump_interface` | Structured components, ops, positions and onload scripts |
| `dump_cs2` | Matching clientscripts from the pinned dump |

### Local cache and gamevals

| Tool | What it does |
| --- | --- |
| `cache_search` | Decoded LIVE or SERVER definitions. Needs `cache`, `type`, and `query` or `id` |
| `gameval_search` | Merged gameval mappings. Optional `table` or `id` |
| `reload_all` | Reload gamevals and drop `cache_search` indexes |

`cache_search` needs `.data/cache/LIVE` and/or `.data/cache/SERVER`. Query hits omit
full field dumps; search by `id` for the decoded definition.

### Content lookup

| Tool | What it does |
| --- | --- |
| `drop_lookup` | Drop tables in `content/drops` by npc, item or table name |
| `shop_lookup` | Shop opens in content and matching `dump.inv` entries |
| `handler_lookup` | Content handlers that mention an npc or loc symbol |
| `travel_coverage` | Last `travelReport` of unimplemented ladders, stairs, doors and entrances |
| `check_gamevals` | Quoted gameval literals that no table defines. Default path `content` |

Run `gradlew travelReport` before `travel_coverage`.

### Wiki

| Tool | What it does |
| --- | --- |
| `wiki_search` | Wiki search |
| `wiki_page` | Page text with last-edited time |
| `wiki_history` | Recent revisions |
| `wiki_transcript` | Transcript page with line breaks kept |
| `wiki_npc_spawns` | `{{LocLine}}` spawns and infobox NPC ids resolved to `npc.*` |

These tools query the OSRS wiki. For a missing quest journal, see the RS3 wiki fallback
under Evidence order.

---

## Client tools

When DeveloperTools is running, the game server MCP forwards client tools as `client_*`.
Typical uses:

| Ask | Tools |
| --- | --- |
| Walk to a tile | `client_walk_to`, `client_wait_for` |
| Talk to an NPC | `client_interact_npc`, `client_get_dialogue`, `client_select_option` |
| Check an interface | `client_screenshot`, `client_dump_interface` |
| Read inventory or skills | `client_get_inventory`, `client_get_skills` |
| Click a loc or pick up an item | `client_interact_object`, `client_pickup_item` |

The full client tool list, install steps and verification flows are in
[AGENTS.md](../AGENTS.md) under **Testing changes in a live client**.

---

## Stdio osrs-mcp

Use this when the game server is not running, or when you want evidence tools without
live-world access.

```bash
./gradlew :tools:osrs-mcp:installDist
./gradlew :tools:osrs-mcp:configureOsrsMcp
```

Details, client JSON and Gradle wiring live in
[tools/osrs-mcp/README.md](../tools/osrs-mcp/README.md). The stdio server has every
evidence and content tool above. It does not have `server_status`, player tools,
`npc_spawn`, or `client_*`.

---

## Typical flows

**Prove a live NPC op**

1. `list_players` / `player_state`
2. `player_teleport` to the NPC
3. `handler_lookup` with `npc.foo`
4. `client_interact_npc` then `client_get_dialogue`
5. `player_chat` for the game messages that fired

**Find where scenery stands**

1. `gameval_search` for the loc symbol
2. `dump_locs` with `loc.winch` or a tile box
3. `nearby` after teleporting a player there

**Check a drop or shop**

1. `drop_lookup` or `shop_lookup`
2. `dump_lookup` with `type=inv` for the cache ids
3. `recording_search` if you need a live capture of the loot or stock

**Write new content**

1. `evidence_status`
2. Recordings, then dumps, then wiki for the claim. Missing quest journals may come
   from the RS3 wiki after the Update history / major-rework check
3. `check_gamevals` before inventing a symbol
4. After the plugin is in, set the test up with teleport / give / spawn, then verify
   in the client

---

## Safety

- The game server MCP binds to loopback and rejects non-local Host/Origin headers.
- It is a development tool. Leave `mcp.enabled` false on a public world.
- Write tools (`player_teleport`, `player_give`, `player_set_var`, `npc_spawn`, and
  client actions) change a live session. Prefer a local test account.
- Evidence tools never need a player online. Live tools do, except `server_status`,
  `list_players` and `npc_spawn` with explicit coordinates.
