## TODO
- Explain types' computeIdentityHash.
- Nested EnumTypes in EnumProvider. Due to type-erasure, it is extremely tedious
to even begin to try and make the inner EnumTypes type-safe (checked during
boot-up). For now, we will just trust that the developers are careful (BAD!),
but solely because the other choice is to load them via reflection and try to
do comparisons that way, which may have a significant impact in future
scalability when it comes to boot-up performance.
- InvTransactions uses a cached singleton. It would become annoying for coders
to have to constantly get access to the required "lookup" maps in order to
perform an inv transaction. We willfully allow this antipattern for ease-of-use.
- Private type reference subclasses not allowed. Must be internal or public.
- .local in symbols directory being loaded by default and overrides any possible
colliding symbols from the root symbols.
- All game-related randoms should be generated through `GameRandom` functions.
- The great teleport/telejump tragedy of 24' where we had to choose between
anti-patterns that would blow a huge hit to testability or jeopardizing
user-friendliness by requiring the what-should-be simple teleport functions to
take a [CollisionFlagMap] instance arg. We went with the latter. The biggest
weakness of this approach is increasing the barrier-to-entry when a developer
wants to perform simple tasks. Teleporting _should_ be a simple task, but alas,
if we want to emulate core mechanics, teleporting needs to _instantly_ update
the collision flag map. We weighed our options from using singletons of the
collision map, to passing the collision map to each player/npc, to having a pub
sub system strictly for map changes - though at that point it'd be practically
the same thing as passing the game map pointer to the entities in question.
The solution of taking in the collision flag map as an arg is something that
will, *eventually*, solve itself by way of adding API-friendly wrapper classes
for systems such as "fade out" teleports, teleporting after interacting with a
loc, and so on. Though admittedly, it's a cumbersome ask for beginners to have
to deal with until those systems are in place.
- Decision to not make ClientScript arguments type-safe. Just not worth it,
especially if you consider that the arguments would have to be converted to
their primitive form dynamically during runtime.
- `delay` functions, AKA `p_delay`, do _not_ follow the "official" convention.
This means that calling `delay(1)` will delay the player by 1 tick, not 2.
`delay(0)` will not delay the player at all.
- Mention the purpose of each api submodule (in a README within api module).
- Inconsistency in OpLocHandler debug message vs. LocUInteractions debug
message. This comes down to the packet handler not having the detailed view of
the multiloc based on the player's vars. Meanwhile, OpLocU (as well as OpNpcU)
are handled at the "content-level" due to how they were changed from being
individual packets. The content-level scripts are exposed to the "visual" type
for these entities.
- Tests that involve obj transactions ([org.rsmod.objtx]) are not thread-safe
and the test class should be marked with `@Execution(ExecutionMode.SAME_THREAD)`
- `LocRegistry.findAll(zoneKey)` performed within a region's zone will not
return locs that did not originally belong to the copied normal zone. This is
intentional by design to prevent inconsistencies and unexpected behavior. This
scenario is rare but can occur under specific conditions - when a loc's angle,
dimensions, and the requested region rotation cause it to shift into an
unexpected region zone. This is an extremely niche case.
- Similarly, `findAll` performed in a region will skip any locs that have
shifted into a different zone.
- Any interaction on locs in region areas that are outside the region's working
area are discarded/ignored.
- If multiple zones in a region are copies of the same zone,
`Region.normal[...]` will resolve to the last one of these registered zones.
Since regions register zones column by column, from bottom to top, this means
the zone closest to the north-east boundary takes precedence.
- Zone update processing occurs in a fixed order, from the bottom-left build
area zone to the top-right zone. This means all `ZoneProt` updates are sent in
a predictable order, rather than in the order the updates occurred. For
example, if `zone(0, 1, 0)` receives a `soundarea` update first and
`zone(0, 0, 0)` receives one afterward, the latter will still be sent first due
to fixed iteration order; whereas the official game would send `zone(0, 1, 0)`
first since it was the earliest update.

