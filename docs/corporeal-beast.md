# Corporeal Beast - implementation plan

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
| Lair map + locs | Present. `loc.corp_cave_entrance` (678, wilderness 3201,3679 plane 0, op Enter), `loc.corp_beast_entrance` (677, 2971,4254 plane 2, Go-through/Peek), `loc.corp_cave_exit` (679, 2963,4254 plane 2, Exit), `loc.corp_ironman_brazier_off/on` (41015/41016, 2969,4259), private portal locs (9368/9369/9370). Both lobby + boss room copies exist at z~4254 and z~4382. |
| Combat formulas | `NpcAttr.CorporealBeast` + 50% reduction for non-corpbane melee/ranged already applied; corpbane = spear/halberd/fang on stab. |
| Drops | `content/drops/.../monsters/corporeal_beast.toml` matches the 512 main table and most tertiary. Missing sigil table; gem table rolls once instead of 10x; clue is 1/190 flat. |
| Kill count | `varp.total_corp_kills` (1517) exists; generic `KillcountModule` handles the message via `param.killcount_varp`. |
| Music | `dbrow.music_shiningspirit` (429) and `dbrow.music_corporealbeast` ("Bane", 430) exist. Modern area rows live in `or-cache/.../impl/Music.kt`. |
| Overlay | `interface.corp_beast` (13) and `varbit.corp_beast_damage` (999) exist (damage counter HUD). |
| Framework | Boss DSL (`api/bosses`), boss HP bar, instances, drops DSL, ironman API, area checker, modern music areas. |

No Corp content scripts existed before this branch.

## Observed behaviour (packet logs + wiki)

### Spawn / idle

- Spawn tiles: 2993,4254 (public) and 2993,4382 (ironman room), plane 2.
- Idle wander observed up to 19 tiles west of the spawn pin (`2974,4254` from `2993,4254` in log
  3365), so `wanderRange` is 20.
- Facing when idle in the logs: north. Plan: `respawnDir = North`.
- The beast is **aggressive** (wiki infobox: Aggressive Yes). In every logged session it opened
  with a magic attack before the player's first attack (log 3359 tick 19 vs player first op at
  tick 29; log 3365 tick 14 vs tick 15). The maximum observed attack distance in the logs is a
  15-tile bounds gap (log 3359, Corp at 2989,4258 to player at 2974,4255). In OpenRune the cache
  `attackRange` is also the AP/attack reach, so it must be 15, not melee-sized: with 2 the beast
  could only start attacking within 2 tiles and had to walk at the target first. It does not chase
  a player who stays within that reach. Plan: `giveChase = false`, `huntMode = 8`
  (`stalk.aggressive_ranged`, AP), `huntRange = 20`, `maxRange = 40`, `attackRange = 15`.
- Respawn: 50 ticks (30 s).

### Random movement

Idle wander follows the OSRS/Engine-TS model: a 1/8 roll per tick while in the default wandering
state, a destination uniformly inside the Chebyshev square around spawn (including range 0 =
spawn), naive validated stepping that pauses on a blocked tile without clearing the route, and no
new route when the rolled destination is the current tile (preserves any residual route).
`MoveRestrict.NOMOVE` skips the roll, and an NPC that has not moved for 500 ticks teleports back to
spawn only when it is off spawn (the counter resets on spawn).

Corp combat movement in logs 3359/3365:

- 87/881 and 139/1523 attacks (~9.1-9.9%) cause a one-tick target/facing drop (`face_pathingentity
  entity=null`), normal on the tick after an attack (`attack+1`); the player is faced again on the
  following tick and the 4-tick attack cadence is unchanged. Plan/implementation uses the measured
  1/10 chance.
- All 59 combat moves in the two sessions occur on an `attack+1` target-drop tick. About 25% of
  target-drop ticks move; at spawn without a route ~28/186 (~15%, matching a fresh 1/8 wander roll)
  move, while off spawn most drops continue an existing residual wander destination for one tile
  (e.g. log 3365 ticks 8298/8302/8314/8326 stepping south-west). A target-drop tick that does not
  move still clears facing for that tick.
