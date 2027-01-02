# Setup commands

Admin commands that get a test character ready for a fight in one step. They need administrator
rights. `::dmgmod` and `::invincible` are off by default and end at logout.

| Command | Effect |
|---|---|
| `::gear` | Lists every gear set |
| `::gear melee` | Wears set 1 of that name |
| `::gear melee 3` | Wears a specific set |
| `::gear vorkath` | Wears the set for a boss. Case and spaces do not matter |
| `::dmgmod 1.25` | Multiplies the damage you deal to npcs, from `0` to `100` |
| `::dmgmod 1` | Back to normal damage |
| `::dmgmod` | Shows the current value |
| `::invincible` | Toggles constant hitpoints, prayer and special energy. Hits still land and show |

## Order

1. `::master`: `::gear` does not check levels, and `::master` resets boosted stats to 99.
2. `::gear <name>`: armour, weapon switches, ammunition, runes, food and potions. Weapons arrive
   charged. Sets with a rune pouch also switch the spellbook.
3. Drink the potions.

`::gear` first banks everything you wear and carry. If the bank is full or refuses an item, nothing
changes.

## Messages to wait for in scripts

- `Gear set vorkath 1 ready: ...` or `Gear set vorkath 1 not ready: ...` with the reason.
- `There is no gear set called '...'` or `There is no set ...` after a wrong name or number.
- `Damage modifier: 1.25.` or `Damage modifier: 1.0 (normal).`
- `Invincibility enabled.` or `Invincibility disabled.` The command toggles, so read the message
  instead of assuming the state.

## Rules for testing

- Measure damage, hit chances and kill times without `::dmgmod`.
- Play at least one whole fight without `::god`, `::invincible` and `::dmgmod` before calling a boss
  tested.

`::dmgmod` applies before the npc's own rules, so damage caps, shields and phases still hold. A rule
that sets the damage itself wins: the giant rats of Scurrius always take your max hit. A hit that did
damage keeps at least 1 unless the modifier is `0`. Experience, poison and hits on players do not
change.

## Adding a set

The sets are cache rows in `content/other/setup-commands/pack/src/main/resources`:

1. Add a row to `pack/dbtables/admin_gear_set.toml`. `number` counts up from 1 per `name`, and 1 is
   the default. `aliases` and `boss = true` are optional, as are `ammo`, `pouch` and `spellbook`.
2. Add the row to `[gamevals.dbrow]` in `gamevals.toml` with `-1` as its id.
3. A weapon that stores charges also needs a row in `pack/dbtables/admin_gear_charge.toml`.
4. Run `gradlew buildCache`, then `gradlew :content:other:setup-commands:test`. It wears every set
   and fails when one does not fit.

Only use items the bank accepts, otherwise the next `::gear` refuses, and only weapons that already
work on the server.