## Quest list availability

OSRS lists the full official quest catalogue. This server hides quests without a
server-side implementation and limits the quest-count and quest-point maxima to
implemented quests, so the displayed totals track playable content.

## Level-up popups

`LevelUpScript` sets `varbit.busy` while `levelup_display` is open and clears
it through the interface close hook. Keep cleanup tied to the interface,
not the suspended dialogue: walking or a hit can cancel that dialogue.
Disabled popups do not set the flag.

## Treasure Trails

- Clue targets that move with quest progress (`[proc,script6657]`) switch on
quest completion, not the mid-quest var values the client checks (e.g.
`%sote >= 192`), because quest progress here lives in the quest stage map
rather than the Jagex quest varbits. Eluned, Jardric, Radimus Erkle and the
whirlpool cavern therefore move once the quest is completed (or counted as
completed by the quest-requirements mode), slightly later than in OSRS.
- Per-tier completion counts use custom `varp.trail_completed_<tier>`. The
Jagex `*_clues_completed_deprecated` varbits do not count the tier they are
named after (packet captures show a medium casket incrementing
`hard_clues_completed_deprecated`), so they are not reused.
- Casket rewards go into the inventory (overflow to the floor) as the casket
opens. OSRS moves them when the reward screen closes; `inv.trail_rewardinv`
is temporary, so delivering on close could lose them on a disconnect. The
reward screen shows a copy, with noted rewards displayed unnoted.
- Picking up scroll boxes past the tier cap is refused. OSRS takes the stack
and destroys the excess ("Some of your Scroll Boxes were destroyed...").
- A beginner trail's state survives dropping the clue; only opening a scroll
box starts a fresh trail. Steps are rolled uniformly from the tier's pool.
- Not yet confirmed by a capture, so worded or tuned by guess: the strange
device temperature bands (`enum.trail_hotcold_temperatures`, copied from the
X Marks the Spot orb) and its "Nothing interesting happens." fallback; the
4-tile emote radius; Uri spawning one tile south for 100 ticks without his
spawn sound (synth 1930 has no symbol here); the "Check steps" message; and
the dig / npc / Reldo hand-over lines. Verified from captures: reading,
scroll box opening, the npc "has given you another clue scroll!" box, Uri's
dialogue, and the casket completion messages and jingle.

## Types
```
engine
    └─ game
        └─ type
```
#### <u>_Internal `id` field_</u>
```kotlin
class ItemServerType(internal var id: Int?)
```
There was a conscious decision to allow for configuration types' "id" to be
mutable, and nullable.
#### What problem does this solve?
- Type-safety:
  - For years, frameworks used magic numbers for config types, whether it was
    for worn obj conditions, or to define a rewards table. This comes with
    obvious flaws (see [magic-numbers]). With time people moved onto static
    classes that held each individual id with a reasonably-named field. Again,
    this still comes with its problems. For example, you are still able to
    compare an obj to a constant that's not an obj:
    `if (player.righthand == Spotanims.iron_arrow_projectile)`.
- Consistency between references and configs in cache:
  - Another major flaw with the traditional approach, is that there was never a
    feasible way to make sure all references actually exist in the game cache.
    As the developer, you just had to trust that these constants were up-to-date
    and their naming stayed 100% true to what they originally meant to
    represent.
- Creating custom config types:
  - TODO:
#### What are the pros and cons?
- Cons
  - Can be abused and the `id` may not be accurate after runtime if a developer
    sees fit to modify it.
  - TODO:
- Pros
  - TODO:

## Account save snapshots

`AccountManager.save` requests capture at the end-of-tick gameplay boundary. Persistent
varps, serialized attributes, inventories, stats, identity and world type are detached
before background SQL runs. `CharacterDataStage.Pipeline.capture` must return a
`CharacterDataStage.Save` that consumes captured values, never the live player.