- The residual route destination survives in-range combat/re-engagement; it is not cleared by each
  in-range AP turn and only advances one tile on a target-drop tick. Under-target cardinal
  `stepAwayFromTarget` movement is separate and unchanged.
- The 11-step walls/cardinal runs without attacks in log 3365 (`1676..1684`, `9700..9704`, etc.) are
  idle wander/residual routes or under-target steps, not chase; `giveChase = false` stays.

### Attacks (attack speed 4)

- Melee (`seq.corpbeast_swiping_attack`, 1683): max 33, crush, only in melee range.
- Magic A (`seq.corpbeast_sprite_shoot_1`, 1679 + `spotanim.corp_spirit_beast_mid_proj` 315,
  endHeight 0): max 65. Protect from Magic blocks 1/3 of the damage.
- Magic B (`seq.corpbeast_sprite_shoot_2`, 1680 + `spotanim.corp_spirit_beast_strong_proj` 316,
  endHeight 124): max 55; on a successful hit drains Magic or Prayer by 1-2 and heals the beast
  for 50% of the damage dealt.
- Magic C - AoE (`seq.corpbeast_sprite_shoot_3`, 1681 + `spotanim.corp_spirit_beast_weak_proj` 314):
  main projectile to the target's tile (max 40 direct / 30 adjacent), then 6 projectiles
  (`spotanim.corp_spirit_beast_mid_proj`) to random tiles in the 7x7 around the impact, each
  `spotanim.corp_magic_splash` (1836) on landing and 3x3 damage (max 30 direct / 20 adjacent).
  Moving >=5 tiles from the original tile dodges it.
- Stomp: separate 7-tick (4.2 s) check for players under the 5x5 footprint. Deals 30-51,
  typeless, cannot be prayed against. `seq.corpbeast_stomp_attack` (1682) or
  `seq.corp_double_stomp` (1686) + `spotanim.corp_ground_stomp` (318); message
  "You get trampled under the Beast's massive legs."
- Selector: in melee range melee 40%, each magic 20%; out of range melee unavailable, each magic
  33%. Implemented as one weighted selector (40/20/20/20) with `requires = WithinMeleeRange` on
  the melee entry. Attack cadence is a fixed 4 ticks: the handful of 3-tick gaps in the logs
  (~1.8%) are surrounded by normal 4-tick attacks and match packet batching jitter, not a separate
  mechanic.
- Sound: projectile sounds come from the spotanim; boss hit sound `synth.sum2_spirit_beast_hit`
  (3893) via `param.defend_sound`; core launch `synth.sum2_dark_core_launch` (3901) as a sound
  area of radius 4.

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

- 1/8 chance to spawn when the beast is hit for >=32 damage; also from its attacks while below
  1000 hp. Spawning resets the beast's attack timer to 4 ticks.
- Jumps toward players (`spotanim.dark_core_jump`), preferring the northernmost, then easternmost
  player. When adjacent (3x3), drains 5-13 HP every 2 ticks, heals the beast by the damage dealt,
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

- Cave entrance (wilderness): op Enter. In combat -> "You cannot enter the cave whilst in combat."
  Otherwise teleport into the lobby (2964,4254 plane 2 normal; 2964,4382 ironman).
  Ironmen with combat level >=90 use the ironman copy; everyone else the public one.
- Lobby: exit loc returns to the wilderness (3206,3681 plane 0). Passage op Peek: empty ->
  "You look inside the passage and see no adventurers inside the cave."; occupied -> corresponding
  text (to confirm in-game). Passage op Go-through -> teleport to 2974,4257 plane 2, light the
  brazier, open the damage-counter HUD, play Bane.
