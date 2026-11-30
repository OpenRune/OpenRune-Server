# Blast Furnace

The Keldagrim Blast Furnace (issue #67), built on the Jagex varbits the client already reads for
the melting pot, the bar dispenser and the coffer HUD. This is phase 1: the furnace as it runs on a
Blast Furnace world, where the dwarves work the machinery and the player only loads the belt.

## Phase 1: done

- **Entry**: the stairs to and from Keldagrim were already handled by `map-transports`. The
  minigame teleport uses Jagex's `minigame_blast_furnace` row. The coffer HUD
  (`blast_furnace_hud`) opens in the basement (`area.blast_furnace`).
- **Foreman**: below 60 Smithing (base level, not boostable) the belt needs his permission.
  *Pay*, or *Talk-to* then asking to use the furnace, costs 2,500 coins (1,250 with a Ring of
  Charos (a) worn) for 10 minutes (1,000 ticks). The permission is a temp varp, so it is lost on
  logout, the same way the fee doesn't carry across a world hop.
- **Coffer**: *Use* deposits or withdraws coins. It holds up to `Int.MAX_VALUE` in
  `varbit.blast_furnace_coffer`, drains 12 coins a tick (72,000 an hour) only while you're in the
  basement, and the belt refuses ore while it's empty.
- **Conveyor belt**: *Put-ore-on*, or using any accepted ore on the belt, loads every accepted ore
  in the inventory. Accepted: copper, tin, iron, silver, gold, mithril, adamantite, runite, lead,
  nickel and coal. Primary ores share one load of 28. Coal and tin fill up to 254 each. Ore needs
  the Smithing level of the lowest bar it makes (coal needs 30). Primary ore is refused while the
  dispenser holds 28 bars.
- **Smelting**: once the ore has ridden the belt, the pot smelts everything it can. It uses half a
  regular furnace's coal (steel 1, mithril 2, adamantite 3, runite 4) and iron never fails. Coal
  bars are tried before the plain bar that shares their ore, so iron ore with coal in the pot
  becomes steel and without coal becomes iron. Each bar type stops at 28 in the dispenser, and the
  rest waits in the pot. XP per bar is the regular smelting XP (`SmithingSmeltXp`, including the
  goldsmith gauntlets' gold XP). Smelting XP lands as the bars are made.
- **Bar dispenser**: it pours, then the bars are hot, then they cool. *Take* on hot bars needs ice
  gloves or smiths gloves (i). A bucket of water used on the dispenser cools the bars at once, and
  the bucket is emptied. *Take* opens the Make-X interface, limited to free inventory slots.
  *Check* on the dispenser and on the melting pot lists their contents.
- **Belt ore NPCs**: the static `blast_furnace_*_ore` / `coal` / `smithing_catalyst` spawns came
  from a world dump and made ore sit on the belt for good. They are removed from
  `map/npcs/blast_furnace.toml`.

Data: `dbtable.blast_furnace_ores` and `dbtable.blast_furnace_bars` in the pack. Levels and XP come
from `dbtable.smithing_bars`.

## Deferred

- **Phase 2, manual operation** on non-Blast Furnace worlds: the pedals, the pump and temperature
  gauge, the stove and coke, broken cogs, pipes and drive belt, and overheating. The automaton
  NPCs are spawned but have no behaviour.
- Ore NPCs riding the belt (cosmetic), the conveyor and dispenser loc animations, and the Ordan and
  Jorzik (`smithing_guild_*`) shops.
- Coal bag interaction with the belt, the Smithing catalyst, perfect gold ore (Family Crest),
  Varrock armour, the "Empty" option on the melting pot, and losing coal-only loads on logout.
- The Blast Furnace helper and highlight settings.

## Unverified

These are marked `UNVERIFIED` in code, or reconstructed rather than quoted:

- Tick counts: the belt ride (4), the pour (2) and natural cooling (16) follow the Kaizen
  reference.
- Message and dialogue wording, except "All your ore goes onto the conveyor belt.", "You should
  collect your bars before making any more." and the foreman's permission line (quoted by
  RuneLite).
- The coffer's deposit and withdraw prompts.