Mutations during an in-flight autosave remain dirty for a subsequent snapshot. Retries
consume the same snapshot before newer requests. Shutdown drains an interrupted batch
before queued requests, retaining each request until it succeeds or reports failure.

`AccountManager.saveExchange` stores both sides of a trade in one transaction. If it keeps
failing, only the newest snapshot of each character is held until it can be saved. While too
many are waiting, new trades are refused and open ones are cancelled at the final accept,
which OSRS has no equivalent message for.

## Group Ironman trading

OSRS lets Group Ironmen trade members of their own group. This server does not track group
membership yet, so it cannot tell who shares a group and deliberately blocks every trade
with a Group Ironman, including between two of them.

## Player timer phases

Soft timers normally run before interactions. `softTimer(..., afterInteractions = true)`
opts a timer into the pass immediately after player interactions. Foundry work uses this
phase so a tool re-click can affect the work consumed on that same tick. Rescheduling
moves a timer between phases; clearing it removes either registration.

Global effects tied to player work use `StartCycle`, before the map clock advances,
so their animations and sounds share the player's work tick.

## Foundry item safety

`PlayerDeathPreDropHook` runs before carried items are captured for death drops,
including administrator deaths that bypass drops. Foundry stores the preform here,
before a grave or ground stack can claim it. Equipment replacements store displaced
preforms after the equipment transaction commits. Teleport validation does not
store a preform; a successful coordinate change does.

Sword hand-in and ore-pack conversion use all-or-nothing inventory transactions.
Failed payment leaves the sword, commission and reward state unchanged. Coins go
to the bank first, then inventory if necessary; Ultimate Ironmen use inventory only.

[magic-numbers]: https://en.wikipedia.org/wiki/Magic_number_(programming)

## Pirate's Treasure

Built from the OSRS wiki transcript and RSProx captures of Luthas's banana job (rev 239),
the Falador park gardener (rev 235) and Hector's chest (rev 232). Known differences:

- Karamjan rum only gets taken by the Musa Point customs officer. It does not break on a
  teleport: every move (stairs, ships, spells) goes through the same `telejump` validation,
  so there is no hook that fires only for magic teleports. The other Karamja exits the wiki
  lists (charter ships, Shilo cart, gnome glider, Lady of the Waves, Mor Ul Rek) do not check
  for rum either.
- The customs officer has no Ring of Charos(a) charm options and no Karamja gloves discount.
  Her "Pay-Fare" option with rum in the pack confiscates it and does not sail; how live OSRS
  handles that case is not documented.