- Brazier `corp_ironman_brazier_on` while at least one player is in the boss room, off when empty.
- Pets cannot enter: "Your follower hides in fear and refuses to enter the cave." Dropping a pet
  inside: "Your follower hides in fear and won't come out."
- Private instance: portal in the lobby, 200,000 coins, chat-channel group, ironmen excluded from
  group instances but able to create their own private instance (full 200,000 coins, not shared).
- Music: lobby -> Shining Spirit, boss room -> Bane, via modern music areas.
- Only the top damage contributor gets loot and kill credit. Ironmen are not awarded loot if the
  beast attacked another player during the kill.
- Sigil pre-roll: 1/585 -> 1/7 Elysian, 3/7 Spectral, 3/7 Arcane.
- Gem table rolled 10x on the 12/512 entry; clue 1/200 (1/190 with elite CAs).

## Implementation

### 1. Cache / data (no scripts)

`.data/raw-cache/server/npcs.toml` - extended the `npc.corp_beast` entry:

```toml
huntMode = 8
huntRange = 20
maxRange = 40
attackRange = 15
wanderRange = 20
respawnDir = "North"
respawnRate = 50
giveChase = false
[npc.params]
"param.killcount_varp" = "varp.total_corp_kills"
"param.dropped_remains" = -1
"param.death_anim" = "seq.corpbeast_death"
"param.defend_anim" = "seq.corpbeast_defend"
"param.defend_sound" = "synth.sum2_spirit_beast_hit"
"param.death_sound" = "synth.sum2_spirit_beast_death"
```

(existing elemental weakness params kept)

`.data/raw-cache/map/area/corporeal_beast_lair.toml` - two areas (plane 2, both map copies):

- `area.corporeal_beast_lobby`: x 2960..2973 / z 4240..4271 and x 2960..2973 / z 4368..4399.
- `area.corporeal_beast_lair`: x 2974..2999 / z 4240..4271 and x 2974..2999 / z 4368..4399.

`content/bosses/corporeal-beast/src/main/resources/gamevals.toml`:

```toml
[gamevals.area]
corporeal_beast_lobby = 32456
corporeal_beast_lair = 32457

[gamevals.dbrow]
music_modern_corporeal_beast_lobby = 59047
music_modern_corporeal_beast_lair = 59048
```

`or-cache/src/main/kotlin/dev/openrune/impl/Music.kt` - two `music_modern` rows with
`auto_script = true`, lobby -> `dbrow.music_shiningspirit`, boss room -> `dbrow.music_corporealbeast`.

`content/drops/.../corporeal_beast.toml` - sigil pre-roll; gem entry replaced by a 12-weight
nothing entry backed by a separate 12/512 extra-drop hook that rolls the gem table 10x; elite clue
1/200.

### 2. Content module `content/bosses/corporeal-beast`

- `Corp.kt` - shared symbols, projectile configs, room bounds.
- `CorporealBeast.kt` - boss DSL spec and runtime handlers.
- `CorpRoomController.kt` - heal/stomp/stat-regen loops and occupancy.
- `DarkCore.kt` - core launch, jumps, drain, death.
- `CorpDamageHud.kt` - `interface.corp_beast` open/close and `varbit.corp_beast_damage`.
- `CorpLair.kt` - entrance/exit/peek, ironman routing, pet block, brazier, HUD.
- `CorpDebug.kt` - `::corp` debug command.

## Implementation status

Done and committed on `feat/corporeal-beast`:

- Cache data: Corp NPC movement/facing/respawn/attack params, dropped remains disabled, defend/death
  anims and sounds, kill count varp; two lair areas (lobby + boss room, both map copies). No boss HP
  bar: OSRS Corp uses its own damage counter HUD.
- Modern music areas: lobby -> Shining Spirit, boss room -> Bane.
- Loot: sigil pre-roll (1/585, 1/7 Elysian / 3/7 Spectral / 3/7 Arcane), gem roll moved to a
  separate 12/512 extra-drop hook that rolls the gem table 10x, elite clue 1/200.
