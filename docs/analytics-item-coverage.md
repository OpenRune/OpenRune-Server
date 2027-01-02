# Analytics coverage

Gameplay analytics spool in `api/analytics` and POST to Central
`/internal/analytics/ingest`. Capture stays off the game thread. Content should
use the inventory, storage, and tracker APIs below rather than wrapping each
handler.

## How tracking works

Item quantity changes are recorded by the inventory transaction commit itself,
plus `fillNulls()`, charge/`vars` updates, and `VirtualStorage.mutate`. Content
does not opt in. A var write that skips `mutate` is recorded after the current
player actions. Snapshot diffs each cycle still catch a store write that skipped
both. Same-tick
inventory, virtual storage, ground, and trade deltas are paired into transfers
when the action, transaction, or pickup recipient is known. Ambiguous quantity
matches stay unpaired. Death restore records the net inventory change, so kept
items stay in the ledger. Container keys include the world type. Central turns
those flows into FIFO item lots.

Activity events come from shared trackers and engine hooks. Call the tracker at
the authoritative completion, unlock, or payment point. Do not add a second event
for the same action.

Login restore is not item creation. Login writes snapshots instead.

## Everything tracked

### Items and economy

| Event | What it records |
|---|---|
| `ITEM_MOVE` | Transfer between inventories, bank, worn, trade, ground, or virtual storage |
| `ITEM_DELTA` | Item created or destroyed |
| `ITEM_TRANSFORM` | One item id becoming another, including note/unnote |
| `ITEM_VARS` | Charge or volume change on the same item id |
| `GROUND_SPAWN` | Owned player or NPC drop appearing on the ground |
| `GROUND_DESPAWN` | Owned ground item despawning |
| `INVENTORY_SNAPSHOT` | Persistent inventories and virtual stores on login, logout, and every 500 cycles |
| `SHOP_BUY` | Shop purchase, item, quantity, cost, and gamemode |
| `SHOP_SELL` | Shop sale, item, quantity, payment, and gamemode |
| `LOOT_RECEIVED` | Loot given to a player, with source NPC, loc, or obj |
| `TRADE_COMPLETE` | Finished trade, partner, and both gamemodes |
| `ITEM_COST_CATALOG` | Cache item costs at boot |

Tracked containers include backpack, equipment, bank, trade offer, gravestone,
Death's Office, STASH, tackle box, hunter and mixology storage, POH storage, and
retrieval inventories. Virtual stores include coal bag, plank sack, fish barrel,
gem bag and pouches, herb sack, rune pouches, essence pouches, mixology potion
storage, and Death's Coffer.

Shop buy/sell is tracked. Shop restock is world stock and is not player provenance.
Map boot items, map respawns, and unowned server spawns are not recorded as ground
adds. Pickup of those items is still recorded.

### Combat and death

| Event | What it records |
|---|---|
| `NPC_KILL` | NPC, damage, zone, boss flag, combat style |
| `PLAYER_DEATH` | Tile, PvP flag, and zone |
| `DEATH_LOSS` | Items deleted, dropped, or stored in a grave on death |
| `DEATH_FEE` | Gravestone, Death's Office, or retrieval fee |

Wilderness, Bounty Hunter, and revenant cave kills and deaths are included through
the zone on `NPC_KILL` and `PLAYER_DEATH`.

### Skills and XP

| Event | What it records |
|---|---|
| `XP_GAIN` | Stat, XP, and training source |
| `SKILL_ACTION` | Skill action source, XP, and alchemy coins when present |
| `LEVEL_99` | First time a skill reaches 99 |
| `STATS_SNAPSHOT` | Total XP, 99 count, combat level, gamemode |
| `STATS_DETAIL` | Per-skill XP |
| `GEAR_SNAPSHOT` | Weapon and attack style |

Combat XP source is `npc:<gameval>` for the NPC being fought. Skill XP source is
the action that granted it. If neither is known, the source is `unknown`.

### Activities

| Event | What it records |
|---|---|
| `QUEST_PROGRESS` | Quest key and stage |
| `QUEST_COMPLETE` | Quest completion |
| `CLUE_OPEN` | Clue opened and tier |
| `CLUE_COMPLETE` | Casket completed, tier, and completed count |
| `SLAYER_TASK` | Assign, complete, skip, block, extend |
| `COLLECTION_UNLOCK` | First collection log unlock of an item |
| `MINIGAME_COMPLETE` | Fight Caves, Gauntlet, ToA, Moons lunar chest |
| `TELEPORT` | From/to tiles and teleport type |
| `PET_SNAPSHOT` | Pets held or following |

### Session and world

| Event | What it records |
|---|---|
| `PLAYER_LOGIN` | Login tile, username, gamemode |
| `PLAYER_LOGOUT` | Logout tile |
| `CHAT_PUBLIC` | Public chat |
| `CHAT_PRIVATE` | Private chat and recipient |
| `STAFF_COMMAND` | Staff command and args |
| `POSITION_SAMPLE` | Online player tiles every 50 cycles |
| `WORLD_METRICS` | Online count, spool, ingest delay, heap every 100 cycles |

## Not tracked

- Login restore as item creation
- Display-only inventories
- Ground item `vars`
- Teleports that skip `ProtectedAccess.telejump` / `teleport`
- Grand Exchange, looting bag, and seed vault, which are not implemented

## Adding coverage

Move items with `api/invtx` transactions (`inv.add`, `inv.del`, `inv.swap`, `inv.set`).
Store extra items in a `VirtualStorage` with a snapshot reader, and change those
stores through `storage.mutate(player) { ... }`. Keep the backing varbits or
attrs private to that store. Mixology potion storage snapshots vial items so
deposits and withdrawals pair with inventory. Note XP sources with
`TrainingXpSource.note`. Call the existing tracker for a known activity. Add a new
tracker only when no current event fits, then record it in `TrackingScript` and
expose it on the Central Analytics tab.