- The quest journal text is written from the quest's steps; no capture of the live journal
  was available. The rum smuggling lines keep the phrases RuneLite's Quest Helper reads to
  sync ("I need to go to", "I have taken employment", "I have hidden my", "the crate has been
  shipped", "I have taken a job at", "I should take it to", "I seem to have lost it.").
- Hector's chest uses up the key when it opens. The live drop trick that yields extra
  pirate messages is not reproduced: once opened, "Open" says the chest is locked, and only
  using a key on it during the key stage opens it again.
- The gardener leaves once his digger is more than 12 tiles away or after 500 ticks, instead
  of exactly when the player leaves the park.
- Messages with no source, written to match nearby ones: "You don't have any bananas." when
  filling the crate with none, "You don't have enough inventory space to do that." when the
  casket, the dig or Wydin's crate needs a free slot, the "Do you want to take a banana?"
  prompt and "You take a banana." at Wydin's crate, and "Why would I want to do that?" for
  rum used on the crate before Luthas hires you. "There is also some rum stashed in here too."
  is sent as a game message like the other crate search lines (the wiki shows a box).
- Taking the white apron in Gerrant's shop is an ordinary ground item pickup, without the
  "freshly starched" message.
- Chathead expressions for Frank, Luthas, Wydin and the customs officer are chosen by hand.

## Shield of Arrav

Built from the OSRS wiki transcripts and RSProx captures of a Black Arm run (rev 227), a
finished Black Arm player at the doors and NPCs (rev 232) and a Leagues auto-completion
(rev 237). No capture of the Phoenix route exists. Known differences:

- The quest needs a partner from the other gang. On this single-player server that partner is
  NotArrav, Arrav wearing odd spectacles (with their fake moustache). He uses `multivar` on the
  gang varps, so a player only sees him where they need the other gang's item: on the road
  north of the Varrock south gate while a Black Arm player is on the crossbow task (weapon
  store key, 500 coins), and in the Varrock Museum after the curator step for either gang's
  certificate swap (500 coins for Black Arm, 1,000 for Phoenix, plus one of the player's two
  spare halves, as with a real partner). Both gangs spend 1,000 coins. He sells only while
  the player has none of that item (bank and worn included) and no full certificate, and he
  is gone once the quest is complete. While a player who needs him is within 6 tiles he calls
  out to them by name ("Psst! Over here, [name]!") every 30 ticks.
- Using a quest item on another player ("Drop your key for ... to take?") is not implemented.
- The Phoenix-side values of `phoenixgang` come from the cache and Quest Helper, not a
  capture: Straven's task sets 8 (Jonny becomes attackable), showing the report sets 9
  (Jonny disappears for that player) and King Roald sets 10. The tick each is set on, Jonny's
  fight and the Phoenix chest are not captured. The chest opens for 2 ticks like the Black
  Arm cupboard.
- The Phoenix door and the weapons depot door have no open-door loc in the cache, and rev 227
  shows no door change for the depot. They use a custom `phoenixdoor_open` (the same model).
  All three gang doors stay open a tick longer than the Black Arm door's 2 ticks in rev 232
  (and one more when the player opens them from beside the door), because the player is
  stepped through a tick after the door opens.
- The Varrock Museum's information clerk and two guards wandered; they now stand still
  facing the way they do in capture 1710.
- The Black Arm hideout stairs land the player where capture 1710 does; the generic
  auto-travel landing put them next to the stairs, out of reach of the cupboard.
- Paying Charlie for the Phoenix Gang's location does not lock the player out of the Phoenix
  route. The wiki's journal implies it does, but no dialogue for that case is documented.
- `weaponsmaster_vis` was spawned on the same tile as `weaponsmaster` in the map data; the
  extra spawn is removed so the weaponsmaster can disappear for a player who killed him.
- The intel report is shown to Straven and kept, not handed over.
- Messages with no source, written to match nearby ones: "You search the bookcase but find
  nothing of interest." away from the quest, the inventory-full lines at the curator, King
  Roald, Straven, NotArrav and the bookcase, Charlie's "Oh wait. I haven't got enough,
  sorry." when the player can't pay him, "You can't attack Jonny the Beard." and "The door is
  locked." for the Phoenix door when Straven isn't next to it.
- The book's page breaks are chosen by hand to fill the six pages the wiki shows.
- The certificate, intel report and broken shield have no Read or Inspect text; those ops
  still give the default message.
- The curator only has the Shield of Arrav, treasure and medallion topics; Bone Voyage and
  Fossil Island topics come with those quests. King Roald only has the Shield of Arrav and
  lamp topics. Baraek has no Ring of Charos(a) or Treasure Trail dialogue.
- Chathead expressions are chosen by hand.

## Warriors' Guild basement entry

OSRS takes ten tokens on the final approach step. This server takes them on the
crossing so an interrupted approach does not cost tokens.

## Shooting star tablet

Unlike OSRS, this server offers a custom tablet to reach the active shooting star
as a travel convenience. It uses Standard teleport restrictions, not an exemption
from Wilderness level limits or Tele Block.

## Charter fare quest policy

Charter fares apply the Cabin Fever discount through the configured quest-requirements
policy. `assume-completed` therefore grants the discount without saved quest completion,
whereas OSRS requires the quest to be completed. This deliberately keeps discounts
consistent with the same policy used for destination access. `respect-progress` checks
saved completion; `virtual-completions` also accepts the configured virtual completion.

## Wintertodt timing models

Packet-log-derived combat timings that are approximations rather than proven exact formulas:

- Standard cold attack: per-session 5-tick grid (round start, or `entryTick + 2` when joining
  mid-round); each grid tick rolls `1/4` attempt chance (`0.2493` across 8,549 eligible slots
  in the v243.1 captures) and `energy / 3500` gate, with a 10-tick per-player re-hit cooldown.
  Message on warning tick, damage on the next tick.
- Special attacks: round-start 5-tick grid; attempt chance `9/20` and gate
  `1 - energy / 3500`. The v243.1 captures fit `0.4522 ± 0.008`, so `9/20` (0.45) is an
  empirical approximation (4/9 = 0.4444 and 5/11 = 0.4545 are statistically indistinguishable).
  Subtype weights are the verified `18:7:7` split of 32 (light/heavy/pyro).
- Area attacks: per-session 20-tick timer with a `2/5` cast roll and arbitrary mod-20 phase.
  A broad mod-4 phase bias appears in some worlds, but genuine non-mod-4 tracks are present
  in captures, so no phase restriction is forced.
- Fire streams: 2-tick cadence, 6-tick arrival drain (`-5` energy), suppressed while the
  paired pyromancer is down. First lighting of a round schedules the first stream `8..12`
  ticks after the lit state; after a brazier is extinguished or broken by an attack, the
  restart timer is anchored to the extinguish/break tick with an observed `11..16` tick
  distribution weighted `[1,2,2,2,2,1]/10`, surviving fix -> unlit -> lit. Healing a downed
  pyromancer resumes on the next existing 2-tick parity tick. Capture-level loc/lit tick
  jitter makes the underlying server roll expression uncertain.
- Sub-50 Firemaking door refusal uses Ignisia's verified statement-box line ("You require at
  least 50 Firemaking to take on the Wintertodt.") and the crate-tool take/refusal/space lines
  follow the unfinished-potion crate wording captured in-game; neither path was exercised in the
  Wintertodt packet captures.
- Warmth-saving items follow the Wiki and item transcripts rather than packet captures: a worn
  ring of life saves at warmth strictly below 10% by teleporting to the respawn point and being
  consumed; a worn Phoenix necklace triggers at 20% or less, restores 30% warmth (300 units) and
  is consumed; a worn Defence cape or max cape saves below 10% without being consumed (message
  "Your cape saves you.") while the `rol_toggle` varbit is 0.
- Lunar Heal Other converts warmth at 100 warmth units per Hitpoint (full warmth is 10
  Hitpoints-equivalent). A cast transfers up to 75% of the caster's current Hitpoints, capped
  to the target's missing Hitpoints (or missing warmth rounded up to whole Hitpoints), costs
  that amount from the caster and restores the same amount to the target; it requires at least
  11% of the caster's maximum Hitpoints, Accept Aid on the target, and a 10-tile range. The
  v243.1 captures contain no Heal Other casts, so these details rest on the Wiki rather than
  captured packets.
- Escape crystal auto-activation (armed via `teleport_crystal_afk_mode`) fires on Wintertodt
  cold damage after the configured inactivity delay (default 180s, range 2–300s) or immediately
  within 10 ticks of login; it never fires while the player has a route, and if a qualifying
  hit lands during movement it fires once movement stops. Any incoming game message except
  idle and map-build-complete resets the inactivity cycle. Worn crystals configured with
  `teleport_crystal_rol` save below 10% warmth like a ring of life. The `Auto-afk` item label
  is cache-defined, but the toggle/configure dialogue wording follows the Wiki transcript,
  and queued stop-movement activation rests on the Wiki rather than v243.1 captures.