- Boss DSL spec: melee / magic / drain / AoE with the observed animations, projectiles, damage
  ranges, 67% magic prayer penetration, 50% drain lifesteal, exact splash timing.
- Room controller: empty-room heal curve keyed on the boss room (not the lobby), 8+ player heal,
  3-minute full heal, 20-tick stat regen, 7-tick stomp with the OSRS message, brazier on/off.
- Dark core: launch, jumps, 2-tick drain + heal, permanent removal when killed mid-air (no ashes,
  no respawn), despawn on boss death, tick loop survives mid-air hides.
- Access: cave in-combat block, pet refusal, ironman room routing, passage go-through/peek (both
  directions), exit, brazier on/off.
- Private instance: the lair's private portal (multi-loc `loc.corp_privateportal` driven by
  `varbit.corp_beast_insideinstance`) drives a Corp-specific instance menu in `CorpInstance`
  (extending `InstanceScript` via `onEnterObject`): 200,000 coins, 100 players, the copied lair
  region (boss spawn included), instance-aware passage/HUD/music/core, and `destroyWhenEmpty` so it
  closes when the last player leaves. Normal players get the shared Private/Friends/Code creation
  menu and Join Friend's Instance / Join by Code. Ironmen get a private-only confirmation flow
  (`Create a private ... instance?` -> `InstanceAccess.Private`, no access picker or join options),
  are charged the full 200,000 coins, and own an instance other players cannot enter; they cannot
  join another player's instance. Ironman ownership is recorded and rechecked against the owner's
  live gamemode (with leave/logout snapshots): any ironman-owned session has its access forced to
  `Private`, normal joiners receive `"You cannot enter an Ironman's instance."`, and an ironman
  trying to join another player's instance receives
  `"Ironmen cannot enter another player's instance."` as a server-side safety net. The
  chat-channel rank key is replaced by the shared Private/Friends/Code menu because the game has no
  chat-channel system.
- Damage counter: `interface.corp_beast` opened as an overlay on entering the boss room, closed on
  leaving; `varbit.corp_beast_damage` accumulates the player's hits and resets on death and respawn.
- Ironman kill credit: the first player to damage the beast or be attacked by it starts the fight;
  any other player damaging it or being attacked by it invalidates kill credit in the ironman room
  (`CorpFightCredit`). On the lethal hit, the NPC hero points and damage contributions are cleared
  so no kill count, drops or loot are awarded; `CorpIronmanLootHook` also suppresses the drop table
  as a fallback. Public rooms and private instances are unaffected.
- Aggression: cache `huntMode=8` (`stalk.aggressive_ranged`), `huntRange=20`, `attackRange=15`,
  `maxRange=40`, `wanderRange=20`, `giveChase=false`; `::corp state` reports
  `hunt=8/20 atkRange=15 maxRange=40 chase=false`. `Npc.resetMode()`/`defaultMode()` now restore
  hunt settings, so an aggressive NPC that loses its target can re-aggro instead of staying
  passive until respawn (previously `huntRange` stayed 0).
- Idle wander (API, generic): `NpcWanderModeProcessor` now matches OSRS closer - 1/8 roll on every
  wandering tick (including `wanderRange = 0`), skips queuing when the roll lands on the current
  tile so residual routes survive, skips the roll for `MoveRestrict.NoMove`, ignores `maxRange`,
  resets the idle counter after the 500-tick respawn check and only teleports when off spawn.
  `NpcInteractionProcessor`'s in-range AP trigger clears only `routeRequest` instead of aborting
  the route, preserving residual `routeDestination` across AP turns. Covered by
  `NpcWanderModeProcessorTest` and `NpcInteractionProcessorRouteTest`.
