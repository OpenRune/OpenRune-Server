# Drop Tables

How NPC loot works in OpenRune, how to add or edit drops, and what the DSL syntax means.

**Simple tables** live in TOML under `content/drops/src/main/resources/drops/tables/` (mostly `monsters/`). They load at startup alongside Kotlin tables. Complex tables (manual conditions, bonus drops, herb variants, pre-roll separate rolls, etc.) stay as `@RegisterDropTable` Kotlin in `content/drops/src/main/kotlin/org/rsmod/content/drops/tables/monsters/`.

The wiki dumper writes simple tables to TOML by default and only emits Kotlin for tables that are not simple enough. Use `--no-toml` to skip TOML export.

---

## Quick mental model

When an NPC dies, the server rolls several loot stages:

1. **Guaranteed** — always rolled first; every entry that passes its checks is given.
2. **Pre-roll** — optional chances tried in order before the main table. The first one that gives something **replaces** the main drop.
3. **Main table** — one weighted pick from the pool (plus optional **separate** rolls).
4. **Tertiary** — rare independent rolls (clues, pets, brimstone keys, etc.).

Think of it like OSRS: common loot comes from the main weight table; rare stuff is often a separate `1 outOf N` roll.

---

## Simple tables (TOML)

Most wiki-dumped monster tables are **simple** — flat weighted main entries, shared subtables (`gem`, `herb`, …), guaranteed/pre-roll/tertiary chance lines, inline separate rolls, brimstone key roll, and standard hooks (looting bag, quest gates, clue scroll boxes). Those are stored as TOML instead of Kotlin.

**Location:** `content/drops/src/main/resources/drops/tables/monsters/*.toml`

**Loading:** `DropTableRegistry` reads all `drops/tables/**/*.toml` from the classpath **before** scanning `@RegisterDropTable`. If the same NPC is registered in both TOML and Kotlin, startup fails with a conflict error.

**Example** (main + tertiary clue roll with the combat-achievement rate baked into the denominator):

```toml
id = "Zoja Drops"
npcs = ["npc.canafis_woman11"]

[main]
total = 512
name = "Zoja Drops"

[[main.entries]]
weight = 10
obj = "obj.steel_axe"
count = 1

[[main.entries]]
weight = 2
shared = "gem"

[[main.entries]]
weight = 1
nothing = true

[[tertiary]]
numerator = 1
denominator = 121
clue = "easy"
```

