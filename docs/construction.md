# Construction

Player-owned houses live in `content/skills/construction/`, with cache data in its `pack/`
sibling. Rooms, hotspots and furniture all come from Jagex dbtables (`poh_room`, `poh_hotspot`,
`furniture`). What the cache does not carry, mainly XP, house styles and the marker→built-loc
mapping, is in our own tables, listed under
[What comes from the cache](#what-comes-from-the-cache).

## Verified protocol

Everything below was read off rsprox captures of the live game (revisions 226-243) and the
decompiled clientscripts in [Joshua-F/osrs-dumps](https://github.com/Joshua-F/osrs-dumps). Where
this contradicts the OSRS wiki, the captures win. Two corpora were used: the local recordings in
`C:\Users\home\Desktop\rsprox-recordings-2026-12-21` (building mechanics) and the central archive
mirrored to `C:\Users\home\Desktop\rsprox-net-archive` (everything else — the archive's
`POST /api/search` indexes packet contents, so searching it by interface id finds the recordings
that exercise a given screen).

### Build menu — `interface.poh_furniture_creation` (458)

Clicking a `category.poh_build_hotspot` loc with op5 opens the menu as a main modal
(`toplevel_mainmodal_open(-1, -1)` then `IfOpenSub(toplevel:mainmodal, 458, Modal)`), then one
`[clientscript,poh_furniture_creation_entry]` per row:

```
poh_furniture_creation_entry(slot, furnitureDbRow, levelRequirement, "Name|materials", buildable)
```

- `slot` is 1-based and maps to a component through `enum.poh_furniture_creation_slots`; 31 is the
  ceiling `[clientscript,poh_furniture_creation_finalise]` enforces.
- `materials` is up to four lines joined with `<br>`, padded to four: `Plank: 8<br>Nails: 8<br><br>`.
- `buildable` **hides** the red cross, so 1 = can build.
- A negative `levelRequirement` blanks the slot.

`poh_furniture_creation_finalise(rowCount, 0)` closes the list out, then the server arms
`IfSetEvents(poh_furniture_creation:contents, 1..rowCount, PauseButton)` and waits. Examine is
handled entirely client-side.

### Add-room menu — `interface.poh_add_room` (212)

The server only calls `[clientscript,poh_add_room_init](list, scrollbar)` and arms
`IfSetEvents(poh_add_room:list, 1..29, PauseButton)`. The client builds the list itself from
`poh_room:button` and `poh_room:cost`, and **the resumed subcomponent is the room type**, not a
list index. Room types in list order:

| Type | Room | Lvl | Type | Room | Lvl |
|---|---|---|---|---|---|
| 1 | Parlour | 1 | 13 | Study | 40 |
| 2 | Garden | 1 | 23 | Costume room | 42 |
| 3 | Kitchen | 5 | 11 | Chapel | 45 |
| 4 | Dining room | 10 | 14 | Portal chamber | 50 |
| 12 | Workshop | 15 | 21 | Formal garden | 55 |
| 5 | Bedroom | 20 | 15 | Throne room | 60 |
| 7 | Hall - Skill trophies | 25 | 16 | Oubliette | 65 |
| 29 | League Hall | 27 | 26 | Superior garden | 65 |
| 6 | Games room | 30 | 17 | Dungeon - Corridor | 70 |
| 22 | Combat room | 32 | 18 | Dungeon - Junction | 70 |
| 9 | Hall - Quest trophies | 35 | 19 | Dungeon - Stairs | 70 |
| 25 | Menagerie (outdoors) | 37 | 28 | Portal Nexus | 72 |
| 24 | Menagerie (indoors) | 37 | 20 | Treasure room | 75 |
| | | | 27 | Achievement gallery | 80 |

After a room is picked the modal closes and the chatbox asks
`Select an option / Rotate clockwise|Rotate anticlockwise|Build|Cancel`. While that is open we show
the room's hotspots at the pending angle, with `loc.poh_preview_wall` in its doorways. Only
**Build** charges the coins and places the room; Cancel leaves the house untouched. Building a room
gives no Construction XP.

Every way to add a room (door hotspot, house viewer, stairs, dungeon entrance) goes through
`PohRoomPlacement.buildRefusal`, which checks the level, the room limit, rooms a house holds only
once, the floor, the room below and the size of the house. House size grows with Construction:
3×3 at level 1, 4×4 at 15, 5×5 at 30, 6×6 at 45 and 7×7 at 60. Picking a unique room that is
already built offers to move that room instead of refusing. A door-hotspot move charges the
building fee; a viewer move is free and keeps an indoor menagerie indoor.

### Where the house is stored

Nothing about the layout lives in a varp or varbit. The 38 room slots, their grid positions and
every built piece of furniture are pushed to the client as **clientscript arguments** when the
house viewer opens, and nowhere else:

```
poh_viewer_setroom(slot, pohRoomDbRow, unused, int3, int4, int5)
```

`int3`/`int4`/`int5` carry one room each, bit-packed. `int3` bits 0-2 are gridX, 3-5 gridZ, 6-7
level, 8-9 rotation and 10-14 the room type; the remaining bits of all three ints hold the nine
hotspot slots, split 8/8/8/7/5/5/5/5/5 bits wide and distributed as:

| Hotspot | from `int3` | from `int4` | from `int5` |
|---|---|---|---|
| 0-2 | 3 | 2 | 3 |
| 3 | 2 | 3 | 2 |
| 4-6 | 2 | 3 | — |
| 7-8 | — | 5 | — |

`int3` bit 31 cannot be transmitted, so it travels in `int4` bit 30 and the client moves it back.
Each hotspot value is a **1-based index into that hotspot's `poh_hotspot:builddata` list**, 0
meaning empty — not a dbrow id. `[proc,poh_viewer_roomtooltip]` proves it: it bails on 0, bails
when the value exceeds `db_getfieldcount(builddata)`, and otherwise calls
`~poh_get_furniture_dbrow(hotspot, value)`.

The client then stores each room in its own varcs `%poh_roompos_01`…`%poh_roompos_38`, encoded as
`level << 28 | gridX << 14 | gridZ`. Those are client-side only; the server never writes them.

The only POH varbits the server writes during building are the seven viewer ones on
`varp.poh_debug`, and they are transient UI state rather than storage. So the server must keep
the layout and furniture itself — our attr map is the right shape, not a workaround.

### Building furniture

Taking the wooden larder (8 planks + 8 nails) as the reference, with `T` the tick the server
processes the slot click:

| Tick | What the server sends |
|---|---|
| T | non-nail materials deleted, `seq.human_poh_build`, `synth.poh_build_wood`, menu closed |
| T+1 … | one nail per tick: the nail is deleted, `You use a nail.` or `You accidentally bend a nail.` (both `ChatType.Spam`), `seq.human_poh_build` replayed |
| every 2nd tick, and the completion tick | `synth.poh_build_wood` |
| completion tick | Construction XP |

A bent nail is consumed without counting towards the requirement, so the nails a piece eats is
open-ended — 15 and 21 nails for an 8-nail larder are both in the captures. The planks are gone
before the first nail, so running dry part-way through loses them. There is **no** "You build a …"
message, at any point.

Furniture that needs no nails resolves entirely on the tick the slot is clicked, in this order:

```
-> ResumePauseButton(poh_furniture_creation:contents, sub)
<- seq.human_poh_build                       (once, not repeated)
<- UpdateInvPartial                          (materials leave the backpack)
<- synth.poh_build_wood
<- IfCloseSub(toplevel:mainmodal)
<- UpdateStatV2(stat=22)
   next tick: LocAddChange for the built loc
```

A straight staircase on the ground floor first asks `Build stairs in which direction?` with
`Up|Down`; see [Stairs](#stairs).

`obj.any_nails` is a menu placeholder (it renders as "Steel nails" but nothing hands it out), so
it stands for whichever real nails the player is carrying.

Nails bend at a fixed rate per type with no dependence on Construction level — iron nails bent
570 times in 1,416 captured attempts (40.3%), flat across levels 15 to 32.

Saplings (`obj.poh_sapling_*`) are a planting action rather than a build: `seq.farming_watering`,
`spotanim.farming_wateringcan_water_spotanim` at height 92, `synth.farming_watering`, and the
same amount of XP into Farming as into Construction. The wiki's own garden tables agree — 34
buildables list a Farming figure, always equal to the Construction one.

### Removing furniture

Op5 on a `category.poh_built_furniture` loc asks `Really remove it? / Yes.|No.`; confirming swaps
the built loc back to its marker on the same tick with `seq.human_throw_away`. No delay, no
materials refunded, no message.

Stairs are the exception: a hall whose stairs lead down is a different room type with a hole in its
floor, so removing them loads the house again with the closed floor.

A room can't be removed while another one stands on it, and neither can the last garden.

### Stairs

`PohStairs` decides whether two rooms above each other are joined. This part follows the wiki, not
captures:

- Two halls, or a hall and dungeon stairs, join when they face the same way and hold both ends of
  the same staircase. A garden joins the stairs below its dungeon entrance.
- Climbing stairs that lead nowhere in building mode offers a new room: a skill or quest hall above,
  dungeon stairs below. It costs the normal price of the room plus the materials for the matching
  end of the staircase, which gives no XP. If the room is there but has no stairs yet, only the
  matching end is built.
- Joined rooms move and turn together in the house viewer.

### Doors

House doors only appear between two indoor rooms that both have a doorway there; every other
doorway stays open. `poh_room:door_locations` and `poh_room:has_roof` are only set where they
differ from the column default (south, and roofed), and the generated rows report an unset column
as empty, so `PohDefinitions` fills the defaults in.

Both rooms bring their own pair of doors, and an open leaf stands on the tile of the pair behind
it, so `PohDoors` always swings all four. Anyone may open a door, but only the host may close it.

Dungeon doors are locked. They open by picking the lock (Thieving, better with a lockpick) or by
force (Strength); the chances and XP per tier are in `construction_dungeon_door`.

A built loc only covers the marker of the room's template. Taking it away uncovers the marker
again, so anything that removes a built loc outside building mode uses `LocRepository.delBuilt`,
which removes the marker too.

### Whose house it is

`HouseSessions` keeps houses and their occupants by `PlayerUid`. A slot is given to the next player
who logs in, so nothing about a house may be keyed by it. Guests stay when the host leaves, as on
the wiki, and are sent out when the host logs out, because the house is built from the host's saves.
Building mode can't be turned on while guests are inside or while a pet follows the player.

Games keep their rounds by `HouseSession` and drop them in `PohInstance.addCloseListener`. That also
runs each time the owner loads the house again.

### Prize chest

The host puts coins into the chest, up to 20,000, 50,000 or 100,000 by its tier. They are saved in
`varp.poh_prize_coins`, not with the chest, so removing it loses nothing. Coins go in and out in
building mode only, and after a deposit the chest takes no more for a few minutes.

When the host starts a game while there are coins in the chest, they are asked
`Offer the prize for this game?`. The winner of that game gets a prize key, which draws all of the
coins. A key only works in the house it was won in until the house is loaded again; that rule is
ours.

### Hangman

The npc in the figure's place says the word, with `_` for every letter that is missing. Guess-letter
opens `interface.poh_hangman` in the chatbox. A letter that is picked there is said out loud, and the
word is announced again on the next tick. A wrong letter moves on to the next of the ten npcs, also
when it was picked before, and the tenth mistake ends the game. With several players in the house
nobody can pick twice in a row.
The guess button collects up to five letters instead. If one of them is not in the word, nothing is
revealed, and no part is added either. The 100 words in `enum.poh_hangman_words` are the list on the
RS3 wiki; every word and every pattern of letters in the recordings fits it.

### Ranging games

Everyone has ten shots at a target, and `interface.poh_ranging` lists up to four players. Once all of
them are done the best score wins, and the board closes 21 ticks after its last change. A target
that was hit looks different for four ticks. `construction_ranging_game` has the points: each score
is only rolled for after the one below it, with the odds of the scoring charts on the wiki.

### Costume room

A line of `interface.poh_costumes` is a whole set. Clicking one moves every piece of it that the
player carries, and the button at the bottom stores all sets at once. A piece can have several
versions, which `enum.costume_variants` lists. `construction_costume_unit` says how many sets each
piece of furniture holds. A cape rack counts only capes that come with a hood, and a treasure chest
has a list for each tier of clue instead: beginner and easy in oak, medium from teak, all of them in
mahogany. Furniture that still holds something can't be removed, and neither can the room. The
storages in `inv.toml` are sized for everything the lists allow.

### Menagerie

The pet house window (`interface.poh_menagerie`) draws the 72 pets that can be insured from one bit
each, in `varp.prayer20`, `varp.menagerie_contents2` and `varp.menagerie_contents3`. Pets with several
forms also have a `poh_menagerie_multiform_*` varbit. All other pets, such as cats and dogs, are objs
in `inv.poh_menagerie_pets`. `PetHouse` in the pets module keeps all of that, so that a pet in the
house still counts as owned and can't be reclaimed from Probita on top.

The house holds 3, 5, 7, 9, 12 or 84 pets by its tier. They walk around it unless the owner switches
that off (`varbit.poh_menagerie_closed`) or is in building mode.

### Ornate combat dummy

Swap offers seven kinds, from `construction_dummy_kind`. Five of them cost items the first time. The
kind that is showing is `varbit.poh_dummy_current`; the unlocks are ours, in `varp.poh_dummy_unlocks`.

### Arriving at the house

Every house load — first entry, a guest arriving, or a rebuild after building a room — plays:

1. `synth.poh_teleport`
2. `interface.poh_loading` over `toplevel:overlay_atmosphere`
3. `midi.silence`, then the house style's jingle (`jingle.poh_rimmington` and friends, from
   `construction_house_style:jingle`)
4. the region rebuild, then `midi.home_sweet_home`
5. the overlay closes two ticks after it opened

### `varp.poh_house_data` (738)

| Bits | Varbit |
|---|---|
| 0-4 | `poh_house_location` |
| 5-9 | `poh_house_style` |
| 10-15 | `poh_house_logo` |
| 16-19 | `poh_servant_type` |
| 20-25 | `poh_servant_pay` |
| 26-28 | `poh_house_size` |
| 29-31 | `poh_servant_lasttasktype` |

`poh_building_mode` is bit 0 of `varp.poh_debug` (780). `poh_tele_toggle` (bit 23) and
`poh_doors_option` (bits 27-28) live on `cws_var_3` and are written **by the client**, not the
server — `[clientscript,poh_options_tele_onop]` and `[clientscript,poh_options_doors_onop]` assign
them directly, so the server only ever reads them.

Both location and style are **1-based**, with 0 meaning "no house". Confirmed by relocating to
Rimmington (location becomes 1) and by a Rellekka house reading 4.

| Id | Location | Relocation cost | | Id | Style | Cost |
|---|---|---|---|---|---|---|
| 1 | Rimmington | 5,000 | | 1 | Basic wood | 5,000 |
| 2 | Taverley | 5,000 | | 2 | Basic stone | 5,000 |
| 3 | Pollnivneach | 7,500 | | 3 | Whitewashed stone | 7,500 |
| 4 | Rellekka | 10,000 | | 4 | Fremennik-style wood | 10,000 |
| 5 | Brimhaven | 15,000 | | 5 | Tropical wood | 15,000 |
| 6 | Yanille | 25,000 | | 6 | Fancy stone | 25,000 |
| 7 | Hosidius | 8,750 | | 7 | Deathly mansion | 35,000 |
| 8 | Prifddinas | 50,000 | | 8 | Twisted theme | Twisted blueprints |
| 9 | Aldarin | 12,500 | | 9 | Hosidius house | Hosidius blueprints |
| | | | | 10 | Cosy cabin | 35,000 |
| | | | | 11 | Canifis | 10,000 |
| | | | | 12 | Civitas | 35,000 |

The location **menu** is sorted by price, so its order is not the id order; the style menu is in
id order. Both are a single `[clientscript,menu]` list — titles `Select a New Location` and
`Choose a style:` — resumed on a zero-based index, not the paged chat menus.

### Buying a house

The estate agent sells the Rimmington starter house for 1000 coins, setting location and style to
1, and hands over `obj.poh_guide_book`.

### House options — `interface.poh_options` (370)

Opened from `component.settings_side:houseoptions` into `toplevel:sidemodal`. The server's only
output is `IfSetText(poh_options:roomcount, "Number of rooms: N")`; everything else is an
`If3Button` op. `build_mode_on/off`, `tele_on/off`, `doors_closed/open/none` and
`default_build_mode_on/off` are radio pairs the client redraws from the varbits itself.

### House portal

`Go to your house|Go to your house (building mode)|Go to a friend's house|Cancel`.

### Portal nexus — `interface.telenexus` (19)

The window is opened as a main modal by the `Configuration` option. Everything it shows lives in varbits:

| Varbits | Meaning |
|---|---|
| `poh_nexus_tele_1`…`41` | the saved teleports by slot, 0 for a free slot |
| `poh_nexus_tele_1_temp`…`41_temp` | the slots the open window edits |
| `poh_nexus_left_click`, `poh_nexus_left_click_temp` | the left-click teleport; 150 is added for the alternate destination of a teleport |
| `poh_nexus_id` | the tier, 1 to 3, for 4, 8 or all slots |

The client moves teleports between the lists by itself while they are dragged, so `PohNexus`
repeats every step on the server's copy and resyncs the varps when it refuses one. Nothing is saved
or charged before the window is confirmed, and only teleports that are new to the nexus cost
anything. `inv.telenexus_cost` holds what is still to pay; the client reads it to tell which further
teleports are affordable.

The list order comes from `enum.poh_nexus_teleport_order`, names and costs from the structs in
`enum.poh_nexus_teleport_structs`. Where each teleport leads, and what it requires, is in
`construction_portal_destination`, which the portal chamber shares.

`interface.telenexus_teleport` is the menu of the finished nexus. It resumes on the row that was
clicked or on its key.

### Lectern — `interface.teletabs_craft_if` (403)

The client reads the list of tablets from `varp.teletab_enum` and the chosen one from
`varbit.tablet_to_make`, counted from 1. Every tablet button, the quantity buttons and `confirm`
send a plain button op. The quantity is `varp.makexcrafting`, which the crafting windows share.

`param.spell_parent_obj` on a tablet names its spell, so level, runes and XP come from the spell.
The seven jewellery enchantments are in a submenu of the spellbook, `enum_5285`, which
`MagicSpellRegistry` loads next to the spellbooks.

The lectern makes standard tablets on every spellbook. `confirm` closes the window and plays
`seq.poh_create_magic_tablet` with `synth.wave_wand` on the same tick. The tablet, clay, runes and
XP change one tick later, so nothing is lost on the way, and the next tablet starts four ticks after
the previous one. Without soft clay, `confirm` opens an object box instead.

### Jewellery box — `interface.poh_jewellery_box` (590)

The window has 9 slots in the basic box, 19 in the fancy one and 27 in the ornate one. The last
argument of `poh_jewellery_box_init` is a set of bits for the destinations that need unlocking, and
a missing bit strikes out all of its slots: 0 Tears of Guthix, 1 Great Kourend, 2 Miscellania,
3 Dondakan's Rock and 4 Fortis Colosseum. `enum.poh_jewellery_box_locks` maps slots to bits.

`varbit.poh_jewellerybox_multi` is the slot of the last destination, counted from 1. The client uses it
to offer that destination on right click.

### Other verified option lists

- Spirit tree (superior garden): Tree Gnome Village, Gnome Stronghold, Battlefield of Khazard,
  Grand Exchange, Feldip Hills, Prifddinas, Port Sarim, Etceteria, Brimhaven, Hosidius,
  Farming Guild, `Your house (<location>)`, Poison Waste, Cancel.
- Jewellery box: Warrior's Guild, Fishing Guild, Crafting Guild, Farming Guild, Otto's Grotto,
  Hunter Areas, POH Portals.
- Throne room cage: `Release|Drop into oubliette|Expel from house|Teleport to...`.
- House portal teleports: Home, Rimmington, Taverley, Pollnivneach, Hosidius, Rellekka, Aldarin,
  Brimhaven, Yanille, Prifddinas.

### House viewer — `interface.poh_viewer` (422)

```
-> If3Button(poh_options:viewer)
<- 7 × varp.poh_debug                        (one write per viewer varbit, see order below)
<- toplevel_mainmodal_open(-1, -1)
<- IfCloseSub(toplevel:sidemodal)
<- IfOpenSub(toplevel:mainmodal, 422, Modal)
<- poh_viewer_setroom(...)                   × one per room
<- poh_viewer_finalise(roomCount, swCoord, neCoord, level)
<- IfSetEvents(poh_viewer:map, 0..242, Op1 | Op6)
```

That single `IfSetEvents` is the server's **only** event arming: the 38 room slots, the six
side-panel buttons and `portal` all carry `op1=*` in `poh_viewer.if3`.

The map is 7×7 plus a one-cell border ring, three levels deep — `(7 + 2)² × 3 = 243` cells, indexed
`level × 81 + z × 9 + x` counting from the bottom-left. `poh_viewer_destination` is a 1-based index
into that, 0 meaning none.

`swCoord`/`neCoord` are packed coords whose x/z are the 1-based bounds of the built area and whose
**level carries the level range**: `[proc,poh_viewer_setlevel]` enables the Dungeon button when the
low level is ≤ 0 (so it is always 0) and the Upstairs button when the high level is ≥ 2, so the top
coord must be the highest level that actually holds a room. The three buttons are labelled
"Dungeon", "Ground" and "Upstairs".

Every viewer action rewrites all seven varbits on `varp.poh_debug`, unconditionally, in this order
(solved from 146 captured transmit groups):

1. `poh_viewer_rot`
2. `poh_viewer_destination`
3. `poh_viewer_selectedroom`
4. `poh_viewer_type`
5. `poh_viewer_enable_rot`
6. `poh_viewer_adjacentdoors`
7. `poh_viewer_selecteddoors`

`poh_roompos_set` errors with "The menu could not draw room N" past 38, which is the hard ceiling
on rooms and matches the 24→38 cap.

`component.poh_viewer:portal` ("Go to Portal") closes the viewer and teleports the owner to the
house spawn in the arrival garden. `poh_viewer_selecteddoors` is the room's unrotated door mask;
`[proc,poh_viewer_sideupdate]` applies `poh_viewer_rot` itself.

## What comes from the cache

Data precedence is cache → rsprox captures → wiki, and anything the cache holds is read from it
rather than copied. Audited against the rev-243 dump:

| Our pack table | Cache equivalent | Why it exists |
|---|---|---|
| `enum.poh_furniture_xp` | none | `furniture` has no experience column, and the only param on a furniture obj is `param_23` (the level requirement, on 517 of 525) |
| `construction_house_location` | `enum.poh_house_locations` supplies id → name | only the relocation price and the agent's list order are ours |
| `construction_house_style` | none | no style enum, dbtable or struct exists |
| `enum.poh_hotspot_markers` | none | the hotspot-index ↔ marker-loc link is never sent to the client |
| `enum.poh_furniture_locs`, `construction_multi_tile` | none | the built loc is placed by the server, so the client never needs the mapping; furniture made of several parts is in the second one only |
| `enum.poh_nail_bend_chances` | none | only the server rolls for bent nails |
| the other `enum.poh_*` in `construction_enums.toml` | none | what a loc does or turns into: seats, stairs, trapdoors, fireplaces, combat dummies, lecterns, and the tiers of pools, chests and boxes |
| `construction_dispenser`, `enum.poh_dispenser_labels` | none | what shelves, larders and tool racks hand out, and the wording of the menu |
| `construction_tea`, `construction_barrel` | none | the steps of making tea, and what each barrel pours |
| `construction_crystal_ball` | none | the staves each ball attunes and the runes it takes |
| `construction_attack_stone`, `construction_elemental_orb`, `construction_jester_emote` | none | the npcs and emotes of the games room |
| `construction_servant` | none | level, wage, capacity and speed of the servants |
| `enum.poh_jewellery_box_teleports` | none | the slots of the box window; the places are rows of `teleport_jewellery_destinations` |
| `construction_style_furniture` | none | windows and floor decorations that look different in every house style |
| `construction_chapel_theme` | none | which altar and statue go with the icon in the chapel |
| `construction_dungeon_door` | none | the open and closed locs, success chances and XP of dungeon doors |
| `construction_portal_destination` | `enum.poh_nexus_teleport_structs` supplies nexus names and costs | coords, requirements and the portal chamber's own prices |
| `construction_boss_display` | none | which jar, display and kill count belong to a boss |
| `construction_ranging_game` | none | what a target pays, the odds of each score, and its look after a hit |
| `construction_dummy_kind` | none | the kinds of the ornate combat dummy, and what unlocks them |
| `enum.poh_hangman_words` | none | only the server knows the word |
| `construction_costume_unit` | `enum_3289` to `enum_3299` list the costumes, `enum_3301` names the lists | which loc opens which lists, how many sets it holds, and where its contents are stored |

`enum.poh_house_locations` (252) also settles the ids, which are 1-based **with gaps** and cannot be
inferred from list position: Rimmington 1, Taverley 2, Pollnivneach 3, Rellekka 4, Brimhaven 5,
Yanille 6, Hosidius 8, Prifddinas 9, Aldarin 13, default "nowhere".

`furniture:upgrade_source_relative` (51 rows) and `upgrade_source_absolute` (29 rows) describe the
upgrade chains, such as a mahogany trophy display upgrading from the teak one. The build menu and
the Upgrade option follow them.

Cache data the module does not read yet:

- `furniture:build_animation_style`, `staircase_direction` and `flatpack` are declared on the table
  but set on **no** row in this revision, so planting is recognised by name and `PohStairs` lists
  the staircases itself.
- `enum.poh_bookcase_book_titles` (5211) pairs with the book list in 5210.
- `enum_1895` maps the Achievement gallery's altar upgrades, `enum_2858` and `enum_3049`-`3059` the
  Mahogany Homes contract furniture by coord.
- `dbtable.butlers_bell_actions` is RS3 butler gathering (logs→planks, ore→bars, …) and has no
  OSRS behaviour behind it.

## Experience

`enum.poh_furniture_xp` covers all 525 `furniture` rows and is keyed by the furniture
dbrow. Provenance per row: 446 from the wiki's `Infobox Construction`, 31 from the wiki room
tables, 5 from rsprox captures, 35 computed from the per-material rate, and 10 cosmetic unlocks at
0. Of the 84 pieces where a capture and the wiki could be compared directly, 79 agree exactly.

The per-material rates (wiki, and consistent with 215 of the 232 cross-checkable rows) are: plank
29, oak 60, teak 90, mahogany 140, soft clay 10, bolt of cloth 15, steel bar 20, limestone brick
20, gold leaf 300, marble block 500, magic stone 1,000, condensed gold 894.4. They are only an
approximation — a wooden larder and a shuttered window both cost 8 planks and 8 nails but give 226
and 228 — so the table is per-item and the rates are the last-resort fallback.

Two values where the captures overrule the wiki:

| Furniture | Wiki | Captured | Samples |
|---|---|---|---|
| Wooden larder | 228 | **226** | 105 |
| Crude wooden chair | 57 (infobox) | **58** | 5, and the wiki's own table says 58 |

When harvesting XP from recordings, exclude worlds whose `activity` starts with `Leagues` or
`Grid Master` — those carry XP multipliers and produce clean multiples of the real value (an oak
larder reads 3,840 instead of 480).

## Known gaps

- House styles 8 (Twisted) and 9 (Hosidius) have no jingle; `jingle.poh_taverly` belongs to no
  style we expose. Whether the jingle keys off style or location is still unproven — every captured
  house entry was a Rimmington starter house, where both are 1.
- The 8th argument of `poh_viewer_setroom` (`int2` in the rev-243 signature) is sent as a door mask
  by the live server and never read by the client; we send 0.
- Four guard-room pieces (skeleton guard, hobgoblin guard, huge spider, troll guard) show captured
  values of 223/316/447/1000 against the wiki's 22/48/81/95, but each has a single observation and
  they are bought with coins, so there is no material consumption to anchor the attribution. The
  wiki values are what the table ships.
- `construction_house_style:template_index` was matched to the map templates by their walls: 10 is
  Civitas and 11 is Canifis.
- Not built yet: the throne room's lever, challenge mode, floor cage and trapdoor; the cage doors in
  the oubliette; fights in the combat ring; scrying through the pool or the nexus; the nexus's
  "Boat" teleport, which needs Sailing.
- The costume room does not ask for a bank PIN.
- Pets in the arena of the menagerie do not fight, pets that roam the house can only be picked up, and
  the pet feeder does nothing for a kitten.
- The undead combat dummies do not count as a slayer task.
- The oak lectern (`loc.poh_lectern_1`) offers the four tablets of the eagle lectern. The wiki lists
  only enchant sapphire and Varrock for it, but the cache has no list of its own for that.
- The jewellery box takes everyone to the Fortis Colosseum. It should need the Hero title, which can't
  be earned yet.
- The host can send all guests out, but not a single one, and can't lock the house.
- A second menagerie, costume room, portal nexus or achievement gallery offers to move the
  existing room. Indoor and outdoor menageries count as the same room; furniture is remapped by
  hotspot when a door hotspot swaps the type.
- Texts nothing could confirm are marked `UNVERIFIED` in the code.
- The trophy hall, bookcase, scrying pool and house board all have recordings in the archive (see
  `poh-search.json`) but have not been checked against our implementation yet.
