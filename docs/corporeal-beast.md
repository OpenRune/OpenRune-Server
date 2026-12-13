# Corporeal Beast — implementation plan

Target: reproduce the OSRS Corporeal Beast encounter 1:1 (behaviour, timings, effects, loot,
access, audio) in OpenRune, using the boss DSL and existing systems instead of new frameworks.

Sources:

- OSRS wiki: [Corporeal Beast](https://oldschool.runescape.wiki/w/Corporeal_Beast),
  [Strategies](https://oldschool.runescape.wiki/w/Corporeal_Beast/Strategies),
  [Corporeal Beast's Lair](https://oldschool.runescape.wiki/w/Corporeal_Beast%27s_Lair),
  [Dark energy core](https://oldschool.runescape.wiki/w/Dark_energy_core).
- Packet logs: `C:\Public\rsprox logs\Corporeal Beast\` (rev 234/235, three sessions).
- Repo cache data: `.data/raw-cache/server/npcs.toml`, `.data/raw-cache/map/npcs`,
  `.data/raw-cache/map/area`, `.data/gamevals*`.
- Decompiled cache configs: `osrs-dumps/dump.npc` (npc 319, 320).

## What already exists

| Area | State |
| --- | --- |
| NPC type `npc.corp_beast` (319) | Complete: size 5, hp 2000, atk/str 320, def 310, magic 350, ranged 150, stab/slash/crush 25/200/100, magic def 150, ranged def 230/230/100, earth weakness 10%, attack rate 4, walk/ready/death anims. `respawnRate` default 100 (wrong, OSRS 50), `wanderRange` default 5, `respawnDir` default South, `giveChase` true. |
| NPC type `npc.dark_core` (320) | Complete: size 1, hp 25, atk/str 1, def 20, magic 1, ranged 1, attack op. |
| Map spawns | `.data/raw-cache/map/npcs/corporeal_beast_lair.toml`: 2993,4254 plane 2 (public) and 2993,4382 plane 2 (ironman room), matching the wiki pins. |
| Lair map + locs | Present. `loc.corp_cave_entrance` (678, wilderness 3201,3679 plane 0, op Enter), `loc.corp_beast_entrance` (677, 2971,4254 plane 2, Go-through/Peek), `loc.corp_cave_exit` (679, 2963,4254 plane 2, Exit), `loc.corp_ironman_brazier_off/on` (41015/41016, 2969,4259), private portal locs (9368/9369/9370). Both lobby + boss room copies exist at z≈4254 and z≈4382. |
| Combat formulas | `NpcAttr.CorporealBeast` + 50% reduction for non-corpbane melee/ranged already applied; corpbane = spear/halberd/fang on stab. |
| Drops | `content/drops/.../monsters/corporeal_beast.toml` matches the 512 main table and most tertiary. Missing sigil table; gem table rolls once instead of 10×; clue is 1/190 flat. |
| Kill count | `varp.total_corp_kills` (1517) exists; generic `KillcountModule` handles the message via `param.killcount_varp`. |
| Music | `dbrow.music_shiningspirit` (429) and `dbrow.music_corporealbeast` ("Bane", 430) exist. Modern area rows live in `or-cache/.../impl/Music.kt`. |
| Overlay | `interface.corp_beast` (13) and `varbit.corp_beast_damage` (999) exist (damage counter HUD). |
| Framework | Boss DSL (`api/bosses`), boss HP bar, instances, drops DSL, ironman API, area checker, modern music areas. |

No Corp content scripts exist yet.

## Observed behaviour (packet logs + wiki)

### Spawn / idle

- Spawn tiles: 2993,4254 (public) and 2993,4382 (ironman room), plane 2.
- Idle wander observed up to ±9 tiles from the spawn pin (boss at 2984,4263 and 2989,4258 while
  idle), so `wanderRange` must be ≥ 9; plan uses 10.
- Facing when idle in the logs: north. Plan: `respawnDir = North`.
- The beast does **not** chase. It attacks from range (log: attacked from 15 tiles, never moved
  while the player fought from range). Plan: `giveChase = false`, `huntMode = 8`
  (`stalk.aggressive_ranged`, AP), `huntRange = 20`, `maxRange = 40`, `attackRange = 2`.
- Respawn: 50 ticks (30 s).

### Attacks (attack speed 4)

- Melee (`seq.corpbeast_swiping_attack`, 1683): max 33, accurate, only in melee range.
- Magic A (`seq.corpbeast_sprite_shoot_1`, 1679 + `spotanim.corp_spirit_beast_mid_proj` 315,
  endHeight 0): max 65. Protect from Magic reduces damage by 33%.
- Magic B (`seq.corpbeast_sprite_shoot_2`, 1680 + `spotanim.corp_spirit_beast_strong_proj` 316,
  endHeight 124): max 55; on a successful hit drains Magic or Prayer by 1–2 and heals the beast
  for 50% of the damage dealt.
- Magic C — AoE (`seq.corpbeast_sprite_shoot_3`, 1681 + `spotanim.corp_spirit_beast_weak_proj` 314):
  main projectile to the target's tile (max 40 direct / 30 adjacent), then 6 projectiles
  (`spotanim.corp_spirit_beast_mid_proj`) to random tiles in the 7×7 around the impact, each
  `spotanim.corp_magic_splash` (1836) on landing and 3×3 damage (max 30 direct / 20 adjacent).
  Moving ≥5 tiles from the original tile dodges it.
- Stomp: separate 7-tick (4.2 s) check for players under the 5×5 footprint. Deals 30–51,
  typeless, cannot be prayed against. `seq.corpbeast_stomp_attack` (1682) or
  `seq.corp_double_stomp` (1686) + `spotanim.corp_ground_stomp` (318); message
  "You get trampled under the Beast's massive legs."
- Selector: in melee range melee 40%, each magic 20%; out of range melee unavailable, each magic
  33%. Implement as one weighted selector (40/20/20/20) with `requires = WithinMeleeRange` on
  the melee entry.
- Sound: projectile sounds come from the spotanim; boss hit sound `synth.sum2_spirit_beast_hit`
  (3893); core launch `synth.sum2_dark_core_launch` (3901) as a sound area of radius 4.

Projectile configs derived from the log (`endTime = delay + lengthAdjustment + stepMultiplier *
distance`, client cycles):

| Use | spotanim | start/end height | delay | angle | progress | stepMult | lengthAdj |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Magic A, C main | mid / weak | 190 / 0 or 124 | 21 | 10 | 127 | 10 | 0 |
| Magic B | strong | 190 / 124 | 21 | 10 | 127 | 10 | 0 |
| Magic C splash | mid | 0 / 0 | 10 | 30 | 0 | 10 | 11 |
| Core launch | dark_core_jump | 190 / 0 | 0 | 5 | 127 | 10 | 55 |
| Core jump | dark_core_jump | 100 / 0 | 30 | 15 | 0 | 10 | 55 |

### Dark energy core

- 1/8 chance to spawn when the beast is hit for ≥32 damage; also from its attacks while below
  1000 hp. Spawning resets the beast's attack timer to 4 ticks.
- Jumps toward players (`spotanim.dark_core_jump`), preferring the northernmost, then easternmost
  player. When adjacent (3×3), drains 5–13 HP every 2 ticks, heals the beast by the damage dealt,
  and spams "The dark core creature steals some life from you for its master."
- 25 HP, no walk anim, drops ashes (592). If it dies without ashes (killed mid-air) it does not
  respawn for the rest of the fight. If the beast dies it disappears.
- Poison weakens it (slow attacks while a player remains adjacent).

### Sustain / reset

- No players in the cave: heal 75 HP every 7 ticks, then +10 cumulatively per subsequent 7-tick
  interval; full heal 3 minutes after last attacked.
- 8+ players in the room: additional 5 HP per player every 7 ticks.
- Drained combat stats regenerate 1 level every 20 ticks.
- Same 7-tick schedule drives the stomp check.

### Access

- Cave entrance (wilderness): op Enter. In combat → "You cannot enter the cave whilst in combat."
  Otherwise crawl anim, teleport into the lobby (2964,4254 plane 2 normal; 2964,4382 ironman).
  Ironmen with combat level ≥90 use the ironman copy; everyone else the public one.
- Lobby: exit loc returns to the wilderness (3206,3681/3682 plane 0). Passage op Peek: empty →
  "You look inside the passage and see no adventurers inside the cave."; occupied → corresponding
  text (to confirm in-game). Passage op Go-through → teleport to 2974,4257 plane 2, light the
  brazier, open the damage-counter HUD, play Bane.
- Brazier `corp_ironman_brazier_on` while at least one player is in the boss room, off when empty.
- Pets cannot enter: "Your follower hides in fear and refuses to enter the cave." Dropping a pet
  inside: "Your follower hides in fear and won't come out."
- Private instance: portal in the lobby, 200,000 coins, chat-channel group, ironmen excluded.
- Music: lobby → Shining Spirit, boss room → Bane, via modern music areas.

### Loot

- Attack cadence is 4 ticks; the wiki notes it can occasionally attack 3 ticks after its last.
  Verify in the logs after the core/implementation and add an `attackDelay = 3` variant only if
  confirmed.
- Only the top damage contributor gets loot and kill credit. Ironmen are not awarded loot if the
  beast attacked another player during the kill.
- Add sigil pre-roll: 1/585 → 1/7 Elysian, 3/7 Spectral, 3/7 Arcane.
- Gem table rolled 10× on the 12/512 entry; clue 1/200 (1/190 with elite CAs).

## Implementation

### 1. Cache / data (no scripts)

`.data/raw-cache/server/npcs.toml` — extend the `npc.corp_beast` entry:

```toml
huntMode = 8
huntRange = 20
maxRange = 40
attackRange = 2
wanderRange = 10
respawnDir = "North"
respawnRate = 50
giveChase = false
[npc.params]
"param.killcount_varp" = "varp.total_corp_kills"
"param.boss_hp_bar_mode" = 1
"param.death_anim" = "seq.corpbeast_death"
```

(keep the existing elemental weakness params)

`.data/raw-cache/map/area/corporeal_beast_lair.toml` — two areas (both plane 2, both map copies):

- `area.corporeal_beast_lobby`: x 2955..2973 / z 4236..4274 and x 2955..2973 / z 4364..4402.
- `area.corporeal_beast_lair`: x 2974..3002 / z 4236..4274 and x 2974..3002 / z 4364..4402.

`content/bosses/corporeal-beast/src/main/resources/gamevals.toml`:

```toml
[gamevals.area]
corporeal_beast_lobby = 32456
corporeal_beast_lair = 32457

[gamevals.dbrow]
music_modern_corporeal_beast_lobby = 59047
music_modern_corporeal_beast_lair = 59048
```

`or-cache/src/main/kotlin/dev/openrune/impl/Music.kt` — two `music_modern` rows with
`auto_script = true`, lobby → `dbrow.music_shiningspirit`, boss room → `dbrow.music_corporealbeast`.

`content/drops/.../corporeal_beast.toml` — add the sigil pre-roll and the 10× gem roll; drop the
elite clue denominator to 200 (or leave to the clue hook if it already handles CA).

### 2. Content module `content/bosses/corporeal-beast`

- `CorporealBeast.kt` — `BossPluginScript`, `boss("npc.corp_beast")`:
  - `stats(attackRate = 4)`.
  - abilities `melee`, `magic_a`, `magic_b`, `magic_c` with the animations, projectiles, damage
    ranges and `penetration(33)` on magic.
  - `magic_b` uses `lifesteal(50)` + a stat-drain external (1–2 magic/prayer, with the
    "slightly drained" messages).
  - `magic_c` uses an external for the 6 splash projectiles + 3×3 damage.
  - weighted selector 40/20/20/20, melee gated by `WithinMeleeRange`.
  - `onLethal` → remove core, close HUD, reset state.
  - incoming hit hook for core spawn rolls and HUD damage tracking.
- `CorpRoom.kt` — room bounds, occupancy, brazier, heal/reset schedule (7-tick loop), stat regen
  (20-tick loop), stomp check (7-tick loop), core spawn rules, 3-minute full heal.
- `DarkCore.kt` — owned NPC spawn, jump loop, drain (2 ticks), heal beast, death/ashes handling,
  permanent removal when killed mid-air, despawn when the beast dies.
- `CorpLair.kt` — entrance/exit/peek/passage ops, ironman routing, pet block, brazier, HUD
  open/close, damage-counter varbit, instance portal.
- `CorpInstance.kt` (phase 2) — instance settings row + `InstanceScript` for the private portal.
- `CorpDebug.kt` — `::corp` debug commands (spawn/reset/core/room/damage/hud).

### 3. Tests

- Attack selector weights (melee in/out of range).
- Magic B drain/heal maths (penetration, lifesteal rounding).
- AoE splash tile selection + adjacency damage.
- Room heal curve (75, 85, 95…), 8-player bonus, 3-minute full heal.
- Core spawn conditions (hit ≥32, <1000 hp attack, 1/8) and permanent-removal state.
- Drop table: exactly one main roll per kill, independent sigil pre-roll, 10 gem rolls.

### 4. Verification

- `gradlew :or-cache:checkGamevals` for every new symbol.
- Unit tests above.
- In-game with the developer-tools MCP:
  - cave entry/exit, peek messages, brazier, music (Shining Spirit → Bane).
  - attack cycle: screenshot/log animations and projectiles, verify 4-tick cadence.
  - stomp while standing under the beast (30–51, message).
  - core spawn (debug force), jump, drain, heal, kill with/without ashes.
  - leave the room and confirm the heal curve with the HUD.
  - drops: force a sigil roll via a debug command; confirm kill count message.
  - journal: confirm the damage counter HUD opens/updates/closes.

## Decisions

1. Spawn/wander/facing: use the wiki spawn pin (2993,4254), `wanderRange = 10`,
   `respawnDir = North`, `giveChase = false`, `huntMode = 8`.
2. Scope: public lair + ironman room in this task; private instance + portal as a follow-up
   unless requested otherwise.
3. Damage-counter HUD (`interface.corp_beast` + `varbit.corp_beast_damage`) included.
4. Keep the existing TOML drop table, extend it (sigils, 10× gems) rather than rewriting in Kotlin.
