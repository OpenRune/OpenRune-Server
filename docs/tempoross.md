# Tempoross

Implementation notes and OSRS parity checklist for the Tempoross fishing boss
(`content/minigames/tempoross`). This document is updated as mechanics are
verified against the captures; unchecked items are still approximate or
unverified.

## Parity scope

This implementation matches OSRS for every behavior covered by the supplied
rev 227/234 captures and the live client checks. The objective is explicitly
rescoped to these accepted limits, which are **not** claims of 1:1 parity:

- Wave push/knockback is reference-derived; no untethered wave hit exists in
  the supplied logs.
- `fire_1` (north) is inferred by elimination; no north-only fire douse exists
  in the supplied logs.
- Torrent target selection and the caught-mid-load stun are taken from the
  single captured torrent.
- CA rewards are deferred to the repo-wide Combat Achievement system.
- Diary tier completion and Jarr rewards are deferred; the desert-robes task
  bit and elite-diary gate bypass are implemented.
- Reward-pool weights remain the wiki estimates.

## Sources

- Wiki: [Tempoross](https://oldschool.runescape.wiki/w/Tempoross),
  [Strategies](https://oldschool.runescape.wiki/w/Tempoross/Strategies),
  [Tempoross Cove](https://oldschool.runescape.wiki/w/Tempoross_Cove),
  [Reward pool](https://oldschool.runescape.wiki/w/Reward_pool),
  [Ammunition crate](https://oldschool.runescape.wiki/w/Ammunition_crate).
- rsprox captures (rev 227/234) in `D:\Runescape\sniffs\Tempoross`. The cove was
  moved two chunks south in November 2025, so logged cove coordinates are
  `z - 128` relative to the current cache.
- Reference implementation in `D:\Runescape\OpenRune\Content Packed` used as a
  structural starting point only. Numbers below supersede it.

## Map and instance

- Cove source: map squares 47/44 onwards, zones (376, 352), 8x8 zones (64x64
  tiles), all levels copied.
- Arena entry `(3036, 2850)`, exit `(3153, 2839)`.
- Server-owned instance, up to 40 players, multiple rounds in parallel.

## Lobby

- Ladder `loc.tempoross_lobby_ladder` at `(3135, 2840)`; ops: Climb,
  Quick-climb, Solo-start.
- Lobby HUD `interface.tempoross_lobby_hud` (687) opens while in the Ruins of
  Unkah area, on `164:8`, and refreshes for every player holding it, not only
  those on the deck.
- Countdown starts when the first player boards: 30 s (50 ticks), displayed in
  5-second buckets. The boarding player gets `The mission will begin in the next
  30 seconds...`; Captain Dudi (`npc.tempoross_lobby_announcer`) says `To the
  boats! We'll set sail soon!` and the sea bell (`synth.sea_bell_1`) rings.
- Dudi calls the 5-second buckets from 25 s (`We'll set sail in the next N
  seconds.`); at 10 s the game message repeats.
- Leaving the deck before departure resets the HUD to `Awaiting players` and
  Dudi says `Belay that! We'll try again later.` (wiki text; not in the
  boarding capture).
- Departure: Dudi says `Let's get underway!`, then `The Spirit Anglers weigh
  anchor and sail you out to face Tempoross.`, close 687, fade script 948
  `[0, 255, 0, 0, 15]`, 7 ticks until the region rebuild. Music is midi 147,
  jingle `jingle.sailing_journey_short`, then midi 147 with fade-out speed 50,
  plus ocean wave sound 2163 with a 10-tick delay.
- Music: midi 58 `Nomad` unlocks and plays while in the lobby; midi 688
  `Tempor of the Storm` unlocks on arrival. Both go through the music row so
  now-playing text and the unlock message match the captures.
- Arrival: open `interface.tempoross_hud` (437) on `164:1`.

## Lobby NPCs

Static Ruins of Unkah spawns live in
`.data/raw-cache/map/npcs/kharid_desert_region.toml` and
`kharidian_desert.toml`. Their facing and wander data live in
`content/minigames/tempoross/pack/src/main/resources/pack/configs/tempoross_npcs.toml`.

| NPC | Spawn | Facing | Wander |
|---|---|---|---|
| Captain Pudi (`10583`) | (3153, 2840) | south | 0 |
| Captain Dudi (`10584`) | (3133, 2842) | east | 0 |
| Sailor (`10604`) | (3138, 2841) | south | 5 |
| Spirit Angler (`10605`) | (3153, 2831) | west | 0 |
| Spirit Angler man 1 (`10606`) | (3173, 2856) | south | 5 |
| Spirit Angler man 2 (`10607`) | (3171, 2831) | west | 5 |
| Spirit Angler woman 1 (`10608`) | (3174, 2846) | west | 5 |
| Spirit Angler woman 2 (`10609`) | (3176, 2831) | west | 5 |
| Ferryman Sathwood (`10610`) | (3271, 3144) | east | 0 |
| Ferryman Nathwood (`10611`) | (3149, 2843) | south | 0 |
| Retired sailor (`10612`) | (3160, 2850) | east | 1 |
| Gita Prymes (`10613`) | (3169, 2838) | north | 0 |
| Taiman (`10614`) | (3161, 2839) | north | 5 |
| Koanee (`10615`) | (3167, 2852) | west | 5 |
| Timallus (`10616`) | (3162, 2843) | west | 5 |
| Lauretta (`10617`) | (3155, 2819) | south | 0 |
| Ishmael (`10618`) | (3159, 2847) | west | 3 |
| Shantay Guard (`10634`) | (3165, 2818), (3193, 2841) | north | 0 |

Facing is the `spawnangle` from the first `[add]` in the packet captures; wander
is the maximum displacement from the cache spawn across the captures. For
wanderers the spawn facing is the most common captured angle, and they turn as
they walk. The arena's static NPCs are not in the source map, so they remain in
the instance spawner; their type data (zero wander and the per-side facing) is
in the same pack file.

## Arena spawns

Encounter NPCs do not wander. Facing from the captures:

| NPC | Tile | Facing |
|---|---|---|
| `npc.tempoross_boss_unengaged` | (3043, 2845) | south |
| fishing spot north (`10565`) | (3037, 2868), (3051, 2866) | south |
| fishing spot south (`10568`) | (3036, 2835), (3048, 2829) | south |
| double spot (`10569`) | spawns at a free spot tile | south |
| spirit pools (inactive `10570`) | (3046, 2843), (3046, 2853) | south |
| ammunition crates 1-4 | (3038, 2850), (3038, 2848), (3056, 2850), (3056, 2848) | south |
| cannoneers 1-2 | (3039, 2850), (3039, 2848) | west |
| cannoneers 3-4 | (3055, 2850), (3055, 2848) | east |
| Captain Dudi (`10587`) | (3036, 2852) | east |
| First Mate Deri (`10593`) | (3043, 2869) | south |
| First Mate Peri (`10596`) | (3041, 2834) | north |
| Captain Pudi (`10585`) | (3058, 2846) | west |

Fishing spots swim between their captured tiles. North: `(3037, 2868)`,
`(3038, 2868)`, `(3048, 2873)`, `(3051, 2866)`, `(3051, 2867)`. South:
`(3036, 2835)`, `(3037, 2835)`, `(3046, 2826)`, `(3046, 2827)`, `(3048, 2829)`.
Every 64-72 ticks each spot telejumps to a free tile. The double spot (`10569`)
spawns separately every 75 ticks at a free tile and lasts 44 ticks; spawning it
plays `synth.fish_swim` (2601). A successful catch on the double spot has a 50%
chance to add a second fish.

Ambient gulls (`npc.seabird1`, 281) and island crabs
(`npc.tempoross_island_crab`, 10563) are map NPCs in OSRS and are re-spawned
inside the instance with their cache wander range. The capture contains exactly
9 crabs and 11 gulls; their initial tiles and facings are the full ambient list.

## Core loop (verified from captures)

- Fishing: 1 catch / 4 ticks on a normal world. The captures ran the Raging
  Echoes echo harpoon and catch every 2 ticks; that is a Leagues rate, not the
  normal-world rate. The wiki records 4 ticks and ~18 spirit-pool scatters per
  submerge. Special spot can grant a second fish. Spirit flakes give a 50%
  extra-fish chance and are consumed one per catch when at least two inventory
  slots are free; Rada's blessing adds 2/4/6/8% independently. Extra fish grant
  no extra experience. An open fish barrel stores raw harpoonfish automatically
  (28 capacity), and the crystal harpoon converts 1/3 of catches to
  crystallised harpoonfish while spending one charge per catch or spirit-pool
  scatter. The infernal harpoon cooks 1/3 of catches when enabled, spending one
  charge per cooked fish; `Check` shows the percentage and `Toggle` disables
  cooking. Both degrade to their inactive/empty variant at zero charges.
- Cooking: 1 / 3 ticks. Loading: 1 / 2 ticks with `human_cooking` (delay 1)
  and `synth.fishboss_load_fish` per fish. Cannon: 1 shot / 2 ticks.
- Cannon shot: projectile 525 travels from the muzzle `(3040, 2851)`,
  `(3040, 2847)`, `(3054, 2851)` or `(3054, 2847)` to the boss centre, heights
  57 -> 90, endtime 100, angle 0; impact 1838 is sent alongside with delay 100
  and height 24.
- Spirit pool: 1 scatter / 4 ticks on a normal world (captures show 2 with the
  echo harpoon); essence damage 8-12 (display) per scatter and run energy +3%
  per scatter.
- Energy/essence are stored x10. Solo maxima: 2683 energy / 2492 essence.
  Per-player scaling: 2600 -> 1800 energy and 2500 -> 1700 essence (1 -> 40).
- Cannon damage: raw 100, cooked 150, crystallised 100 (internal).
- Storm intensity: +1 per tick, cap 350 (100%); resets on submerge; enrage
  +20 per tick (captured 0 -> 350 in 18 ticks).
- Vulnerable regeneration: 11 ticks of no regeneration, then
  `ceil(energyMax / 77)` per tick (35/tick solo), full in ~77 ticks. The
  spirit pools open on the same +12 tick.
- Attack cadence: a random 46-57 tick cooldown after each energy phase, with
  wave and lightning alternating. Each attack has a 25% chance to be a torrent
  instead. This replaces the old fixed storm 55/110/165/220 thresholds.
- HUD script 4074 every 2 ticks:
  `[instant, points, energy, essence, energyMax, essenceMax, storm,
  mast1, mast2, mast3, mast4, fire1, fire2, fire3, fire4]`.
  Opening the HUD sends the captured placeholder `[1, 0, 130, 100, 240, 100,
  0, 1, 1, 1, 1, 0, 0, 0, 0]`; every later update, including submerge and
  re-emerge, sends `instant = 0`.
- Boss headbars: energy `headbar.shield_100` (10) while surfaced and essence
  `headbar.health_100` (19) while vulnerable. Fill tracks the current
  energy/essence percentage, matching the captured 100 -> 94 -> 88 energy
  and 100 -> 95 -> 90 essence steps.
- Points: catch 5, cook 10, deposit raw/crystal 20, cooked 65, repair 40,
  douse 40, survive wave 10, scatter 55. Cap 32 000.
- Varbits: points `11897`, permits `11936`, tethered `11895`.
- Permits: one at 2 000 points, then one per 700 points, remainder gives a
  fractional chance at one extra.
- Win: HUD closes, `The skies clear as Tempoross retreats to the depths.`,
  ferry warning, `Subdued in m:ss`, `Points: N`, permits, kill count; return
  after 31 ticks. A new time/points best appends ` (new personal best).`;
  otherwise the line ends with `. Personal best: <value>.`. Per-fight repairs,
  douses, loaded cannons, fire/wave/torrent hits and permits are evaluated
  against the eight Tempoross Combat Achievements and merged into
  `varp.tempoross_ca_tasks`; no CA rewards are granted until the combat
  achievement system exists. The stats board's global total and fastest time
  come from a process-wide `TemporossGlobalStats` until a cross-world stats
  table is added.
- Loss after three cycles: `Tempoross has gathered too much energy. The storm
  is out of control!`, storm races to 350, lose jingle, storm message, Captain
  Pudi line, return.
- Music: `Tempor of the Storm` (midi 688) on encounter arrival; the enraged
  retreat plays midi 147. A win plays midi 147, `tempoross_win_jingle` and
  midi 35; a storm loss plays midi 147 and `tempoross_lose_jingle`; returning to
  the lobby plays midi 58. The win return opens the `Victorious, you sail back
  to the Ruins of Unkah to prepare for the next encounter...` mesbox.

## Host dialogue

- Instance hosts use the wiki tree: `What do you need, adventurer? There is a
  battle to fight!` with `How do I help?`, `What should I watch out for?`,
  `I want to leave.` and `I'll get on with the fighting.`
- Victory hosts use the post-subdue tree: `We did it! Tempoross has been
  sudbued once again. Well done!`, then `What should I do now?`,
  `I'm ready to leave.` (returns to Unkah) and `Goodbye.`
- Overhead lines match the captures for wave, lightning, torrent disable,
  vulnerable, enrage, victory and storm retreat.
- Captain Pudi at the Ruins of Unkah uses the wiki initial/subsequent tree,
  including the Fishing 35 gate, island instructions, Spirit Angler benefits
  and history. The long intro is stored in `varp.tempoross_intro`; subsequent
  talks use `Hello again!` and the four-option menu.
- After a win, the next Pudi talk instead uses the captured post-win branch
  (`Excellent work out there!...`, the debris hint and `Thanks!`). The window is
  tracked transiently for 100 ticks after the return. Pudi also says one of the
  four captured recruitment lines while no boat is boarding.
- Captain Dudi on the deck has the short boarding talk (`Prepare yeself, we'll
  be off soon!` / `Aye aye!`; wiki text).
- The Ruins crew use their full wiki trees: Taiman (pre/post-Pudi, ship story,
  tips, ship-log branch), Timallus (random cooking intro, story, recipes, tips),
  Koanee (ship story, wave tips), Lauretta (ship story, paperwork, fire tips),
  the Sailor and four ambient Spirit Anglers.
- Ishmael opens `Ishmael's Fish He Sells`; the Retired sailor trades fish
  barrel, tackle box, tome of water or big harpoonfish for 25 soaked pages.
  Ferryman Sathwood
  and Ferryman Nathwood use the wiki ferry dialogue and travel to `(3148,2843)`
  and `(3272,3143)`. The Shantay guards use the Ruins transcript: the pass
  story loops back to the shop/leave/buy menu, Trade opens the 20-line
  `Shantay Pass Shop`, and Buy-pass charges 5 gp for one pass. Buy-pass itself
  takes the coins and shows the pass item box with no dialogue lines; the
  spoken purchase option keeps its `Absolutely, friend.` line. A full
  inventory leaves the coins and prints `You cannot hold any more Shantay
  passes.`
- Gita Prymes has the full identity/outfit tree, including per-piece
  confirmation, the 1,200 spirit-flake first conversion and free reverse
  conversion. The Ruins book table yields the ship's log and research notes;
  both books can be read, and the egg crate yields damp eggs.

## Ruins interactions

- `loc.tempoross_lobby_pass` (41326) has `Go-through|Look-at`. Crossing from
  the ruins side consumes one `obj.shantay_pass`; crossing back is free. The
  gate rectangle gives the side that faces the desert and keeps the player on
  either middle lane (south x=3167/3168, east z=2842/2843).
- Entering the desert first opens the `cws_warning_10` (565) warning while
  counting varbit 3860 up to 6; from 6 it shows `Don't ask me this again`,
  which sets 7 and skips the warning. The pass is taken, and the
  `The guard takes your Shantay Pass as you go through the gate.` message is
  sent, only after `Proceed regardless`. `Stay out` and closing the window
  cancel the crossing. The mode does not track the Desert Diary, so the elite
  bypass is not implemented.
- Look-at prints three message boxes: the `huge dilapidated gate` line, the
  dark-red billboard poster, then `Despite this warning...`.
- `loc.tempoross_lobby_fire` (41316) is tagged
  `content.cooking_range_standard` in `tempoross_locs.toml`, so its `Cook` op
  and item-on-fire cooking use the standard range burn table.
- `loc.tempoross_lobby_mining_stone_pick` (41317) `Take-axe` requires Strength
  5, changes to `loc.tempoross_lobby_mining_stone` for 50 ticks, and gives a
  bronze pickaxe. A full inventory leaves the rock untouched.

## Hazards

- [x] Colossal wave: warning `<col=ff9e7a>A colossal wave closes in...</col>`
      and impact **13 ticks later**. The boss dives to `10573` with seq
      `fsb_tidal_wave` (8902) for the warning and resurfaces as `10572` with
      seq `fsb_spawn` (8897) on impact; the host line arrives at warning+3,
      wave overlay scripts 4068 [300] at warning+2 and 4069 [60] at impact+2.
      Tethered players survive (+10 points) and are automatically untethered
      3 ticks after impact; others are knocked down (`human_knockdown_loop`
      7211), face the boss and are pushed up to five tiles along the eight-way
      octant away from the boss base, stopping at the first blocked tile.
      Debris locs 41292-41295 and water splash 1843 appear at impact. Fires
      are extinguished. Tether sites break at 15-25% scaled by storm
      intensity, rolled independently per site; a broken mast triggers
      `The mast has been damaged!`. Repair is 3 ticks with a hammer (+40).
- [x] Attack cadence: a random 46-57 tick cooldown after each energy phase,
      wave and lightning alternating, with a 25% torrent chance. Attacks pause
      below 10% energy and while vulnerable.
- [x] Lightning: warning `<col=ff9e7a>A strong wind blows as clouds roll
      in...</col>`; 4-8 wandering clouds gather above fixed fire sites, grow
      at +6, charge at +11, strike at +15 and ignite fires at +16. The boss
      plays seq `fsb_lightening_cast` (8905) at the warning. Cloud NPC
      `10580`, strike NPC `10581`, shadow loc `41006`, fire NPC `8643` and
      fire loc `37582`.
- [x] Fires: regional HUD bits (north/west/east/south), spread every 12 ticks
      within their region up to 84 active fire tiles, and destroy `Hammer`,
      `Rope`, `Bucket`, `Bucket of water`, raw/cooked/crystallised harpoonfish
      every 2 ticks while stood in them. The site pool is the union of every
      fire tile observed in the 552 and 1858 captures (112 sites). Doused with
      a bucket of water (+40 points, empty bucket returned).
- [x] Torrent: captured in `rsprox-552-rev227.txt` at tick 16499 (storm
      ~204). Tempoross plays seq `8903`, the cast graphic `1841` appears at
      the boss centre `(3047, 2849)`, and projectile `1842` travels to the
      target cannon tile; impact is **6 ticks** later. The cannon's electric
      loc `41245` replaces the active loc for **24 ticks**, then reverts at
      +24; the cannoneer gets the stun stars `245` at +25. A player loading the
      targeted cannon is stopped and stunned for 8 ticks with `human_stunned`
      and the stun stars; the captured local player was not loading that
      cannon, so only the cannoneer visual is in the log.

## Rewards

- [x] Reward pool `loc.tempoross_rewardpool` (41356) at `(3150, 2832)`, with
      appearances `41296`-`41304` driven by varbit `11936`. Ops are Net (1),
      Check (2) and Big-search (3). Search plays `human_smallnet` (621) and
      grants one reward every 3 ticks; Big-search grants 5 per action.
- [x] Search costs one permit, grants 10 Fishing XP (before modifiers) and
      increments the permits-spent stat. Loot uses
      `You found some loot: ...`; soaked pages and uniques are red game
      messages, the rest are spam. A positive multiple of five remaining
      permits prints `You can find N more rewards in the pool.`
- [x] Reward tables in `dbtable.tempoross_reward_uniques`,
      `tempoross_reward_main`, `tempoross_fish_bands` and
      `tempoross_casket_rewards`. The unique roll is out of 8,000 and is
      independent of the main roll; the main table is out of 160, with fish out
      of 80 per base-Fishing band. A unique is given in addition to the main
      reward, as captured by a soaked page and raw manta ray in the same search,
      and plays `found_gem`. If the main and unique do not both fit, neither is
      given.
- [x] Duplicate fish barrel/tackle box rolls become 25 soaked pages. Tiny
      tempor (`1/8,000`) goes through the pet reward path, sets the Tempoross
      pet-insurance varbit and is recorded in the collection log.
- [x] Reward casket `25590`: opens with sound `chest_open`, rolls the wiki
      casket table (weights 9/1, noted forms), then independently rolls easy
      (`1/19`), medium (`1/31`) and hard (`1/47`) clue scrolls. Clues become
      scroll boxes after X Marks the Spot. Exactly one casket is consumed, and
      the whole action rolls back if the main reward and any clue do not fit.
- [x] Spirit Angler (`10605`): Take-net gives a small fishing net (sound
      `pick2`) when the player has none; Netting the pool without a net shows
      `A net may be of use to you. Speak to me if you need one.`; Trade opens
      the native Omnishop (`interface.omnishop_main`, `dbrow.tempoross_shop_data`)
      with fish barrel and tackle box for 6,000 spirit flakes. The row omits its
      buy-quantity columns, so the Omnishop reader falls back to the cache
      defaults (1/2/3/4). Purchases grant the item's collection-log entry.
- [x] Gita Prymes (`10613`) converts regular Angler pieces to Spirit Angler
      for 1,200 spirit flakes the first time per piece, then either direction
      for free; item-on-NPC conversions are supported as well as dialogue.
- [x] Spirit Angler stats board (`41314`) opens `interface.tempoross_stats`
      and shows best points, completions, fastest time and permits spent.
      Global columns show process-wide subdues and fastest time; a cross-world
      feed is still pending.
- [x] Collection log entries are granted for every reward item, including
      the pet.

## Debug commands

The module registers `::tempoross` for development worlds:

- `::tempoross info` - phase, storm, meters, points, cycle and torrent state.
- `::tempoross torrent [cannon]` - force the captured torrent; with no cannon
  it prefers a cannon currently being loaded. Load a crate first to test the
  loader stun.
- `::tempoross wave`, `::tempoross lightning` - force either attack.
- `::tempoross fire [region]`, `::tempoross clearfires` - spawn/remove fires.
- `::tempoross storm n`, `energy n`, `essence n`, `points n`, `permits n` -
  set state directly.
- `::tempoross disable cannon [ticks]` - electrify a cannon.
- `::tempoross spots` - move every fishing spot and spawn the double spot.
- `::tempoross enrage` - enter the enrage phase.
- `::tempoross win [points] [seconds]` - force a win with the given points and
  elapsed time (defaults 5,000 and 108s) to exercise the personal-best lines.

## Milestones

- [x] M0: branch, parity doc, module skeleton, instance, lobby travel/HUD,
      boarding/solo-start, arrival, static spawns, exit.
- [x] M1: energy loop, HUD, submerge/vulnerable, win/loss/return.
      Verified live; enrage branch still needs a dedicated run.
- [x] M2: hazards. Wave/tether/repair, lightning/clouds/fires, dousing,
      storm-driven cadence, the captured torrent and the enraged retreat
      implemented. Live-verified, including the enraged retreat.
- [x] M3: rewards and lobby economy. Reward pool search/big-search, unique and
      main tables, casket, Tiny tempor, Spirit Angler net/shop, Gita
      conversions, stats board and collection log. Live-verified, including
      personal-best messages.
- [x] M4: parity polish, music/sounds, dialogues. Casket clue rolls, the
      enraged retreat, encounter/win/loss music, fishing-spot swimming, the
      win return mesbox, the ambient spawn audit, instance host dialogue and
      the Ruins of Unkah Captain Pudi lore tree. Live-verified except the
      Fishing 35 dialogue gate.
- [x] M5: cleanup, tests, docs. Module tests and `checkGamevals` pass, the
      working tree is clean, and the remaining deviations are recorded below.
      Spotless cannot run in this worktree because its ratchet cannot resolve
      git for `example-plugin`.

## M1 verification checklist (completed except enrage)

1. Solo-start from the pier; fish immediately during the 60-tick surfacing
   intro; confirm 1 catch / 2 ticks and the catch XP.
2. Cook at the shrine; confirm 1 / 3 ticks, 10 Cooking XP and the message.
3. Load the nearest crate; confirm 1 / tick, 65 points per cooked fish,
   the crate changes at 8 and 15, and the cannon fires every 2 ticks.
4. Confirm the HUD energy drops 15 (display) per cooked fish and the storm
   rises 1 per tick.
5. Confirm submerge at 0 energy, the 12-tick pause, 70/tick regeneration,
   spirit pool hits draining 8-12 essence, and the run-energy restore.
6. Confirm three cycles, the enrage message, storm racing to 350 and the loss
   return; then a win with points, permits, kill count and the 31-tick return.
7. Confirm points accrue during the intro and that fish do not survive the
   return.

## M3 verification checklist (completed)

1. `::tempoross permits 20`; confirm the pool appearance changes and Check
   reports 20 rewards.
2. Net once; confirm the net animation, one reward after 3 ticks, permit and
   permits-claimed stat decrement, and 10 Fishing XP.
3. Big-search; confirm five rewards in one action and one 3-tick cycle per
   batch.
4. Net a pool with zero permits and below 2,000 points; confirm the empty-pool
   message. Net without a net; confirm the Spirit Angler line.
5. Open a reward casket with space and with a full inventory; confirm exactly
   one casket is consumed only on success, the chest sound plays and the
   reward is noted where expected.
6. Take-net from the Spirit Angler; trade and buy a fish barrel/tackle box for
   6,000 flakes.
7. Convert an Angler hat to Spirit Angler for 1,200 flakes, then back for
   free; confirm the per-piece unlock persists.
8. View the stats board; confirm best points, completions, fastest time and
   permits spent match the player's history. Confirm win messages show
   `(new personal best)` or `Personal best: ...`.
9. Confirm the Tempoross collection log records reward items.

## Live verification log

- 2026-11-23, M0: lobby HUD (687) opens in the Ruins of Unkah; normal boarding
  starts the 30 s countdown in 5 s buckets; the 10 s warning fires; departure
  closes 687, fades and rebuilds into a server-owned instance; HUD 437 opens.
  Solo-start and the pier "Climb" approach both board. Encounter and ambient
  spawns show the captured facings, and crabs wander. Host "Forfeit" closes the
  HUD and returns the player to `(3153, 2839)`.
- 2026-11-23, M1: live solo run confirmed 2-tick catches, 3-tick cooking,
  1-tick loading, 65 points per cooked deposit, the crate visual states,
  2-tick cannon fire with the cooked projectile, energy draining 150 per
  cooked fish, storm +1/tick, 8-12 essence per pool scatter and the 12-tick
  submerge pause. A normal storm failure produced the force message and the
  lobby return; a win produced the exact captured message chain
  (`Subdued in 2:31.80`, `Points: 4,105`, `Reward permits: 4`), closed HUD 437,
  incremented the kill count, cleared all harpoonfish and returned the player
  after the win delay. Fixed during this run: clientscript 4074's boolean slot
  is sent as int `0/1`, not a Kotlin `Boolean`. The enrage branch still needs a
  dedicated three-cycle run.
- 2026-11-23, M2 live: west-mast tether, wave warning at 151 and impact at
  164 (exactly 13 ticks), `...the rope keeps you securely upright...`, +10
  points; the same wave broke the west mast to 40996, repair took the captured
  3-tick action and awarded +40 (back to 41352). A north-totem run verified
  the clean auto-release path: warning 590, impact 603, +10 points, auto
  untether at 606 (impact+3) with varbit `11895` 1 -> 0 while the totem
  stayed intact. The first lightning warning arrived at storm ~110, 3-5 fires
  spawned at the captured sites, fire damage removed rope/bucket/hammer, and
  a doused fire awarded +40 and returned an empty bucket. Fire spread and
  supply loss also interrupted actions as captured.
- 2026-11-23, M1 bug-fix pass: re-reading script 4074 (pushed every 2 ticks)
  showed the storm was rising at half the intended rate: live HUD moved
  4% -> 8% -> 12% across roughly 10 seconds, i.e. +1 per tick, and enrage is
  +20 per tick. Also fixed: fishing spots were open during the essence phase,
  only two of the four captured spots existed, the infernal harpoon used the
  standard catch rate, the inactive crystal harpoon was rejected, crystallised
  deposits missed the 1.2x XP multiplier, in-flight cannon shots could damage
  the next energy phase, and loader/pool bookkeeping leaked on leave. Live
  checks: all four spots present, the essence-phase fishing click returns the
  scatter message and catches nothing, and a win still produced the full
  message chain, permits, kill count and the 31-tick return
  (`Subdued in 3:58.80`, `Points: 4,235`, `Reward permits: 5`, kill count 2).
- 2026-11-23, torrent live: the storm-204 cast played boss seq 8903 and
  graphic 1841, with projectile 1842 from `(3047, 2843)` to the targeted
  cannon tile. On impact the active cannon loc became the electrified
  `41242/41243`; a player caught loading was stopped with animation 848,
  graphic 245 and `The surge of lightning arcs from the cannon into you...`,
  and the matching cannoneer got stars 245 at impact+25. Loading the
  electrified cannon returned `The cannon is electrified; you can't load it
  right now.`; at impact+24 the active loc returned and loading resumed.
  Verified through `::tempoross torrent` and through a scheduled storm-204
  cast. The debug command adds one tick because cheats run before
  `mapClock.tick()`; the scheduled path already counts from the game tick.
- 2026-11-24/28, M3 live: Check reported 9 rewards and Net drained 9 permits at
  one reward per 3 ticks, with `You can find 5 more rewards in the pool.`
  after four; Big-search gave 5 rewards in one tick and one batch per 3 ticks.
  The empty-pool message and the no-net Spirit Angler line both matched. Two
  caskets each played sound 52, consumed exactly one casket and added their
  noted reward. Gita converted an Angler hat to a Spirit angler headband for
  1,200 flakes (20,314 -> 19,114), then back and forward again for free. The
  stats board showed 2 completions, 29 rewards claimed and `-` for the global
  and fastest columns. The Omnishop bought a fish barrel for 6,000 flakes
  (13,114 -> 7,114). A big-search run then produced a 9 x Soaked page unique
  between the fourth and fifth main rewards in the same tick, a duplicate
  unique worth 25 pages, and two more 8-page uniques; every unique played
  sound 2655 (`found_gem`) and appeared as a red game message. The collection
  log recorded Spirit flakes, Soaked page and Tackle box.
- 2026-11-28, M3 personal bests: `::tempoross win 5000 108` produced
  `Subdued in 1:48 (new personal best).` and
  `Points: 5,000 (new personal best).`; `::tempoross win 3000 144` then produced
  `Subdued in 2:24. Personal best: 1:48.` and
  `Points: 3,000. Personal best: 5,000.` The stats board afterwards showed
  5,000 best points, 4 completions, 1:48 fastest, 129 rewards claimed and `-`
  for both global columns.
- 2026-11-28, M4: `::tempoross enrage` plus storm 350 opened the mesbox on
  interface 229 at tick 2351 with the captured force message; the points varbit
  stayed at 5,000 until tick 2356, when it cleared to 0 and Captain Pudi's
  return line appeared. Opening reward caskets produced a `Scroll box (hard)`
  alongside the normal casket loot, confirming the casket clue roll and the
  X Marks the Spot scroll-box transform.
- 2026-12-14, storm-loss parity live: in the energy phase, `::tempoross storm 350`
  put the storm at max on tick 2950 with the `The cannons aren't needed anymore.`
  mesbox, the host retreat line and the enraged boss transform. The pausable force
  mesbox landed on tick 2960 (exactly +10) after the shore teleport, matching the
  552 capture's 17415/17416 -> 17425/17426 sequence. Dismissing it opened Pudi's
  failure dialogue (`Argh, we let that storm grow too fierce...`) and the player's
  `Aye aye, Cap'n!` reply, as in the capture's 17426 -> 17431 -> 17441 pages. The
  points varbit clears five ticks after the teleport. The same session confirmed
  the fire HUD icons by region: fire 0 lit `fire_1` (north) and fire 1 lit
  `fire_2` (west), matching the native widget layout. Infernal `Check` (CC_OP
  identifier 3) reported 100% charges and `Toggle` (identifier 4) flipped the
  message; the Developer Tools `item_action` helper sends identifier 4 for Check,
  so use `invoke_menu_action` with identifier 3 when testing Check.
- 2026-12-14, Pudi submenu live: after the benefits branch, Pudi offered
  `Can you remind me what to do on the island?` / `Are there any benefits to
  helping the Spirit Anglers?` / `Goodbye.` instead of returning to the
  top-level lore menu, matching the transcript; the initial and subsequent
  top-level menus still show the expected options.
- 2026-12-14, global stats live: a forced 108s win wrote `total=1` and
  `fastest=1:48` to `tempoross_global_stats`; restarting the server and
  reopening interface 682 still showed `1` and `1:48`, and a second 120s win
  changed the board to `2` and `1:48`.
- 2026-12-14, gate live: the Doomsayer dialogue now opens the native 583
  interface, and clicking the Shantay Pass tile toggled varbit 3860 from 7 to 6
  with `You have toggled this warning screen on...`, then back to 7 with
  `You have toggled this warning screen off...`. The elite Desert Diary bypass
  is unit-tested against varbit 4486.
- 2026-11-28, M4 fishing spots: `::tempoross spots` moved the north spots and
  spawned a `10569` double spot; a second use left the normals at
  `(3038,2868)`/`(3037,2868)` with the double spot at `(3051,2867)` and played
  area sound 2601 (`fish_swim`). Automatic movement then moved a normal spot
  from `(3038,2868)` to `(3048,2873)` while the double spot spawned at the
  vacated tile at tick 4185. Fishing the forced double spot at tick 4329
  produced `You manage to catch an extra harpoonfish as it jumps out of the
  water.` and three raw harpoonfish from two catch rolls. The forced win
  (`::tempoross win 5000 108`) returned through interface 229 with
  `Victorious, you sail back to the Ruins of Unkah to prepare for the next
  encounter...`.
- 2026-11-28, M4 Pudi dialogue: the first talk at the Ruins ran the full
  `Hello, who are you?` intro through to
  `Aye aye cap'n!`, with the benefits (`Other than maintainin' safe passage
  and savin' lives?!`), lore (`Taiman and his fishing crew...`) and goodbye
  branches. The second talk opened with `Hello again!` and the four-option
  menu; `Can you remind me what to do on the island?` returned the two
  instruction lines. All pages and option labels matched the wiki transcript.
- 2026-11-28, M4 lobby parity live: entering the Ruins replaced the raw lobby
  track with `Nomad` and printed its unlock message. Boarding at
  `(3135,2840)` printed `The mission will begin in the next 30 seconds...`,
  rang sea bell 2213, and moved HUD 687 through 30/15/5 seconds with the
  10-second game message. Cast-off printed the weigh-anchor line, closed HUD
  687, and arrival printed the `Tempor of the Storm` unlock message. The HUD
  closed when walking east to `(3165,2839)` and reopened on return inside
  `LOBBY_MAX_X`. A forced win produced the captured victory chain and the next
  Pudi talk ran the post-win mesbox (`Excellent work out there!...` / debris
  hint). Dudi's deck `Talk-to` returned `Prepare yeself, we'll be off soon!`.
  Disembarking before
  departure reset the HUD to `Awaiting players`. Setting points to 1,999 and
  catching one harpoonfish (5 points) printed `You have earned enough points
  for a reward permit.`
- 2026-11-28, lobby NPC spawns live: Pudi stood at `(3153,2840)` facing south,
  Dudi at `(3133,2842)` facing east, Gita at `(3169,2838)` facing north, the
  pool watcher at `(3153,2831)` facing west, Ferryman Nathwood at
  `(3149,2843)` facing south, and the Shantay Guard/Lauretta at
  `(3165,2818)`/`(3155,2819)` facing north/south. None moved. Taiman,
  Timallus, Koanee and the Spirit Anglers stayed within five tiles of their
  cache spawns, Ishmael within three and the Retired sailor within one. A
  boarding run still spawned the instance hosts, cannoneers, crates and boss
  at the captured tiles with their captured facing.

  Pack NPC overlays for map-spawned NPCs need one `freshCache` after they are
  added: an incremental `buildCache` can leave the NPC's base row absent, so
  the overlay is encoded against an empty type and the runtime keeps the
  constructor defaults.
- 2026-11-28, dialogue pass live: the Pudi intro set `varp.tempoross_intro`
  and the Sailor, Taiman, Timallus, Koanee, Lauretta, ambient Spirit Anglers,
  Ishmael, Retired sailor, both ferrymen and Shantay Guard ran their new trees.
  Taiman's ship-log option appeared after taking the books from the book table;
  both books opened their text. Gita ran the identity menu and the per-piece
  Spirit-to-Angler confirmation (cancelled before converting). Ishmael's stock
  option opened the shop interface; Nathwood and Sathwood teleported to
  `(3272,3143)` and `(3148,2843)` respectively. The egg crate yielded a damp
  egg and the damp-egg item-on-NPC handlers registered at startup.
- 2026-11-29, gate pass live: `Go-through` on the east gate opened interface
  565 with `Proceed regardless`/`Stay out` and set varbit 3860 to 1. Clicking
  `Proceed regardless` removed one pass (7→6) and printed `The guard takes your
  Shantay Pass as you go through the gate.` The east gate is rotated, so the
  first build crossed north-south and stopped on the gate edge; the crossing now
  uses `adjustedWidth`/`adjustedLength`. Manual walking from the edge to
  `(3200,2843)` confirmed the desert side is walkable. The rotated crossing and
  the remaining gate/shop/encounter checks still need a re-run on a connected
  client.

## Known deviations / open questions

- Fishing-spot movement is timer-based, not catch-based: the 1858 spots
  telejump 66-73 ticks after creation and 58-73 ticks between later moves, and
  spots move while the player is fishing a different spot. The first-move delay
  uses the same 64 + 0-8 cycle; the 552's 44/52-tick first moves come from the
  timer already running before the visible phase re-add. The double spot keeps
  its captured 75-tick interval and 44-tick lifetime.
- Attacks follow the captured four-step rotation `wave, lightning, wave,
  torrent`, reset at each energy phase. 552's full phase ran 16347 wave (storm
  53), 16402 lightning (107), 16456 wave (161) and 16499 torrent (205); the
  1858 phases start with a wave and then lightning. The old 25% torrent roll is
  removed. The stun duration/lock follows the stun-star sequence because no
  capture shows a player caught mid-load.
- The fire HUD mapping is capture-confirmed for west/east/south: dousing the
  east fire at (3059,2976) on 16188 cleared `fire_3`, dousing the south fire at
  (3043,2962) on 16220 cleared `fire_4`, and removing the west fire at
  (3036,2978) between 16454 and 16462 cleared `fire_2`. The 1858 captures repeat
  the west result directly: removing (3034,2977) on 3962 and (3035,2978) on 4765
  cleared `fire_2` while the other bits stayed. The north bit follows by
  elimination (region 0); no north-only douse exists in the supplied logs, so it
  is accepted as capture-limited. The four flags are region occupancy, not one
  flag per fire tile.
- Both retreats are live-verified: the enraged path runs the out-of-control
  line, host line, transform and 29-tick retreat; the direct storm-max path runs
  the cannons mesbox, host retreat line, enraged transform, wave script, a
  10-tick wait and the shore teleport. Both then show the pausable force mesbox;
  dismissing it opens Captain Pudi's failure dialogue and the player's
  `Aye aye, Cap'n!` reply, with the points varbit cleared five ticks after the
  teleport.
- Reward pool weights are the wiki's estimates, kept by decision.
- Casket clue rolls use the repo-wide Combat Achievement stubs, which assume
  every tier is unlocked; once CA points are tracked, the denominators should
  come from the player's actual tier. Tempoross records the completed
  per-fight CA bits in `varp.tempoross_ca_tasks`, but no CA rewards are granted
  until the combat achievement system exists (deferred by decision).
- The hand-out itself goes through the
  treasure-trails module (`ClueScrollDrops.resolve`), which decides between a
  clue scroll, a scroll box, or nothing when the player is at their limit.
- The stats board's global columns read and write the shared
  `public.tempoross_global_stats` row through `GameDatabase`, so subdues and
  fastest time survive restarts and are shared between worlds using the same
  database. The table is created lazily; if the database is unavailable the
  board falls back to process-wide values, and a win recorded during the outage
  is not backfilled.
- The capture-derived fishing and spirit-pool rates are Leagues V rates (echo
  harpoon). The normal rates are 4 ticks for both; the exact echo-harpoon
  reduction (one or two ticks) is not needed for normal worlds.
- Wave push is 5 tiles from the `tsps` capture analysis; the branch previously
  used 3. No direct sample was re-read in this audit. The octant knockback,
  knockdown animation and debris/splash placement come from the reference
  implementation because every audited wave hit a tethered player. Accepted as
  capture-limited: no untethered wave hit exists in the supplied logs.
- Harpoon charges use `varobj.charges_65535`; an active harpoon whose charge
  var is still zero is treated as fresh and starts at its maximum on first
  use. The infernal `Check` (CC_OP identifier 3) and `Toggle` (identifier 4)
  options are live-verified against the wiki's item options.
- Combat Achievement completion is recorded per fight, but no CA rewards,
  points or interface entries are granted until the repo-wide CA system exists.
- Attack cooldowns are capture-split: the first attack after an energy phase
  starts in 52-58 ticks (552: 58, 52, 55, 56), later attacks in 43-55 ticks
  (53, 55, 54, 43, 50, 47). The exact per-type roll remains inferred. Torrent
  target selection and the player stun window are taken from the single 552
  event and accepted as capture-limited.
- The Unkah gate warning uses the native 565 interface and varbit 3860. The
  Doomsayer opens the native 583 Reset Warning Messages interface, and the
  Shantay Pass tile toggles varbit 3860 between 6 (enabled) and 7 (disabled);
  below 6 it shows the locked message. The elite Desert Diary bypass checks
  `varbit.desert_diary_elite_complete` (4486) and skips the pass
  requirement/consumption. The desert-robes easy task sets bit 4 of
  `varp.desert_achievement_diary` (1198) when entering the desert wearing the
  desert shirt, robe and boots; the diary tier-completion and Jarr reward
  system is deferred by decision, so only the task/bonus bits are handled.
- Component names and clientscript argument order are taken from the native
  interface (437 / 687) and must be re-checked with `dump_interface` in-game.