- Corp combat random movement (content module, Corp only): every Corp attack includes the
  `corp.combat_movement` external handler, which rolls `1/10` (`Corp.TARGET_DROP_DENOMINATOR`) and
  schedules a next-tick world queue callback. That callback stashes the player interaction/mode,
  clears interaction and `routeRequest`, resets entity facing, switches Corp to `NpcMode.Wander`
  and disables hunt for the tick; the next tick restores the saved interaction/mode so Corp faces
  and attacks the player again. The wander tick performs the normal 1/8 fresh-destination roll or
  continues the residual route one tile, and movement processing only happens on that target-drop
  tick anyway because in-range AP turns leave the route untouched. Other NPCs never register the
  handler and are unaffected. Covered by `CorpCombatMovementTest`.
- `::corp` debug command (lobby/room/iron/core/corekill/drain/interfere/heal/hp/state/proc),
  development worlds only.
- Unit tests for the empty/crowded heal curves, stomp footprint, room bounds, copy routing and the
  ironman fight-credit tracker.

Live verification (client via MCP):

- Cave entrance, lobby, peek message, passage both ways, exit, lobby music (Shining Spirit) and boss
  room music (Bane) all confirmed.
- Corp damage counter HUD confirmed: opens in the room, `Your damage`/`Total damage` rows, varbit
  0->16, closes on leaving. No boss HP bar is shown, matching OSRS.
- Attack cycle confirmed: melee 1683, regular magic 1679, drain 1680 + projectile 316, AoE 1681 +
  weak 314 main/315 splashes, defend 1677, drain magic/prayer messages.
- Stomp confirmed: message "You get trampled under the Beast's massive legs." with animation 1682
  and ground graphic 318 on the same tick.
- Empty-room heal curve confirmed from the lobby: 500 -> 595 -> 700 -> 815 at heal stages 3/4/5
  (95/105/115), proving the lobby does not block regeneration.
- Dark core: forced spawn, jump to the player, 2-tick drain messages and boss heal confirmed.
- Core deaths: normal death drops ashes and allows a respawn; a hit landing during the jump sets
  `gone=true`, drops no ashes and removes the core for the rest of the fight. The core is hidden
  client-side with `infoProtocol` (not the repo hide, which would pause its hits) to match the
  OSRS delete/re-add during a jump.
- Private instance: create for 200,000 coins via the portal menu, entry into the mapped lair,
  `varbit.corp_beast_insideinstance=1`, HUD open, passage to the instance boss room, boss combat
  with the damage counter, kill count/drop/counter reset, 50-tick boss respawn in place, portal
  `Exit`, varbit 0, HUD close, and instance destruction after the last player leaves. Lobby and
  boss-room music are triggered manually in the instance.
- Boss HP bar suppression: with `param.boss_hp_bar_mode=-1`, the server leaves
  `varp.hpbar_hud_npc`/`hpbar_hud_hp`/`hpbar_hud_basehp`/`hpbar_hud_boss` unset while fighting; a
  relog clears the stale client bar left behind by restarting the server mid-fight.
- Stat regeneration: `::corp drain 10` lowered attack/strength/defence/magic to 310/310/300/340;
  after 20 ticks they were 311/311/301/341.
- Spawn/wander: after a kill and respawn with no players in the boss room, the boss reappeared at
  exactly `(2993,4254)`; `::corp state` reports `spawn=(2993,4254) dir=North wander=20` (raised
  from 10 after the packet logs showed a 19-tile west idle run). Earlier sampling stayed 1-9 tiles
  from spawn, within the old 10; the cache config test now asserts `wanderRange = 20` and the
  packet logs' `[add] ... spawnangle=north` matches the cache `respawnDir`.
- Aggression live check: with the player at the safe boss-room entry `(2974,4257)` and Corp at
  `(2989,4259)` (15 tiles away, `inCombat=false`, no attackers at arrival tick 3144), Corp opened
  with animation 1681 on the next tick (3145) and kept attacking every 4 ticks; the player never
  interacted and only started auto-retaliating at tick 3149. After teleporting to Lumbridge (target
  invalid), `::corp state` showed `hunt=8/20` again, and returning to the entry tile re-triggered
  the automatic attack at 15 tiles. The new cache config test asserts these NPC/hunt fields.
