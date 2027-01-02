# Item mutation coverage report

Inspection date: 2027-01-02. Status is for the analytics provenance tracker introduced with this work.

Legend:

- **TRACKED** — the tracker records the mutation
- **NOT TRACKED** — possession-neutral or non-item (documented)
- **NEEDS INVESTIGATION** — remaining gap or ambiguous path

## Item model

| Piece | Class | Path |
|---|---|---|
| Definition | `ItemServerType` | `or-cache/.../ItemServerType.kt` |
| Slot instance | `InvObj` (`id`, `count`, `vars`) | `engine/game/.../inv/InvObj.kt` |
| Ground instance | `Obj` / `ObjEntity` (no `vars`) | `engine/game/.../obj/Obj.kt` |
| Container | `Inventory` | `engine/game/.../inv/Inventory.kt` |
| Transactions | `InvTransactions` / `engine/objtx` | commit via `TransactionResultList.commitAll` |
| Change event | `PlayerInvChangedEvent` | `api/invtx/.../PlayerInvChangedEvent.kt` |

Noted/unnoted uses `certlink` and changes obj id. Provenance treats that as a transform (one id lost, the other gained).

## Containers discovered

### Persistent player inventories (`InvScope.Perm`)

| Inv | Role | Tracker |
|---|---|---|
| `inv.inv` | Backpack | TRACKED via `PlayerInvChangedEvent` |
| `inv.worn` | Equipment | TRACKED |
| `inv.bank` | Bank | TRACKED |
| `inv.tradeoffer` | Trade offer | TRACKED (same-owner move) |
| `inv.gravestone` | Gravestone | TRACKED |
| `inv.death_permanent` | Death's Office | TRACKED |
| `inv.trail_stash` | STASH | TRACKED |
| `inv.tackle_box` | Tackle box | TRACKED |
| Hunter / mixology pouches and stations | Storage | TRACKED when they are inventories |
| POH servant / costume / menagerie | Storage | TRACKED when inventories |
| ToA / Vorkath / Moons retrieval | Storage | TRACKED |

`TrackingScript.snapshotInventory` also spools `INVENTORY_SNAPSHOT` for every `InvScope.Perm` inventory on logout and every 500 cycles.

### Temporary / display inventories

Tracked when a transaction mutates them. Display-only invs (skill guides, GE price guides, collection transmit, spawn search results, costume display) are **NOT TRACKED** as possession.

### Shared shops

`Shops.toInventory` — **TRACKED** through shop buy/sell transactions and `PlayerShopEvents`. Restock is world stock, **NOT TRACKED** as player provenance.

### Ground items

`ObjRepository` + `ObjRegistry` — **TRACKED** on add, delete, despawn, respawn.

### Virtual storage (not slot arrays)

Hook-based stores report from `PlayerItemStorage.storeIncoming` / `removeFromStorage`. Stores that mutate varbits or attrs outside that path report from one method on the store itself. Container ids are `virt:{characterId}:{store}`. Same-tick inventory deltas are paired by `ItemFlowCorrelator` into `ITEM_MOVE` (`VIRTUAL_DEPOSIT` / `VIRTUAL_WITHDRAWAL`).

| Storage | Authoritative methods | Container | Status |
|---|---|---|---|
| Coal bag | `PlayerItemStorage` hook; UI uses `CoalBag.addStored` / `removeStored` | `virt:{id}:coal_bag` | TRACKED |
| Plank sack | `PlayerItemStorage` hook; UI uses `PlankSack.add` / `remove` | `virt:{id}:plank_sack` | TRACKED |
| Fish barrel | `PlayerItemStorage` hook; UI uses `FishBarrel.deposit` / `withdraw` / `clear` | `virt:{id}:fish_barrel` | TRACKED |
| Gem bag | `PlayerItemStorage` hook; UI uses `ItemContainer.add` / `remove` | `virt:{id}:gem_bag` | TRACKED |
| Gem pouch / satchel / tote / sack | `PlayerItemStorage` hook; UI uses `ItemContainer.add` / `remove` | `virt:{id}:gem_pouch` etc. | TRACKED |
| Herb sack | `PlayerItemStorage` hook; UI uses `ItemContainer.add` / `remove` | `virt:{id}:herb_sack` / `herb_sack_silk` | TRACKED |
| Rune pouch / divine rune pouch | `RunePouch.add` / `remove` / `clearSlot`; `MagicRuneManager` pouch debit | `virt:{id}:rune_pouch` | TRACKED |
| Essence pouches | `EssencePouch.depositUpTo` / `removeStoredFromTier` / `clearStorage` | `virt:{id}:essence_pouch_small` etc. | TRACKED |
| Death coffer | `Player.deathCoffer` setter | `virt:{id}:death_coffer` | TRACKED |

Incoming intercepts (open coal bag, fish barrel, gem bag) credit the virt store without an inventory gain, so those credits record as creations into `virt:`. Death's Coffer sacrifice deletes the offered item and credits coins, so the item loss and coin credit are recorded separately.
| Mixology reagent pouch | `inv.mm_reagent_pouch` transactions | inventory, not virt | TRACKED via `PlayerInvChangedEvent` |

Reward gem bags (`obj.reward_gem_bag` and guild/star variants) are opened by `GemBagScript.openBag` as a transform of the bag item. They are not a persistent store.

### Not present as containers

Grand Exchange offers, looting bag inventory, seed vault — not implemented. **NOT TRACKED**.

## Authoritative mutation methods

All `api/invtx/.../InvTransactionExtensions.kt` unless noted.

