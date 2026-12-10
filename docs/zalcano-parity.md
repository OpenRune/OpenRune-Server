# Zalcano parity notes

The server targets revision 242, while the recorded OSRS reference is the rev-237
packet log (`rsprox-4057-rev237.txt`) used for the encounter. The current
`osrs-dumps` NPC dump (`config/dump.npc`) has no `attackrate` or `respawn`
override on `[zalcano]` / `[zalcano_weak]`, and the wiki changes table has no
timing change after 2019. The values below are therefore still the current
scripted encounter behavior; the wiki infobox fields describe the NPC definition,
not the encounter loop.

## Attack cadence — 10 ticks

The infobox's 5-tick attack speed is the NPC attack-rate field. The scripted
special attacks run every 10 ticks:

- 83 recorded attacks; 79 of the deltas are exactly 10 ticks.
- First attack is the magic/symbol attack; after respawn the first attack is
  also magic, 10 ticks after the strong NPC reappears (add at 928, magic at 938).
- `ZalcanoManager.ATTACK_INTERVAL = 10`.

## Respawn — 11 ticks

The infobox's 37-tick respawn is the generic NPC respawn field. The encounter
respawns 11 ticks after the death animation finishes:

- `zalcano_death` at 908, weak NPC delete at 917, strong NPC add at 928.
- `zalcano_npcs.toml` sets `respawnRate = 11`.

## Orange symbol pulse — 3 ticks

The wiki says “every tick” after the three-tick grace, but the recorded client
hits are at ticks 714 and 717 for 6 and 11. Those are exactly three ticks apart
and match `age × 2` (age 3 = 6, age 6 = 12 maximum) on the recorded symbol.

- `ZalcanoManager.SYMBOL_DAMAGE_INTERVAL = 3`.
- Damage max is `(age * 2).coerceAtMost(26)`.

The packet log is the authoritative observable behavior for this encounter.

## Rev-242 server inspection

`::zalcano npc` on the running rev-242 server reports:

```text
Zalcano npc=npc.zalcano attackRate=null respawnRate=11 hp=1000 size=5;
weak=npc.zalcano_weak respawnRate=11
```

- The NPC has no `attackRate` parameter; the encounter's special attacks are
  driven by `ZalcanoManager.ATTACK_INTERVAL = 10`, not by the NPC field the wiki
  infobox displays as 5.
- `respawnRate = 11` is the pack override in
  `content/bosses/zalcano/pack/src/main/resources/pack/configs/zalcano_npcs.toml`
  (both strong and weak forms). The base OSRS NPC field is 37 ticks per the
  wiki; the 11-tick re-add is the observable encounter behavior (917 → 928).
- The orange symbol pulse is not an NPC/area config field. It is
  `SYMBOL_DAMAGE_INTERVAL = 3`, checked against the recorded 714/717 hits.

## Current-revision evidence limits

The local `.data/cache/SERVER` is the pack-merged rev-242 server cache, so its
`npc.zalcano` already carries this repo's `respawnRate = 11` override.
`.data/raw-cache` contains the extracted server spawns/locs, not the base NPC
type. An unmodified Jagex rev-242 NPC definition or a current rev-242 packet log
is not present locally; obtaining either needs a Jagex account/client capture or
the base cache files. The available current-revision evidence is therefore the
merged config output above plus the rev-237 log; nothing local shows a different
current value, so the 10/11/3 behavior remains. The project owner accepted this
rev-237/merged-config basis, so no Jagex rev-242 capture is required for this
branch.
