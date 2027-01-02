# OpenRune-Server — Agent Guide

OSRS-compatible game server (revision 243), Kotlin, modular fork of RSMod/Alter.
Gameplay ships as auto-loaded plugins in `content/` — core engine code rarely needs
touching.

## Build & run

- Java 21 toolchain (tools modules target JVM 17). Kotlin, Gradle.
- First-time setup: `gradlew install`
- Run the server: `gradlew run` (delegates to `:server:app:run`, main class
  `org.rsmod.server.app.GameServerKt`). Success prints "Server ready in ...".
- Stopping it: `gradlew run` forks the server as a grandchild of the Gradle daemon, so cancelling
  the build (an IDE's Stop button) reaches it as `Process.destroy()` — `TerminateProcess` on
  Windows. **No JVM shutdown hooks run**, so players are not saved and the embedded postmaster is
  left orphaned holding `.data/postgres` until the next boot reuses it. Use a direct-JVM run
  configuration (`Game Server (graceful stop)`, main class above, working dir = repo root) when
  the orderly path matters; Stop then sends Ctrl+C and `GameBootstrap` stops services in order
  before Central and PostgreSQL. A leftover postmaster is survivable — boot reuses it — but can be
  cleared with `pg_ctl -D .data/postgres -m fast stop` (binaries under `%TEMP%/embedded-pg/PG-*/bin`);
  a clean stop removes `postmaster.pid`.
- Tests: JUnit 5, parallel by default. Run with `gradlew test` or per-module.
- Cache tasks (or-cache module): `buildCache`, `freshCache`, `cleanCs2`,
  `mergePluginGamevals`, `dumpLocs`, `dumpSeqs`. Cache data comes from OpenRS2 `.data/`.
- `gradlew :or-cache:dumpLocs -Plocs=loc.bob,12345` prints every tile a loc is placed on - plane,
  angle, shape, cache name and ops. `-Plocs=x1:z1:x2:z2` dumps a box instead. This is how you find
  where scenery actually stands without logging in; obstacle landings and map edits both need it.
- `gradlew :or-cache:dumpSeqs -Pseqs=seq.name,1234` prints how many ticks an animation runs for.
  Anything that carries a player has to last as long as its animation, or they arrive ahead of their
  own feet.
- `gradlew travelReport` boots the server, writes `build/reports/travel-coverage/` (every ladder,
  stair, door and entrance op nothing answers, plus regenerated `auto_*` tag configs) and exits.
- `gradlew :or-cache:downloadTransports` imports the latest Shortest Path tables into
  `content/travel/map-transports/src/main/resources/transports/` using the existing gameval
  names and exports the loc IDs it used to
  `or-cache/build/reports/transports/shortest-path-locs.rscm`.
  Revision sync runs the same import.
- Typical content loop: edit Kotlin in `content/` → `gradlew run` and test. If you
  touched a `-pack` module's resources or a `gamevals.toml`, rebuild the cache
  (`buildCache`) before running.

## Modules

| Module | Purpose |
|---|---|
| `engine/` | Game loop, event bus, routing, coroutines, `PluginScript` base + module framework |
| `api/` | ~40 submodules of DI-managed domain logic: combat, stats, shops, cache, player state, interactions. This is the API plugins consume |
| `content/` | Gameplay plugins by category: `areas`, `bosses`, `drops`, `events`, `interfaces`, `quest`, `skills`, `travel`, `other` |
| `server/` | Runtime: `app` (entry), `install`, `logging`, `services` (DB/central), `shared` (plugin loader) |
| `or-cache/` | Cache builder (main: `dev.openrune.CacheToolsKt`); merges gamevals from content `-pack` modules |
| `tools/` | `osrs-mcp`, `wiki-dumping`, progress generator |

## Writing content plugins

New gameplay = new `PluginScript` subclass in a `content/` submodule. No registration:
`PluginScriptLoader` classpath-scans for `PluginScript` subclasses at startup and Guice
injects `@Inject` constructors.

```kotlin
class Bob @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.bob") { startDialogue(it.npc) }
        onOpNpc3("npc.bob") { player.openShop(it.npc) }
    }
}
```

Conventions:
- Package `org.rsmod.content.<category>.<subcategory>`; reference example:
  `content/areas/city/lumbridge/` (LumbridgeScript.kt, npcs/Bob.kt).
- Bind handlers in `startup()` with the DSL from `api/script`: `onOpNpc1..5`,
  `onOpLoc1..5`, `onOpHeldU`, `onItemOnItem`, `onUnimplementedOpNpcN`, etc.
  Identifiers are gameval symbols like `"npc.bob"`, `"loc.winch"`.
- Blocking flows (dialogue, animation waits) are `suspend` functions running through
  the coroutine/`ProtectedAccess` DSL.
- Content `-pack` sibling modules hold cache data (`src/main/resources`); script
  modules hold Kotlin. Pack modules are merged into the cache automatically.
- Drop tables: TOML or Kotlin `@RegisterDropTable` DSL — see `docs/drops.md`.
- Item and activity analytics: see **Analytics logging** below. New gameplay that
  moves items, virtual storage, or records a tracked activity must stay on that
  pipeline so Central can ingest it.
- Quest journals: recordings first, then the OSRS wiki. If those have no journal
  text, the RS3 wiki sometimes does — e.g.
  [Transcript:Monk's Friend/Journal](https://runescape.wiki/w/Transcript:Monk%27s_Friend/Journal).
  Before using it, open the quest's **Update history** on the RS3 wiki. OSRS launched
  in August 2007: for a quest that was already in at launch, use the RS3 journal only
  if RS3 has had no major rework since then. For a quest RS3 added later and OSRS
  ported afterwards, use the RS3 journal if that quest never had a major rework.

## Analytics logging

Provenance and activity events spool in `api/analytics` and POST to Central at
`/internal/analytics/ingest`. Central lives in
[OpenRune-Central-Server](https://github.com/OpenRune/OpenRune-Central-Server).
Coverage of current item paths is in `docs/analytics-item-coverage.md`. Central's
older moderation writer is documented in
[activity-logs.md](https://github.com/OpenRune/OpenRune-Central-Server/blob/main/docs/activity-logs.md).

Inventory and virtual-storage logging is automatic. Every `api/invtx` commit
records player-owned item changes; content must not add a second tracking call:

- Move items with `invAdd`, `invDel`, `invSwap`, `invTransfer`, `invClear`, and the
  other `api/invtx` transactions. Those commits publish `PlayerInvChangedEvent`.
- Slot writes go through those transactions. `inv[slot] = ...` and writes into
  `inv.objs` do not compile. Use `inv.add` / `inv.del` / `inv.swap` for the common
  cases, or `inv.set` / `inv.setAll` / `inv.setVars` when a specific slot must change.
  Those helpers run through the same transaction commit path. Player-level
  `invAdd` / `invDel` / `invSwap` still work and use the same path.
- Clear a player-owned inventory with `fillNulls()`. That records the losses.
- Charge-only `vars` updates on the same obj id publish `PlayerInvVarsChangedEvent`.
  Login restore uses `restoreSlot` and is not item creation.
- Virtual stores implement `VirtualStorage` with a `snapshot` reader. Mutate them
  through `storage.mutate(player) { ... }` so the quantity change is recorded
  immediately. A later var write that skips `mutate` is recorded after the current
  player actions. Tracking still diffs snapshots each cycle as a safety net. Object
  and enum stores are discovered at boot; the store name defaults to the class
  name in snake_case.
- Do not wrap content handlers in extra tracking calls when the mutation already
  goes through those layers. Do not treat login restore as item creation; login
  writes a snapshot instead.

When new gameplay stores items outside a real inventory (varbits, attrs, a new
pouch), add a `VirtualStorage` type with a snapshot reader and mutate it through
`storage.mutate(player) { ... }`. Keep the backing varbits or attrs private to
that store. Object stores are picked up automatically. When a new activity is worth auditing (quest, minigame,
staff action, currency sink) and no existing event covers it, add a tracker plus
a `TrackingScript` record, then
extend Central ingest/storage in OpenRune-Central-Server so the new `eventType`
is accepted and queryable. Keep capture off the game thread: spool locally, never
block a tick on HTTP. Item lots and the admin Analytics tab live on Central;
do not add per-item UIDs to `InvObj`. The game posts gzip batches to Central
`/internal/analytics/ingest`. That route ships with the Central build the world
embeds; a Central jar without it answers HTTP 404.

Inventory mutations go through `api/invtx` only. Do not assign `inv[slot]`, write
`inv.objs`, or call `restoreSlot` from gameplay. Use `inv.add`, `inv.del`, `inv.swap`,
`inv.set`, `inv.setAll`, `inv.setVars`, or the player helpers `invAdd`, `invDel`,
`invSwap`, `invTransfer`, and `invClear`. Those APIs share the transaction commit
path, which always records quantity and charge changes for player-owned inventories.

### XP sources

Every `XP_GAIN` stores a training source. Combat stats (`attack`, `strength`,
`defence`, `hitpoints`, `ranged`, `magic`, `slayer`) use the NPC being fought as
`npc:<gameval>`. Skill XP uses the action that granted it. If neither is known,
the source is `unknown`. Do not write the stat name as the source.

Note the source on the same tick, immediately before the XP grant:

```kotlin
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.TrainingXpSources

TrainingXpSource.note(player, "hunter:npc.crimson_swift")
player.statAdvance("stat.hunter", xp)

TrainingXpSource.note(player, TrainingXpSources.of(product))
TrainingXpSource.note(player, TrainingXpSources.of(context))
```

Use a normal import. Do not write `org.rsmod.api.player.stat.TrainingXpSource.note`
at the call site. Prefer `TrainingXpSources.of(...)` when the action already has a
`SkillingProduct`, `SkillingActionContext`, or `PrayerSkillAction`. Otherwise write
a stable source string with the full gameval in the source, listed as a real
literal rather than built from a suffix or prefix:

| Kind | Source |
|---|---|
| Combat / slayer on an NPC | `npc:npc.goblin` |
| Hunter catch | `hunter:obj.bird_snare` or the creature gameval |
| Construction furniture | `construction:<furniture>` |
| Prayer bury / scatter / offer | `bury:obj.bones`, `scatter:obj.fiendish_ashes`, `offer:loc.chaosaltar:obj.dragon_bones` |
| Mining / woodcutting / cooking | `mining:loc.ore:obj.copper_ore`, `woodcutting:loc.tree:obj.logs`, `cooking:obj.shrimp` |
| Lamp, quest, or other one-off | `lamp`, `quest:<questKey>`, or another short literal |
| Unknown | leave it; the tracker writes `unknown` |

`SkillingProducts.awardSkillingProduct` and `SkillingActionCompleteEvent` already
note a source. Add `TrainingXpSource.note` only on XP paths that skip those.
Combat XP does not need a content-side note: `TrackingScript` snapshots the
interacting or facing NPC when the XP is gained.

### Activity trackers

Call the existing tracker from the authoritative completion, unlock, or payment
point. Do not invent a second event for the same action.

| Tracker | When to call |
|---|---|
| `QuestProgressTracker` | quest stage change or completion |
| `ClueTrailTracker` | clue opened or casket completed |
| `SlayerTaskTracker` | assign, complete, skip, block, extend |
| `CollectionLogTracker` | first time `CollectionLog.grant` unlocks an item |
| `MinigameTracker.completed` | Fight Caves, Gauntlet, ToA, Moons, or a new minigame/raid finish |
| `DeathFeeTracker.paid` | gravestone, Death's Office, or retrieval fee paid |
| `DeathLossTracker.lost` | items deleted, dropped, or stored on death |
| `TrainingXpSource.note` | XP grant whose source is not already noted |

`MINIGAME_COMPLETE` takes a short activity id (`fight_caves`, `gauntlet`, `toa`),
a mode (`normal`, `corrupted`, `expert`), and duration in ticks when you have it.
Collection log tracking belongs in `CollectionLog.grant`, not in each drop table.
Loot already publishes `PlayerLootEvents.Received`; keep delivering loot through
`LootDelivery` so the source NPC, loc, or obj is recorded.

When a new activity is worth auditing and no tracker covers it, add a tracker
object in `api/analytics` (or `api/death` if it must stay off an analytics
dependency), call it from the content completion point, record it in
`TrackingScript`, and add a Central query plus an Analytics tab table. Reuse an
existing `eventType` when the payload already fits. Keep capture off the game
thread. After adding a source or event, update `docs/analytics-item-coverage.md`.

## State storage — attrs are a last resort

The `Attrs`/`AttributeKey` system is for state that genuinely doesn't fit anywhere
else. Reach for it last, not first:

- Basic state (enums, ints, booleans, timers, counters, flags) should go through
  varbits/varps, not attrs.
- Transient/session state (cleared on logout, not needed across ticks/reconnects)
  → temporary varbits/varps.
- Persistent state (needs to survive logout/save) → permanent varbits/varps.
- Only use `AttributeKey`/attrs when the data can't be represented as a varbit/varp
  (e.g. complex objects, non-serializable runtime-only references) — not as a
  shortcut to avoid registering a varbit/varp.

## Never hold a Player or Npc in a long-lived collection

`private val applicants = mutableListOf<Player>()` on a `@Singleton` or `object` is
a memory leak waiting for one missed removal. Nothing fails when it happens — the
entity just stays alive after logout or despawn and the heap grows — which makes it
one of the worst classes of bug to track down. Flag it in review; don't write it.

Locals and parameters are fine (`val struck = HashSet<Player>()` inside a function).
The rule is about fields that outlive a single call.

Reach for these, in order:

- **Key by `PlayerUid`**, not `Player` — `content/skills/slayer/.../SlayerSuperiorManager.kt`
  (`mutableMapOf<PlayerUid, MutableSet<Npc>>()`). Resolve back to the entity when
  you need it.
- **`Collections.synchronizedMap(WeakHashMap())`** when you really need the entity as
  the key — `content/interfaces/combat-tab/.../CombatTabScript.kt`.
If a strong reference genuinely has to live for a few ticks, bound it at the point
you create it:

- `try { ... } finally { set.remove(player) }` —
  `content/bosses/vardorvis/.../VardorvisInstance.kt`.
- A `worldQueues.add(n) { ... }` registered in the same breath as the insert, so it
  fires whatever happens — `content/bosses/vardorvis/.../VardorvisStrangle.kt`.
- A tick loop that tests `player.isSlotAssigned` / `npc.isSlotAssigned` and drops the
  entry itself — `content/bosses/doom-of-mokhaiotl/.../DoomAcid.kt`.

A module-level `onPlayerLogout` hook that clears the map works, but it is the weakest
option: it puts the cleanup far from the insert, so the next map added to that module
silently misses it. Never rely on a cleanup path that only runs on the happy case —
removing on success alone leaks every time entry is aborted or the player drops.

`PlayerLogoutProcess.forceExitAreas()` does fire `onAreaExit` on logout, so sets
populated from `onArea`/`onAreaExit` pairs are cleaned for you.

## Gamevals

Gamevals are the symbolic name → id mappings behind every `"npc.bob"` /
`"loc.winch"` style reference. Scripts and configs always use these symbols; never
hardcode raw numeric ids in content code.

- Storage: `.data/gamevals/*.rscm` text tables (`obj`, `area`, `category`, `content`,
  `currency`, `enum`, `dbtable`/`dbrow`, `param`, `stat`, `varbit`/`varp`/`varn`/
  `varobj`/`varcon`, `clientscript`, `timer`, `queue`, `controller`, `walktrigger`,
  `hunt`, etc.), one `name=id` per line. The file name *is* the table name
  (`GameValProvider` reads `file.nameWithoutExtension`), so renaming a `.rscm` renames
  the prefix every reference must use. NPC/loc/interface-component symbols live in the
  binary dumps under `.data/gamevals-binary/` (`gamevals.dat`,
  `gamevals_components.dat`, `max-ids.toml`), produced from the cache.
- Reference format in scripts: `"<table>.<name>"`, e.g. `onOpNpc1("npc.bob")`,
  `onOpLoc1("loc.winch")`, and the same symbols in drop tables and TOML configs.
- Gamevals are stated explicitly and in full. Never build one from a base plus a suffix,
  a template (`"obj.watering_can_$n"`) or a `startsWith` prefix. List every full symbol
  (a `listOf`/`setOf` of the real names), so `checkGamevals` can verify each one against
  the cache. `gradlew :or-cache:checkGamevals` it reports every
  `"<table>.<name>"` literal that no gamevals table defines, and
  `-PfailOnMissing` makes it exit non-zero for CI.
- Comparing a cache type against a known symbol: use `type.gameval` (every cache type exposes
  it — `ItemServerType`, `NpcServerType`, `ObjectServerType`, `SequenceServerType`, `StatType`,
  `SpotanimType`, `AreaType`, `MidiType`, `CategoryType`, `InventoryServerType`,
  `VarpServerType`, plus extensions in `dev.openrune.rscm.Gamevals` for `DBRowType`,
  `DBTableType`, `VarBitType`, `InterfaceType`, `ComponentType`):

  ```kotlin
  if (npc.visType.gameval == "npc.wild_cave_superior") { ... }
  when (ore.gameval) { "obj.enakh_sandstone_tiny" -> ... }
  ```

  Generated dbtable rows carry the same thing per column: a typed column `rockObject` gets a
  sibling `rockObjectGameval` (or `rockObjectGamevals: List<String>` for list columns).
  These keep the full literal in source, so `checkGamevals` still verifies it.
- Don't call `RSCM.getReverseMapping(table, id)` directly, use `type.gameval`. The first call
  for a table builds an id → symbol index of the whole table, later calls are a map lookup. To
  test membership in a known set, resolve the symbols once with `"obj.x".asRSCM(RSCMType.OBJ)`
  into a `Set<Int>` and test `type.id in set`. For handler registration pass the type itself
  (`onOpHeld1(type)`, `onOpLoc1(type)`); those overloads subscribe by `type.id`, while the
  `String` overloads are for literal gamevals.
- Custom symbols for new content: add a `gamevals.toml` in the content module's
  `src/main/resources` with `[gamevals.<table>]` sections:

  ```toml
  [gamevals.obj]
  poh_tablet_shootingstar = 63477

  [gamevals.dbrow]
  shooting_star_dwarven_mine = 64678
  ```

  Don't pick ids by hand. Write `my_symbol = -1` and `buildCache` replaces the `-1` with a free
  id; commit the assigned number, not the placeholder. When you need the numbers up front, or a
  consecutive block, run
  `gradlew :or-cache:freeGamevals -Ptable=varbit -Pcount=5 [-Pconsecutive]`. Without `-Ptable` it
  lists how many ids each table has left.

  `PluginGamevalMerger` walks `content/` for these files and merges them into
  `.data/gamevals` during the cache build (`mergePluginGamevals` /
  `buildCache`) — re-run it after adding or changing symbols. Custom ids sit in the
  high range (~63000-65535 in existing modules) to stay clear of cache ids.
  Working examples: `content/events/shooting-stars`, `content/generic/generic-locs`,
  `content/interfaces/collection-log`.

## Game data lives in the cache

Lookup data (item→value maps, per-tier rates, location lists, recipe tables) belongs
in the cache as dbtables and enums, read through the generated accessors. Hardcoded
Kotlin `mapOf`/`listOf` tables, `when` lookups and Kotlin enum classes carrying game
data are the wrong shape: the cache is the single source of truth, and Jagex's own
data is already there.

- Search first: Jagex usually ships the table or enum you need
  (`gameval_search`, osrs-dumps). Use it as-is.
- New data goes in the module's `-pack`:
  - dbtables: TOML is the preferred way to add table data. Put one table per file
    under `pack/src/main/resources/pack/dbtables/`; the packer loads that directory
    automatically, so leave `PluginPack.dbTables()` empty. Use RSCM symbols rather
    than raw ids, and put defaults on the column. See
    `content/skills/hunter/pack/src/main/resources/pack/dbtables/hunter_bird_house.toml`.
    Do not add new tables with the old Kotlin `dbTable("dbtable.x") { ... }` DSL.
  - enums: `[[enum]]` TOML under `pack/configs/` — see
    `content/skills/crafting/pack/.../crafting_enums.toml`.
  - Register the symbols in `gamevals.toml`, then `buildCache`.
- Pick the shape by how much data there is — a dbtable is not the default:
  - Two fields per entry (a key → value pair): use an enum.
  - More than two fields per entry across a real set of entries: use a dbtable.
  - Data that gets looked up a lot (by column value, reverse lookups, filtering) favours
    a dbtable.
  - Don't create a dbtable for a pair or a tiny set just to avoid a hardcoded map.
- Read it through the generated code in `api/generated` (gitignored, rebuilt by
  `buildCache`): `org.rsmod.api.table.<Name>Row` (`all()`, `getRow(...)`, typed
  column properties) and `org.rsmod.api.enums.<Group>Enums.<enum_name>`. Use these
  over raw `ServerCacheManager`/column-index lookups.
- Kotlin enum classes are for code-side state machines and closed sets of
  behaviour, not for carrying data tables.

## Interfaces & CS2 (clientscripts)

How custom interfaces flow through the stack.

Server side (Kotlin):

- Interface layouts are `.if3` files in a content module's `-pack` submodule, under
  `src/main/resources/pack/interfaces/`: the interface's name, width and height, then
  its components with type, parent, position, size, text, font and options. The
  reference example in this repo is
  `content/other/spawn/pack/src/main/resources/pack/interfaces/spawn_menu.if3`
  — a full 512x334 window with border, search bar, button row, scrollable grid and
  scrollbar; copy its structure.
- Open/close with the player UI API (`ifOpenMainSidePair` and friends); react with
  `onIfOpen("interface.bankside")` / `onIfClose(...)` in a `PluginScript`.
- The server drives client behaviour with
  `runClientScript(scriptId, ...args)` (`api/player-output/.../ClientScripts.kt`),
  which also has named wrappers for common scripts (menus, chatbox inits, etc.).

Reference dumps — how Jagex actually built things:

- [Joshua-F/osrs-dumps](https://github.com/Joshua-F/osrs-dumps) holds raw dumps of
  the packed cache: decompiled CS2 under
  [`script/`](https://github.com/Joshua-F/osrs-dumps/tree/master/script) (one `.cs2`
  per clientscript, e.g.
  [`[clientscript,1v1arena_clear_opbutton].cs2`](https://github.com/Joshua-F/osrs-dumps/blob/master/script/%5Bclientscript%2C1v1arena_clear_opbutton%5D.cs2))
  and interface definitions under
  [`interface/`](https://github.com/Joshua-F/osrs-dumps/tree/master/interface)
  (one `.if3` per interface, e.g.
  [`1v1arena_results.if3`](https://github.com/Joshua-F/osrs-dumps/blob/master/interface/1v1arena_results.if3)).
- When building or debugging an interface or clientscript, look up the closest
  official equivalent there to see the real component tree, ops and script logic
  before writing your own.

## Interface design

Goal: a custom interface should be indistinguishable in style from a Jagex one.
[osrs.design](https://osrs.design) is the visual reference gallery; the working rules
are below so you rarely need to look things up.

### Borders and frames

- **Steel border** — the modern standard window frame: grey riveted metal edging,
  9-sliced (corner sprites + tiled edge sprites, never stretched). Use it for every
  new or reworked interface. Newer OSRS interfaces (collection log, settings,
  achievement diaries) all use it.
- **Iron border** — the darker legacy frame on old interfaces. Do not use it for new
  work; only keep it when editing an existing iron-framed interface where restyling
  is out of scope.
- **Thin border** — the 1px bevel box (light top/left, dark bottom/right inset look)
  for structure inside a window: list boxes, section panels, item wells, input
  areas. Reuse the shared `thin_border` components rather than drawing new rects.
- Border sprites are 9-slice sets: corners fixed, edges tiled. Layer order: frame on
  top, content clipped inside, background behind.

### Colors

- Orange `#FF981F` — static labels and titles (the classic interface orange).
- White `#FFFFFF` — dynamic values and body text.
- Yellow `#FFFF00` — hover state, selected options, clickable option text.
- Red `#FF0000` — warnings/errors/disabled destructive; green `#00FF00` — success or
  positive confirmation.
- Grey `#9F9F9F` — disabled/inactive text.
- All text over textured backgrounds gets the 1px black drop shadow (down-right);
  never plain unshadowed text on parchment/stone.
- Backgrounds come from the standard sprite fills (dark brown panel, parchment
  scroll) — reuse existing background sprites, never flat-color rectangles.

### Typography

- Cache fonts only: `p11` (small plain), `p12` (regular plain), `b12` (bold) and the
  quill fonts for quest/scroll styling. No custom fonts.
- Titles: centered at the top of the frame, orange, usually `b12`. Labels orange,
  values white, one size step apart at most. Don't mix more than two fonts per
  interface.

### Components — reuse, never rebuild

- **Interface frame**: reuse the standard frame component — its CS2 automatically
  builds the steel border, the centered title text AND the close button. Never add
  your own title text or close X on top of it; just supply the title string.
- **Buttons**: standard stone buttons (gold-to-yellow gradient text on stone) with
  hover state; primary/secondary/danger variants exist — copy from a shipped
  interface.
- **Scrollbar**: the standard 16px scrollbar (up/down arrows + draggable thumb) —
  wire the existing scrollbar component/CS2, don't build one.
- **Dropdowns**: reuse the existing dropdown layers (content layer + popup layer that
  overlays the list, as in the production interface's `category_dropdown_popup`).
- **Checkboxes/toggles, tabs, progress bars, tooltips**: all have standard sprites
  and scripts — lift them from bank/settings/collection log instead of inventing.
- **Sprites over rectangles**: build visuals from existing cache sprites that match
  the interface style (frames, fills, dividers, slot backgrounds, icons) instead of
  plain rectangle/filled-rect components. Rectangles are a last resort for things no
  sprite covers — and even then match the palette; a flat rect next to textured
  sprites reads instantly as custom.
- General rule: find the shipped interface closest to what you're building and copy
  its component structure, sprite ids and spacing, then change only the content.

### Standard sizes and metrics

Baseline numbers, taken from this repo's `spawn_menu.if3` and the OSRS client:

- Full-screen modal window: **512x334** (the fixed-mode viewport; never exceed it —
  it must also be checked in resizable mode).
- Title bar strip: **36px** tall, title text centered in it.
- Content inset from the frame: **10px** on each side.
- Scrollbar: **16px** wide with a **2px** gap to the content it scrolls; flush right.
- Button rows: buttons ~**48px** wide on a **52px** pitch (4px gap), row height
  **20px** with 4px vertical padding.
- Interface gold/orange: **`0xff981f`** — same value everywhere (titles, labels,
  button text).

### Layout rules

- Title bar top-center and close button top-right come free from the frame
  component's CS2 — never place them manually. Keep consistent inner padding from
  the frame; scrollable lists sit flush against their scrollbar on the right.
- Derive positions and sizes from the metrics above so spacing stays consistent when
  sizes change. In `spawn_menu.if3` the content is 492px wide (512 - 2 * 10) and the
  grid 474px (492 - 16 - 2).
- Verify with `screenshot {interfaceId}` + `dump_interface` against an existing
  Jagex interface of the same shape — bounds, spacing and colors should match.

## Config

- `game.yml`: name, `game-port: 43594`, `revision: 243`, environment, world id,
  central-server link (PostgreSQL). `game.example.yml` documents extra keys, e.g.
  `gameplay.quest-requirements.mode` (`assume-completed` / `respect-progress` /
  `virtual-completions`) and remote central config.

## Docs worth reading before touching a system

`docs/`: `world-types.md` (gameplay modes: leagues/gridmaster, per-mode saves),
`world-type-plugins.md` (scoping a plugin to a world type),
`drops.md` (drop table DSL + wiki dumper), `doors.md`, `gates.md` (quest and member
access gates), `instances.md`, `ironman.md`, `boss-hp-bar.md`, `quirks.md` (known OSRS
deviations), `external-plugins.md` (loading/hot-loading plugins from outside this repo's build),
`mcp.md` (game server MCP, osrs-mcp and client MCP: tools, dashboards, evidence order),
`setup-commands.md` (admin commands for test gear and damage),
`analytics-item-coverage.md` (inventory, virtual storage, and activity analytics coverage),
`RELEASE_CI.md` (release zip CI). Central activity logs and ingest live in
[OpenRune-Central-Server](https://github.com/OpenRune/OpenRune-Central-Server).
`PROGRESS.md` is generated by
`tools/progress/content-progress.mjs` — never edit by hand.

## Dependencies

`base-conventions` and `test-conventions` already give every module Guice, or-cache and
MockK, plus `plugin-commons` for every non-pack `content/` module. Never declare those
again in a module's `build.gradle.kts`.

Pick the scope by how the dependency is used:

- `api` — the dependency's types appear in this module's **public** signatures (parameters,
  return types, supertypes, public properties). Consumers cannot name those types otherwise.
- `implementation` — used only inside the module.
- `runtimeOnly` — needed at runtime but never imported (JDBC drivers, logging bindings).
- `compileOnly` — not used here; this repository ships everything it compiles against.

Versions come from `gradle/libs.versions.toml`; don't hardcode coordinates in a module.

`gradlew` is not involved: `python3 tools/scripts/check_module_deps.py --include-worktree`
checks the modules you changed and reports unused libraries, wrong scopes and
convention-provided duplicates. PR Checks runs the same script against the base branch and
comments on the pull request.

## Code style

- ktlint 1.5.0 via Spotless, ratcheted from `origin/main` (only changed files checked).
- `.editorconfig`: 4-space indent, 100-char lines, LF. Most ktlint standard rules are
  off; only the auto-correctable hygiene allow-list applies, so wrapping and line
  breaks are yours — match the surrounding file.

### Naming

- Constants are `SCREAMING_SNAKE_CASE`: every `const val`, and every top-level or
  `object`/`companion object` `val` holding fixed, immutable data
  (`private const val MAX_HITS = 3`, `private val SAFE_TILES = setOf(...)`).
- Everything else follows standard Kotlin casing: `PascalCase` types and enum
  entries, `camelCase` functions, properties and locals.
- `api/config/.../Constants.kt` (`dm_default`, ...) is a lowercase legacy holder
  inherited from RSMod; leave it as is, but give new constants elsewhere constant
  case.

### Comments — less is more

Default to no comments; the code and its names should carry the meaning.

- Only document methods that are genuinely complex AND large — a short KDoc explaining
  the why/algorithm. Small or obvious methods get nothing, however important they are.
- No single-line comments restating what the next line does (`// open the shop`,
  `// loop over players`). Delete these on sight.
- No mid-method comments except inside truly complex logic where a non-obvious
  invariant, game quirk, or ordering constraint needs stating — and then one line,
  about the constraint, not the mechanics.
- Same rule for variables and properties: no comment on a field whose name already
  says what it is. Rename instead of commenting.
- Never leave narration comments about a change you just made ("now uses X",
  "fixed the bug where..."); that belongs in the commit message.

## Unit tests — where they earn their keep

Tests go where a break would be silent or expensive. The question is not whether code
*can* be tested but whether a mistake in it would go unnoticed — if a bug shows up the
moment you look at the thing in a client, or the compiler catches it, it does not need
a test. These three are where that bar is met; verify everything else in a live client.

- **Complex logic and maths**: combat formulas, accuracy/max-hit rolls, drop-rate
  and probability maths, XP curves, pathing/geometry, multi-branch state machines —
  anything where an off-by-one or wrong rounding is silent in play. Complex means the
  maths itself carries the risk; a threshold, interval or flag comparison is not
  complex however many branches it has.
- **Anything that moves items** in or out of an inventory, bank, shop, trade,
  equipment slot or ground stack. Every such flow needs a test proving no item can
  be duplicated or lost. Cover the dupe paths:
  - full inventory / no space mid-transaction (the whole action rolls back);
  - stack overflow at `Int.MAX_VALUE`;
  - repeated or same-tick clicks, and the source item vanishing between the
    check and the take (dropped, banked, already consumed);
  - every item taken is accounted for: total count of each obj before and after
    matches what the action is meant to do.
- **Edits to `engine/`**: the game loop, event bus, routing, coroutines, service
  lifecycle and the collections every plugin sits on. A regression here is silent
  and repo-wide, so changed behaviour needs a test pinning it.

Skip tests for straight-line content wiring (dialogue, simple op handlers, NPC
spawns, interface layout) and for config-matches-cache/wiki checks — the live
client covers those.

Keep the ones you do write proportionate. One test pinning the behaviour beats six
walking variations of the same arithmetic, and a rule simple enough to read at a glance
— a threshold, an interval, a flag, a constant lookup — is cheaper left untested than
maintained forever. When a change sits on the edge, say so in a sentence and let the
user decide instead of writing the test anyway.

## Testing changes in a live client

The [OpenRune-Developer-Tools](https://github.com/OpenRune/OpenRune-Developer-Tools)
client plugin runs an MCP server inside the game client (`http://127.0.0.1:7780/mcp`)
that lets an AI agent drive and observe the game directly: screenshot interfaces,
inspect widgets by packed id, read varbits/varps/clientscript/chat history, click and
drag components, walk dialogue trees, interact with NPCs/objects/items, and block on
game conditions.

Every call is visible live on the dashboard at `http://127.0.0.1:7780/` — the user
watches there while an agent works, so there is no need to narrate each tool call.
It shows every MCP call as it happens with arguments, duration, pretty-printed JSON
results and screenshot thumbnails (click to zoom), plus session stats
(calls/errors/avg ms), a tool-name dropdown filter, errors-only toggle and
pause/follow controls. It keeps the last 100 calls, backed by `GET /log?after=<id>`
on the same port.

When verifying server content in-game, prefer these tools over asking the user to
test manually. The plugin self-updates from GitHub releases on client startup.
The game server MCP on port 7770 adds live world tools and the same evidence catalog;
see [docs/mcp.md](docs/mcp.md).

Get a test character ready with `::master` and `::gear <boss or style>` (`::gear` lists the sets)
instead of spawning items one by one. `::dmgmod 3` shortens long fights. Read
[docs/setup-commands.md](docs/setup-commands.md) first: it has the messages scripts can wait for
and says which tests must run without `::dmgmod`.

### Install / connect (one-time)

Download the latest release jar into each client's sideload folder:

The scripts below download the jar, register the MCP server with Claude Code, and
allow all `openrune` tools so agents aren't stopped by per-call permission prompts. Run
them from the repo root.

Windows (PowerShell):

```powershell
foreach ($dir in ".runelite", ".rsprox") {
  $target = "$env:USERPROFILE\$dir\sideloaded-plugins"
  New-Item -ItemType Directory -Force $target | Out-Null
  curl.exe -L -o "$target\OpenRune-Developer-Tools.jar" `
    https://github.com/OpenRune/OpenRune-Developer-Tools/releases/latest/download/OpenRune-Developer-Tools.jar
}
claude mcp add --transport http openrune http://127.0.0.1:7780/mcp
New-Item -ItemType Directory -Force .claude | Out-Null
if (-not (Test-Path .claude\settings.local.json)) {
  Set-Content -Encoding utf8 .claude\settings.local.json '{ "permissions": { "allow": ["mcp__openrune"] } }'
}
```

Linux / macOS:

```bash
for dir in .runelite .rsprox; do
  mkdir -p "$HOME/$dir/sideloaded-plugins"
  curl -L -o "$HOME/$dir/sideloaded-plugins/OpenRune-Developer-Tools.jar" \
    https://github.com/OpenRune/OpenRune-Developer-Tools/releases/latest/download/OpenRune-Developer-Tools.jar
done
claude mcp add --transport http openrune http://127.0.0.1:7780/mcp
mkdir -p .claude
[ -f .claude/settings.local.json ] || \
  echo '{ "permissions": { "allow": ["mcp__openrune"] } }' > .claude/settings.local.json
```

Then start the client with `--developer-mode` (sideloaded plugins only load then)
and enable **OpenRune-DeveloperTools** once in the plugin sidebar (persists).

If `.claude/settings.local.json` already exists, the scripts leave it alone — merge
`"mcp__openrune"` into its `permissions.allow` array manually.

### Example prompts

Plain requests map straight onto the tools — one or two calls, no screenshots needed:

| Ask | What the agent should do |
|---|---|
| "drop a shark" | `item_action {itemName: "shark", option: "Drop"}` |
| "give me the dialogue for the Wise Old Man" | `interact_npc {npcName: "wise old man"}` then `get_dialogue`, `select_option`/`continue_dialogue` through every branch, report the tree |
| "what right-click options does the banker have?" | `get_npc_menu {npcName: "banker"}` |
| "open the vote interface on the vote npc" | `get_npc_menu {npcName: "vote"}` then `click_menu_option {option: "Vote"}` |
| "chop a tree and prove it worked" | `interact_object {nameFilter: "tree", option: "Chop down"}` then `wait_for {condition: "chat_message", textContains: "logs"}` |
| "what's in my bank?" | `get_inventory {inventoryId: 95}` |
| "pick up the coins on the floor" | `list_ground_items {nameFilter: "coins"}` then `pickup_item` with the returned id/tile |
| "which varbits change when I toggle run?" | toggle via `click_component`, then `get_var_history {sinceMs: 3000}` |
| "does my new interface layout match the design?" | `screenshot {interfaceId: <id>}` + `dump_interface` and compare bounds |
| "walk to 3222, 3218" | `walk_to {x: 3222, y: 3218}` then `wait_for {condition: "at_tile", x: 3222, y: 3218}` |
| "spawn an abyssal whip" | `type_chat {text: "::item 4151"}` (server `::` commands) |

### Example verification flows

New NPC dialogue (after adding a `PluginScript` with `onOpNpc1`):

```
interact_npc {npcName: "bob"}
get_dialogue                       -> expect type "npc" with your text
select_option {option: 2}          -> walks a Chatmenu branch
continue_dialogue                  -> advances and returns the next state
```

Interface layout work:

```
list_interfaces                        -> find your interface (group) id
screenshot {interfaceId: 620}          -> tight PNG of the whole interface
dump_interface {interfaceId: 620}      -> every component with bounds/text; diff two dumps
get_widget {componentId: 40632324}     -> one component's values (packed id = group << 16 | child)
set_widget {componentId: ..., x: 12}   -> nudge layout client-side before editing server code
```

Skilling / mechanics:

```
interact_object {nameFilter: "tree", option: "Chop down"}
wait_for {condition: "chat_message", textContains: "some logs"}
get_var_history {sinceMs: 5000}        -> which varbits/varps the action changed
get_script_history {sinceMs: 3000}     -> which clientscripts an interface fired
item_action {itemName: "logs", option: "Drop"}
```

Combat / effects:

```
interact_npc {npcName: "goblin", option: "Attack"}
wait_for {condition: "npc_dead", npcName: "goblin", timeoutMs: 30000}
get_effect_history {sinceMs: 10000}    -> animations/gfx that played
get_projectile_history {sinceMs: 10000}
```

Movement and state: `walk_to {x, y}` + `wait_for {condition: "at_tile", x, y}`;
`get_client_state` for position/region/energy/camera; `get_skills` for levels/xp;
`get_inventory {inventoryId: 93}` for container contents. `::commands` go through
`type_chat {text: "::item 4151"}`.

<!-- OPENWIKI:START -->

## OpenWiki

This repository has a generated `openwiki/` evidence index. It is optional just-in-time context, not required startup reading.

- Do not enumerate, preload, or search wikis at task start. Use retrieval when the user asks for it, when unfamiliar architecture or dependency behavior materially affects the task, or when source inspection leaves an important uncertainty. Stop once the question is grounded.
- When those conditions apply and OpenWiki retrieval tools are available, use `openwiki_search` for just-in-time context and `openwiki_read` for the relevant complete sections. If search returns `workspace_required`, ask which listed workspace to use and retry with its ID.
- Use `openwiki_list_workspaces` or `openwiki_list_wikis` when workspace membership itself needs to be discovered.
- If the retrieval tools are unavailable, read `openwiki/quickstart.md` and follow its links to the relevant pages.
- Treat source code and tests as authoritative. A brief's unknowns and review items are verification gaps, not automatic requirements.
- Prefer the narrowest quiet validation that proves the changed behavior. Preserve complete failure output.

The scheduled OpenWiki GitHub Actions workflow refreshes the repository wiki. Do not hand-edit generated OpenWiki pages unless explicitly asked; prefer updating source code/docs and letting OpenWiki regenerate.

<!-- OPENWIKI:END -->