| Method | Role | Status |
|---|---|---|
| `Player.invAdd` / `invAddAll` / `invAddOrDrop` | Insert / overflow to ground | TRACKED |
| `Player.invDel` / `invDelAll` | Delete / consume | TRACKED |
| `Player.invSwap` / `invTransfer` / `invMoveAll` | Move | TRACKED |
| `Player.invCompress` | Compact slots | NOT TRACKED (no quantity change) |
| `Player.invClear` | `fillNulls()` | TRACKED via `Inventory.fillNulls` |
| `Player.invTakeFee` | Coin sink | TRACKED |
| `Player.invConsume` / `invConsumeAndAdd` | Consume + produce | TRACKED |
| `ProtectedAccess.invReplace` / `invReplaceSlot` | Transform | TRACKED |
| `Inventory.fillNulls` | Clears a player-owned inventory | TRACKED |
| `Inventory.set` / direct slot writes | Bypass | NOT TRACKED until those paths become transactions |
| `CharacterInventoryApplier.apply` | Login restore | NOT TRACKED (must not count as creation) |
| `PlayerDeathDrops.applyDrops` | `fillNulls` then slot rewrite | `fillNulls` TRACKED; kept-item slot writes wait on transactions |
| Bank incinerate / fillers / placeholders | `bank[slot] = null` | NOT TRACKED until converted to transactions |
| `GauntletHolding.store` / `restore` | Direct copy plus `fillNulls` | `fillNulls` TRACKED; slot copies wait on transactions |
| `GauntletRespawnHook.respawnCoords` | `fillNulls` inv/worn | TRACKED |
| `ToaRewardChest.clear` | `fillNulls` | TRACKED |
| `ToaRetrieval.store` / `discard` | `fillNulls` plus kept-item slot writes | `fillNulls` TRACKED; slot writes wait on transactions |
| `TackleBoxDeath.empty` | Tackle box `fillNulls` | TRACKED |
| `GraveContents.storeStacked` | `fillNulls` then slot rewrite | `fillNulls` TRACKED; slot writes wait on transactions |
| Gravestone expire / retrieval `loseItems` | `fillNulls` | TRACKED |
| Charge / volume slot rewrites | Same id, vars change | NOT TRACKED (identity unchanged) |

## Ground, trade, shop, death, admin

| Path | Class.method | Status |
|---|---|---|
| Ground spawn | `ObjRepository.add` / `register` | TRACKED |
| Ground delete / pickup | `ObjRepository.del` | TRACKED |
| Ground despawn | `ObjRepository.processAddDurations` | TRACKED |
| Ground respawn | `ObjRepository.processDelDurations` | TRACKED |
| Player drop | `HeldInteractions.invDropSlot` | TRACKED (inv + ground) |
| Pickup / telegrab | `ObjTakePlugin` / `TelekineticGrab` | TRACKED |
| Trade complete | `TradeScript.completeTrade` | TRACKED (`TradeCompletedEvent` + inv deltas) |
| Shop buy/sell | `StandardCurrencyShopOperations` | TRACKED |
| Alchemy | `AlchemyScript.replaceWithCoins` | TRACKED |
| Eat / drink / craft / bury | content `invDel` / `invReplace` | TRACKED |
| NPC loot | `LootDelivery` / drop tables | TRACKED |
| Quest rewards | `Quest.grantItemRewards` | TRACKED |
| `::item` / spawn menu | `invAdd` | TRACKED as admin/create |
| Login load | `CharacterInventoryApplier` | NOT TRACKED |

## Activity events

| Event | Authoritative point | Status |
|---|---|---|
| `SLAYER_TASK` assign | `SlayerTaskManager.applyAssignedTask` | TRACKED |
| `SLAYER_TASK` complete | `SlayerTaskManager.completeTask` | TRACKED |
| `SLAYER_TASK` skip | `SlayerTaskManager.resetTask` | TRACKED |
| `SLAYER_TASK` block | `SlayerRewardTasks.confirmBlock` | TRACKED |
| `CLUE_OPEN` | `TrailFlow.read` | TRACKED |
| `CLUE_COMPLETE` | `TrailRewards.openCasket` | TRACKED |
| `TELEPORT` | `ProtectedAccess.telejump` / `teleport` | TRACKED |
| `INVENTORY_SNAPSHOT` | `TrackingScript.snapshotInventory` | TRACKED |

## Existing Central logs (pre-tracker)

`CentralActivityLogWriter` currently records held drop, held destroy, commands, login, logout only. Pickup, trade, shop, death, alchemy, bank, NPC loot were unlogged. The new tracker records those on the analytics pipeline. The old writer is kept for moderation attachments.

## Coverage gaps that remain

1. Direct slot assignments (`inv[slot] = ...`) until those paths become inventory transactions.
2. Charge-only `vars` updates.
3. Ground items dropping `vars`.
4. `ProtectedAccess.exactMove` and raw `PathingEntityCommon` teleports that skip `ProtectedAccess.telejump` / `teleport`.
5. Display-only inventories (spawn search, costume display, trail reward screen copies).
6. Login restore of inventories and varbits.

Provenance reconciliation against live inventories uses `INVENTORY_SNAPSHOT`. Virtual-store snapshots are not included; those stores are reconciled from the `virt:` delta stream.

## Hook rule

Tracking runs at the inventory and storage layers: committed transactions publish `PlayerInvChangedEvent`, `Inventory.fillNulls` records clears, and virtual stores report from `PlayerItemStorage` or the store's own add/remove method. Content does not wrap those mutations. Same-tick inventory, virtual storage, ground, and trade deltas are paired into transfers before they are spooled. Gameplay behaviour is unchanged. Capture never performs network I/O on the game thread.