- 3-minute full heal: with the player inside the room and not attacking (HP held at 1501), the
  boss fully healed to 2000 about 338 ticks after `::corp heal`. The full heal now resets its own
  timer, so it does not repeatedly re-heal every 7 ticks after the reset.
- Ironman access: `::gamemode ironman` (combat 126), then the wilderness cave entrance, routed to
  the ironman lobby `(2964,4382)`; the ironman passage Go-through arrived at `(2974,4385)`;
  gamemode restored to normal afterwards.
- Ironman kill credit: with `::corp interfere` set in the ironman room, the killed beast left the
  kill count at 4 with no drops and no kill-count message. The respawned control kill then gave
  kill count 5, the message and `Pure essence` x2500, confirming normal credit still works. The
  starter/interference tracker is covered by unit tests.
- Two-client checks (corp1 via MCP port 7780, corp2 via 7781):
  - Occupied peek: corp2 in the boss room at `(2974,4257)`, corp1 peeking from the lobby at
    `(2970,4254)` returned exactly `"You look inside the passage and see some adventurers inside
    the cave."`
  - Group join: corp1 created a Friends instance (200k, region 41217), corp2 joined by owner name
    (`corp1`) and both appeared at the instance entry `(10324,94)`.
  - Ironman ejection: superseded by the Corp-specific portal rework below; normal joiners to an
    ironman-owned instance now receive `"You cannot enter an Ironman's instance."`.
  - Real two-player interference: both hit the ironman-room beast (corp1 6, corp2 18 damage) and
    corp1 killed it; both kill counts stayed 0, no drops and no kill-count messages. The respawned
    solo control then gave kill count 1, `"Your Corporeal Beast kill count is: 1."` and an
    `Adamant arrow` x750 drop.
- Public-room top-damage credit (corp9 via MCP 7780, corp8 via 7781, both combat 126 with
  auto-retaliate disabled):
  - First kill: corp9 dealt 170, corp8 dealt 70 (total 241); kill count varp 1517 moved 1 -> 2 only
    on corp9 (corp8 remained 0), and the drop (`Mystic robe top`) was visible to corp9 only.
  - Controlled second kill: corp9 dealt 90 over three hits, then teleported to the safe entry tile
    `(2974,4257)` and stopped attacking; corp8 dealt 30 with one hit, then `::corp hp 1`; corp8
    teleported to `(2988,4258)` and landed the lethal hit on the beast at `(2989,4257)`. Kill count
    varp moved 2 -> 3 only on corp9 (corp8 stayed 0), and `Runite ore` x20 dropped to corp9 only.
    This confirms top damage gets kill credit and loot even when a lower-damage player lands the
    killing blow.