| TOML | Meaning |
|------|---------|
| `[main]` / `[[main.entries]]` | Weighted main table (`total` = pool size) |
| `[[main.separate_rolls]]` | Inline `N outOf M separate { ... }` rolls |
| `[[guaranteed]]` | Always-dropped items |
| `[[pre_roll]]` / `[[tertiary]]` | `numerator` / `denominator` chance rolls |
| `[[pre_roll_separate_rolls]]` | Pre-roll `N outOf M rolls rsPlayerWeightedTable { ... }` |
| `shared = "gem"` | `SharedDropTables.gem` (and other known shared names) |
| `nothing = true` | Empty main-table roll |
| `[[main.entries.table]]` | Nested weighted table: the entry picks one of these |
| `rolls = 2` / `multiplier = 2` | Rolls the entry's item or table twice / doubles the amounts it gives |
| `[[main.entries.also]]` | Items that always come with the entry, such as fire runes with a herb |
| `brimstone_key_roll = true` | Tertiary `{Brimstone rarity}` roll |
| `fossil_roll_chance = 5` / `fossil_roll_numulites = 10` | Fossil Island roll (wiki `{{FossilDropLines}}`): a fossil in 5 of 175, 5 to 14 numulites in 45 of 175 |
| `should_drop_looting_bag = true` | Wilderness check; neither an open nor a closed looting bag may be owned in inventory, bank or worn equipment |
| `should_drop_brimstone_key = true` | Konar task brimstone key check |
| `quest` / `quest_mode` | Quest gate (`during`, `completed`, `not_completed`) |
| `area = "area.x"` | Only while the monster stands in that area |
| `clue = "hard"` | Clue roll of a tier, in place of `obj` (`beginner` … `master`); see [Clue rolls](#clue-rolls) |

| TOML omits empty defaults (`areas = []`, false booleans, etc.). String values use double quotes. Unresolved wiki drop rates and manual notes are appended as `#` comment lines at the bottom of the file.

**Reformat** existing TOML files to the canonical layout:

```powershell
./gradlew :tools:wiki-dumping:reformatDropTables
```

---

## A minimal table (Kotlin)

Use Kotlin when the table is not simple enough for TOML, or when you are prototyping by hand.

```kotlin
@field:RegisterDropTable
@JvmField
public val goblinDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Goblin Drops",
    npcs = npcs("npc.goblin"),
    mainTable = rsPlayerWeightedTable(total = 128) {
        name("Goblin Drops")
        10 weight "obj.bones" count 1
        5 weight "obj.coins" count 5..15
        3 weight "obj.goblin_mail" count 1
    },
)
```

- `@RegisterDropTable` — picks up the table at startup (via classpath scan).
- `npcs(...)` — which NPC types use this table.
- `total = 128` — main pool size; all **weights** in that table should add up to this number.
- `10 weight "obj.bones" count 1` — item `"obj.bones"`, quantity 1, weight 10 out of 128.

---

## Table sections

| Section | Builder | When it runs |
|---------|---------|--------------|
| Guaranteed | `rsPlayerGuaranteedTable { }` | Every kill, before anything else |
| Pre-roll | `rsPlayerPrerollTable { }` | Before main, in order; a hit replaces the main drop (boss uniques, etc.) |
| Main | `rsPlayerWeightedTable { }` | Primary loot — one weighted outcome |
| Tertiary | `rsPlayerTertiaryTable { }` | Rare extra rolls (clues, pets, keys) |

You only include the sections you need. Most monsters use **main** + **tertiaries**.

---

## DSL syntax cheat sheet

Read each line **left to right** — rate/weight first, then item, then count, then optional modifiers.

### Main table (weighted)

```kotlin
7 weight "obj.chaosrune" count 60..120          // range, no modifier
8 weight "obj.adamant_javelin_head" count 40..50 condition { player -> ... }
1 weight "obj.dragon_slice" count 1 transformObj { player -> null }
6 weight SharedDropTables.gem                     // nested shared table
29 weight nothing()                               // empty roll (pool filler)
```

### Guaranteed

```kotlin
guaranteed = rsPlayerGuaranteedTable {
    "obj.dragonhide_green" count 2
    "obj.konar_key" count 1 killCondition { player, npc, areaChecker ->
        player.shouldDropBrimstoneKey(npc, areaChecker)
    }
}
```

### Tertiary / pre-roll (rate-first)

Kotlin needs the `weight` keyword between the rate and the item string:

```kotlin
1 outOf 5000 weight "obj.dragon_slice" count 1
1 outOf 128 chance clue(ClueTier.Medium)
```

Pre-roll uses the same item syntax but the builder is `rsPlayerPrerollTable` (internally uses `rolls` instead of `chance`).

### Separate rolls (main table)

A **separate** roll is its own `numerator outOf denominator` check, independent of the main weight pick.

**Single item with a condition** — put the rate *before* `separate`:

```kotlin
15 outOf 472 separate "obj.unidentified_kwuarm" count 1 condition { player ->
    // Drops Need Manual: Only dropped by ancient zygomites in the Stalker Den.
    true
}
```

**Multiple items sharing one separate rate** — nested weighted table:

```kotlin
12 outOf 472 separate rsPlayerWeightedTable {
    12 weight "obj.unidentified_dwarf_weed" count 1
    12 weight "obj.unidentified_cadantine" count 1
}
```

**Simple separate (no condition)** — obj-first still works:

```kotlin
"obj.unidentified_lantadyme" count 1 separate 9 outOf 472
```

Do **not** write `"obj" count 1 condition { ... } separate 15 outOf 472` — that does not compile. Use the rate-first form when you need `condition`, `transformObj`, or `killCondition`.

---

## Count formatting

| Situation | Example |
|-----------|---------|
| Fixed amount | `count 1` |
| Range | `count 5..15` or `count 60..120` |
| Range + modifier after it | `count (40..50) condition { ... }` |

Parentheses around a range are only needed when a modifier (`condition`, `transformObj`, `killCondition`) follows on the same chain.

---

## Conditions and modifiers

These attach **after** `count` on the item chain.

### `condition { player -> ... }`

Player-only check. Return `true` to allow the drop. While it returns `false` the entry is left out of
the roll, so on a weighted table the other entries share its weight: two entries with opposite
conditions take one slot between them. Add a `nothing()` entry if the slot should stay empty instead.

```kotlin
"obj.looting_bag" count 1 condition { player -> player.shouldDropLootingBag() }
```

Use for: wilderness-only drops, quest state, ring of wealth behaviour, wiki notes the parser could not turn into real code.

### `killCondition { player, npc, areaChecker -> ... }`

Kill-context check (needs NPC + area). Used for **brimstone keys** and similar.

```kotlin
"obj.konar_key" count 1 killCondition { player, npc, areaChecker ->
    player.shouldDropBrimstoneKey(npc, areaChecker)
}
```

The DSL wraps `dropRollable(...)` for you — you do not write that by hand.

### `transformObj { player -> ... }`

Return the **obj key string** to drop, or `null` to use the default item.

### Clue rolls

A table never names a clue scroll obj. It names a tier, and the treasure trails module decides what
the player gets: a random clue of that tier, a scroll box once X Marks the Spot is done, or nothing
(with the "sneaking suspicion" message) when the player is at their limit for the tier.

In **TOML**, use `clue = "<tier>"` in place of `obj` and `count`.

In **Kotlin**, use `clue(ClueTier.<Tier>)`, with an optional condition:

```kotlin
1 outOf 121 chance clue(ClueTier.Easy)
1 outOf 60 chance clue(ClueTier.Hard) { player -> !player.hasWildernessClueBoost() }
1 outOf 75 separate clue(ClueTier.Elite)
```

Clue rolls in a tertiary table pick up `DropRateBoosts.clueScrollBoostPercent` automatically. It is
the Mortimer clue modifier plus `varp.clue_drop_rate_percent` (permanent, per player): a value of
`P` multiplies the clue rate by `1 + P / 100`, so 100 doubles it and 2000 is 21x.
The clue and casket a monster gives up as the target of a kill step come from the trails module,
not from its drop table.

### Manual conditions (`// Drops Need Manual`)

Wiki codegen often leaves a placeholder when it cannot parse the wiki rule:

```kotlin
condition { player ->
    // Drops Need Manual: Only dropped in the Stalker Den.
    true
}
```

Replace `true` with real logic when you implement the check.

---

## Special helpers

| Helper | Purpose |
|--------|---------|
| `nothing()` | Empty roll, always in the pool. Use it for a monster's own "nothing" rows |
| `ringNothing()` | Empty roll that leaves the pool while a ring of wealth is worn: rare and gem drop tables, TzHaar gems |
| `onBuilder { brimstoneKeyRoll() }` | Tertiary brimstone key roll from combat level (wiki `{{Brimstone rarity}}`) |
| `onBuilder { brimstoneKeyRoll(konarTaskBonus = true) }` | Same, with Konar task bonus |
| `onBuilder { fossilRoll(chance = 3, numulites = 10) }` | Fossil Island roll for a fossil or numulites (wiki `{{FossilDropLines}}`) |
| `SharedDropTables.gem` / `.herb` / `.seed` / etc. | Standard OSRS subtables in `tables/shared/` |

Brimstone keys on **guaranteed** tables use `killCondition` (see above). Tertiary `{Brimstone rarity}` lines use `brimstoneKeyRoll()` instead.

---

## Boosted drops (drop-rate modifiers)

A roll marked **boosted** has its rate multiplied by the server-wide and per-player modifiers;
unmarked rolls are never touched. The effective rate is `1 / floor(denominator / multiplier)`
(1/512 at 2x → 1/256, at 5x → 1/102), matching the OSRS wiki's Demonic Pacts League table.
Guaranteed drops are never boosted.

| Roll type | What the flag applies to |
|-----------|--------------------------|
| Separate roll, pre-roll, tertiary | the whole `N outOf M` roll |
| Main-table weighted entry | that entry — its share of the pool becomes `1 / floor(total / (weight × multiplier))` and the other entries share the remainder proportionally |

**TOML:** `boosted = true` on a `[[main.entries]]`, `[[main.separate_rolls]]`, `[[pre_roll]]`,
`[[pre_roll_separate_rolls]]` or `[[tertiary]]` block.

**Kotlin:** wrap the lines in a `boosted { }` scope (inside `rsPlayerWeightedTable`,
`rsPlayerPrerollTable` or `rsPlayerTertiaryTable`):

```kotlin
boosted {
    1 outOf 512 separate "obj.abyssal_whip" count 1
}
boosted {
    1 weight "obj.dragon_boots" count 1
}
```

**Do not hand-maintain the flag on wiki-dumped tables.** The dumper overwrites those files, so it
derives the flag from `tools/wiki-dumping/src/main/resources/boosted-drops.toml`. Each rule lists
`objs`, optionally narrowed by `npcs` (globs) and `rolls` (`main`, `separate`, `pre_roll`,
`tertiary`); a roll is boosted when any of its objs match. Add rules there, then re-dump.

**Multipliers** multiply together:

- Server-wide: `gameplay.drop-rates.multiplier` in `game.yml` (default `1.0`, must be positive).
- Per player: permanent `varp.drop_rate_multiplier` in percent (`200` = 2x; `0` = unset = 1x).
  For testing, `::varp drop_rate_multiplier 500`. Rebuild the cache (`buildCache`) after pulling
  the varp definition.

The clue-scroll boost from Mortimer's slayer modifier is separate and only applies to clue
tertiaries; on a boosted clue tertiary it multiplies with the modifiers above.

---

## Shared subtables

Reusable tables in `content/drops/.../tables/shared/` — herb table, gem table, rare drop table, etc.

Reference them by weight in a main table:

```kotlin
6 weight SharedDropTables.gem
22 weight SharedDropTables.herb
```

Herb rolls with multiple sizes (1× / 2× / 3× herb) are inlined by the wiki dumper as nested `rsWeightedTable` blocks.

The gem table's mega-rare slot requires Legends' Quest completion under the configured quest-requirements policy. Otherwise it gives the same location-dependent talisman as the table's ordinary talisman slot. Both slots use the player's position: chaos inside x 1920–3903, z 9474–11263 (inclusive), nature everywhere else, including underground areas outside that region. Direct rare-table access to the mega-rare table is not quest-gated.

The talisman region is packed into the server cache. Rebuild it with `./gradlew buildCache` after changing map-area data or its encoding. Map-area zone counts use a short to support all 256 zones across four planes.

---

## When to use `DropRollItem(...)` / `dropRollable(...)`

Prefer the readable item-chain syntax above. Fall back to the verbose form only when needed:

- **Bonus drops** — one roll gives multiple items (e.g. both fossil types).
- **Complex nested conditions** the chain cannot express.

Example (bonus drops — from Ancient Zygomite):

```kotlin
18 weight dropRollable(DropRollItem("obj.fossil_pyrophosphite", 1, condition = { player ->
    true
}, bonusDrops = listOf(
    DropRollItem("obj.fossil_calcite", 1),
)))
```

---

## Adding a new table manually

**Simple table:** add `content/drops/src/main/resources/drops/tables/monsters/my_npc.toml` using the format above. No `@RegisterDropTable` needed.

**Complex table:**

1. Create `content/drops/.../tables/monsters/MyNpcDropTable.kt`.
2. Define a public `val` with `@field:RegisterDropTable` and `@JvmField`.
3. Set `tableIdentifier`, `npcs(...)`, and at least `mainTable`.
4. Build `:content:drops` to verify it compiles.

TOML and Kotlin tables are discovered automatically — no manual registry entry. Do not register the same NPC in both.

---

## Generating tables from the OSRS Wiki

The wiki dumper parses drop tables and writes **TOML for simple tables** and **Kotlin for everything else**.

**Single monster:**

```powershell
./gradlew :tools:wiki-dumping:dumpNpcDrops --args="Black Knight --quiet"
```

**All monsters** (slow; overwrites generated files):

```powershell
./gradlew :tools:wiki-dumping:dumpNpcDrops --args="--all-monsters --quiet --root=d:\OpenRune\OpenRune-Server --wiki-dump=D:\OpenRune\OpenRune-FileStore-Server\dumps\wiki"
```

Use `--wiki-dump=...` for offline mode when you have a local wiki XML dump.

| Output | Path |
|--------|------|
| Simple tables (TOML) | `content/drops/src/main/resources/drops/tables/monsters/` |
| Complex tables (Kotlin) | `content/drops/src/main/kotlin/org/rsmod/content/drops/tables/monsters/` |

When a monster’s tables are all simple, the dumper removes the old Kotlin file if one existed. Pass `--no-toml` to generate Kotlin only (legacy behaviour).

After dumping:

1. Build `:content:drops`.
2. For remaining Kotlin files, search for `Drops Need Manual` — those need human logic.
3. Fix any unmapped items listed in file comments.

---

## Common pitfalls

| Problem | Fix |
|---------|-----|
| Main weights do not sum to `total` | Adjust weights or `nothing()` padding; check wiki pool size |
| `condition` after obj-first separate | Use `N outOf M separate "obj" count X condition { }` |
| `1 outOf 5000 "obj" count 1` will not parse | Add `weight`: `1 outOf 5000 weight "obj" count 1` |
| Dropping a clue | TOML: `clue = "hard"`. Kotlin: `clue(ClueTier.Hard)`. Never a clue obj |
| Brimstone key on guaranteed | Use `killCondition`, not plain `condition` |

---