- Ironman private-instance ownership (corp9 via MCP 7780, corp8 via 7781, both normal at the public
  lobby portal):
  - Ironman creation: corp9 `::gamemode ironman` (`varbit.ironman` 1777 = 1); portal op Enter showed
    only `Create a private Corporeal Beast instance?` with `Yes - pay 200.000 coins and create.` /
    `No.` (no Private/Friends/Code picker, no Join Friend's Instance/Join by Code). Confirming
    entered the instance at `(10324,94,2)` (region 41217) with
    `varbit.corp_beast_insideinstance` 2185 = 1 and coins 1,000,000 -> 800,000 (full 200,000 fee).
  - Normal joiner refused: corp8 (normal) opened the normal portal menu, chose Join Friend's
    Instance, entered `corp9`, and received `"You cannot enter an Ironman's instance."` while
    remaining in the lobby `(2966,4252,2)`.
  - Pre-existing Friends instance changed to ironman: corp9 (normal) created a Friends instance
    (coins 800,000 -> 600,000, region 41985), then ran `::gamemode ironman` while inside
    (`varbit.ironman` = 1). Corp8 joined by name `corp9` and again received
    `"You cannot enter an Ironman's instance."`, staying in the lobby, confirming the session was
    forced private after the owner's gamemode change.
  - Normal group join regression check: corp9 (normal) created a Friends instance (coins
    600,000 -> 400,000, region 42753) and corp8 joined by name `corp9`; both arrived at
    `(10708,94,2)` with `varbit.corp_beast_insideinstance` = 1.
- Kill: kill count varp/message, drop spawn (no ashes), 50-tick respawn at the exact spawn tile
  with full HP, damage counter reset all confirmed.
- Corp combat random movement (corp9 via MCP 7780, god mode on, player at the boss-room entry
  `(2974,4257)`, Corp fighting at `(2989,4245..4248)`): polling `list_npcs` over 85 s showed three
  one-tick target/interaction drops:
  - 27.22 s: `interacting` disappeared at `(2989,4245)` with no movement and returned at 27.88 s.
  - 46.64 s: `interacting` dropped and Corp moved one tile `(2989,4245)->(2989,4246)`; interaction
    and facing returned at 47.19-47.28 s.
  - 80.48 s: `interacting` dropped and Corp moved one tile `(2989,4247)->(2989,4248)` (residual
    route continued north); re-engaged at 81.12-81.20 s.
  Attack animation cadence continued through the drops; the two movement events confirm the
  attack+1 one-step rule and residual destination preservation observed in the packet logs.
- The first core test crashed the server on a synthetic `compareBy` class (development
  classloader race), now rewritten without the inline comparator. The original tick chain also
  stopped on the first early return; it now always reschedules.

Remaining / verification:

- The 8+ player heal formula/threshold is unit-tested (`crowdedHeal`: 0 below eight, 40 at eight,
  50 at ten); an eight-player live run still needs more clients. The unit tests also cover the
  empty heal curve, stomp footprint, room bounds, copy routing, fight-credit tracker, ironman
  private-instance access decisions, hunt-reset re-aggro, Corp's aggressive NPC/hunt cache fields,
  generic idle wander rules (`NpcWanderModeProcessorTest`), AP route preservation
  (`NpcInteractionProcessorRouteTest`) and Corp's one-tick target-drop/restore state machine
  (`CorpCombatMovementTest`).
- Chat-channel rank/membership and ejection on channel leave are replaced by the shared instance
  menu until a chat-channel system exists (user-approved deviation).
- All other Corporeal Beast, lair, instance and ironman-loot requirements have been live-verified.

## Decisions

1. Spawn/wander/facing: wiki spawn pin (2993,4254), `wanderRange = 20` (logs show idle wander 19
   tiles west), `respawnDir = North`, `giveChase = false`, `huntMode = 8`, `attackRange = 15`
   (matches the logged 15-tile open).
2. Random movement: generic OSRS idle wander rules go in the API (`NpcWanderModeProcessor` plus
   AP route-request preservation); Corp combat target-drop/movement is Corp-only in the boss module
   at the measured `1/10` per attack (`Corp.TARGET_DROP_DENOMINATOR`). Under-target `stepAway` is
   untouched.
3. Scope: public lair, ironman room and the private portal instance.
4. Corp uses its own damage-counter interface 13; the generic boss HP bar is deliberately not
   enabled (`param.boss_hp_bar_mode` removed, matching the packet logs).
5. Existing TOML drop table extended (sigils, 10x gems) rather than rewritten in Kotlin.
6. Private instance: the game has no chat-channel system (no join/rank/membership state or
   packets), so the portal uses the shared Private / Friends-by-owner-name / 4-char-code instance
   menu instead of the OSRS chat-channel key. Fee, ironman ownership rules (ironmen can create/rejoin
   their own private instance at the full fee, cannot share it or join another player's instance,
   and other players cannot enter an ironman-owned instance), "closes when empty" and repeated boss
   respawns are preserved; channel rank enforcement and ejection on channel leave cannot be
   represented until a chat-channel system exists.
