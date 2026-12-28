package org.rsmod.api.death

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.config.refs.params
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.SupplyItems
import org.rsmod.api.player.hook.GroundItemDropContext
import org.rsmod.api.player.hook.GroundItemDropResolver
import org.rsmod.api.player.hook.GroundItemDropSource
import org.rsmod.api.player.output.mes
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.obj.Obj
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid

@Singleton
public class PlayerDeathDrops
@Inject
constructor(
    private val mapClock: MapClock,
    private val objRepo: ObjRepository,
    private val marketPrices: MarketPrices,
    private val groundItemDrops: GroundItemDropResolver,
    private val graveHooks: Set<PlayerGraveHook>,
    private val config: ServerConfig,
    private val lostItemHooks: Set<PlayerDeathLostItemHook> = emptySet(),
) {
    public fun selectDrops(
        player: Player,
        context: PlayerDeathContext,
        handling: PlayerDeathHandling,
    ): DeathDropResult =
        expandLostUntradeables(
            player,
            selectDrops(
                carried = sortedCarriedObjs(player),
                rules = DeathDropRules(isUIM = context.isUIM, isPvpDeath = context.isPvpDeath),
                handling = handling,
            ),
            handling,
        )

    public fun selectDrops(
        carried: List<InvObj>,
        rules: DeathDropRules,
        handling: PlayerDeathHandling,
    ): DeathDropResult {
        val allCarried = carried.sortedByDescending { marketPriceSingle(it) }

        if (rules.isUIM) {
            return selectUimDrops(allCarried, handling, rules)
        }

        val slotlessKept = allCarried.filter { isSlotlessKept(it, rules) }
        val neverKept = allCarried.filter { isNeverKeptInternal(it, rules) }
        val normal = allCarried - slotlessKept.toSet() - neverKept.toSet()

        if (handling.untradeableHandling == UntradeableHandling.KEEP) {
            return selectInstanceDrops(slotlessKept, normal, handling)
        }

        val keptNormal = normal.take(handling.keepCount)
        val lost = normal.drop(handling.keepCount).filterNot { handling.deleteSupplies && isDeletedSupply(it) }

        val (supply, lostRemainder) = if (handling.supplyPile) {
            lost.partition { isSupplyPileItem(it) }
        } else {
            emptyList<InvObj>() to lost
        }

        val (lostUntradeable, lostTradeable) = lostRemainder.partition { isUntradeable(it) }

        val coinsForKiller = if (handling.untradeableHandling == UntradeableHandling.COINS) {
            lostUntradeable.sumOf { untradeableConversionValue(it) }
        } else 0L

        return DeathDropResult(
            kept = slotlessKept + keptNormal,
            supplyPile = supply,
            lostTradeable = lostTradeable,
            lostUntradeable = lostUntradeable,
            coinsForKiller = coinsForKiller,
        )
    }

    public data class DeathDropRules(
        val isUIM: Boolean = false,
        val isPvpDeath: Boolean = false,
    )

    private fun selectInstanceDrops(
        slotlessKept: List<InvObj>,
        normal: List<InvObj>,
        handling: PlayerDeathHandling,
    ): DeathDropResult {
        val (untradeablesKept, tradeables) = normal.partition { isUntradeable(it) }
        val keptTradeables = tradeables.take(handling.keepCount)
        val lostTradeables = tradeables.drop(handling.keepCount)
        return DeathDropResult(
            kept = slotlessKept + untradeablesKept + keptTradeables,
            supplyPile = emptyList(),
            lostTradeable = lostTradeables,
            lostUntradeable = emptyList(),
            coinsForKiller = 0L,
        )
    }

    private fun selectUimDrops(
        allCarried: List<InvObj>,
        handling: PlayerDeathHandling,
        rules: DeathDropRules,
    ): DeathDropResult {
        val slotlessKept = allCarried.filter { isSlotlessKept(it, rules) }
        val neverKept = allCarried.filter { isNeverKeptInternal(it, rules) }
        val rest = allCarried - slotlessKept.toSet() - neverKept.toSet()

        val (supply, remaining) = if (handling.supplyPile) {
            rest.partition { isSupplyPileItem(it) }
        } else {
            emptyList<InvObj>() to rest
        }

        return DeathDropResult(
            kept = slotlessKept,
            supplyPile = supply,
            lostTradeable = remaining,
            lostUntradeable = emptyList(),
            coinsForKiller = 0L,
        )
    }

    public fun withLost(result: DeathDropResult, items: List<InvObj>): DeathDropResult {
        if (items.isEmpty()) {
            return result
        }
        val (untradeable, tradeable) = items.partition { isUntradeable(it) }
        return result.copy(
            lostTradeable = result.lostTradeable + tradeable,
            lostUntradeable = result.lostUntradeable + untradeable,
        )
    }

    public fun spawnRemains(coords: CoordGrid, handling: PlayerDeathHandling) {
        val obj = Obj.fromServer(mapClock, coords, InvObj(BONES_OBJ, 1))
        objRepo.add(obj, handling.dropDuration, handling.revealDelay)
    }

    public fun applyDrops(
        player: Player,
        result: DeathDropResult,
        handling: PlayerDeathHandling,
        coords: CoordGrid,
    ) {
        val unpacked = expandLostUntradeables(player, result, handling)
        val lost =
            expandLost(
                player,
                when (handling.untradeableHandling) {
                    UntradeableHandling.DROP -> unpacked.lostTradeable + unpacked.lostUntradeable
                    else -> unpacked.lostTradeable
                },
            )
        if (result.supplyPile.isNotEmpty()) {
            player.mes("Some supplies have been dropped where you died.")
        }
        val retrieval = handling.retrieval
        val dropped =
            retrieval?.store(player, lost) ?: storeInGrave(player, coords, handling, lost)
        val dropAt = handling.dropCoords ?: coords

        val kept =
            if (result.kept.size > player.inv.size) {
                retainWornOverflow(player.worn, result.kept, player.inv.size)
            } else {
                player.worn.fillNulls()
                result.kept
            }
        player.inv.fillNulls()
        for (slot in 0 until minOf(kept.size, player.inv.size)) {
            player.inv[slot] = kept[slot]
        }

        for (item in expandLost(player, result.supplyPile)) {
            dropItem(player, item, dropAt, handling, receiver = null)
        }

        for (item in dropped) {
            dropItem(player, item, dropAt, handling, handling.dropReceiver)
        }

        if (
            handling.untradeableHandling == UntradeableHandling.COINS && unpacked.coinsForKiller > 0
        ) {
            val count = unpacked.coinsForKiller.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            dropItem(player, InvObj(COINS_OBJ, count), dropAt, handling, handling.dropReceiver)
        }
    }

    private fun expandLostUntradeables(
        player: Player,
        result: DeathDropResult,
        handling: PlayerDeathHandling,
    ): DeathDropResult {
        if (result.lostUntradeable.isEmpty()) {
            return result
        }
        val expanded = expandLost(player, result.lostUntradeable)
        if (expanded == result.lostUntradeable) {
            return result
        }
        val (lostUntradeable, unpackedTradeable) = expanded.partition { isUntradeable(it) }
        val coinsForKiller =
            if (handling.untradeableHandling == UntradeableHandling.COINS) {
                lostUntradeable.sumOf { untradeableConversionValue(it) }
            } else {
                result.coinsForKiller
            }
        return result.copy(
            lostTradeable = result.lostTradeable + unpackedTradeable,
            lostUntradeable = lostUntradeable,
            coinsForKiller = coinsForKiller,
        )
    }

    private fun storeInGrave(
        player: Player,
        coords: CoordGrid,
        handling: PlayerDeathHandling,
        lost: List<InvObj>,
    ): List<InvObj> {
        if (!config.gameplay.gravestones.enabled) {
            return lost
        }
        val grave = handling.grave ?: return lost
        val hook = graveHooks.firstOrNull() ?: return lost
        // Called with nothing lost too: a death still prunes an existing grave.
        return hook.store(player, coords, grave, lost)
    }

    private fun expandLost(player: Player, items: List<InvObj>): List<InvObj> =
        items.flatMap { item ->
            lostItemHooks.firstNotNullOfOrNull { it.expandLost(player, item) } ?: listOf(item)
        }

    private fun dropItem(
        player: Player,
        item: InvObj,
        coords: CoordGrid,
        handling: PlayerDeathHandling,
        receiver: Player?,
    ) {
        val type = getInvObj(item)
        val dropParams =
            groundItemDrops.resolve(
                GroundItemDropContext(
                    player = player,
                    type = type,
                    coords = coords,
                    source = GroundItemDropSource.Death,
                    receiver = receiver,
                ),
                duration = handling.dropDuration,
                reveal = handling.revealDelay,
            )

        val effectiveReceiver =
            when {
                dropParams.ownerOnly -> player
                else -> receiver
            }

        val obj =
            when {
                effectiveReceiver != null && effectiveReceiver !== player ->
                    Obj.fromPvp(effectiveReceiver, player, item, coords)
                effectiveReceiver != null -> Obj.fromOwner(effectiveReceiver, coords, item)
                else -> Obj.fromServer(mapClock, coords, item)
            }
        objRepo.add(obj, dropParams.duration, dropParams.reveal)
    }

    private fun retainWornOverflow(
        worn: Inventory,
        items: List<InvObj>,
        inventorySize: Int,
    ): List<InvObj> {
        val kept = items.toMutableList()
        val reserved = BooleanArray(worn.size)
        // UNVERIFIED: Which equipped items stay equipped when kept items overflow (guess).
        for (index in kept.indices.reversed()) {
            val item = kept[index]
            val slot = worn.indices.firstOrNull { !reserved[it] && worn[it] === item } ?: continue
            reserved[slot] = true
            kept.removeAt(index)
            if (kept.size == inventorySize) {
                break
            }
        }

        for (slot in worn.indices) {
            if (!reserved[slot] && worn[slot] != null) {
                worn[slot] = null
            }
        }
        return kept
    }

    private fun sortedCarriedObjs(player: Player): List<InvObj> =
        (player.inv.filterNotNull { true } + player.worn.filterNotNull { true })
            .sortedByDescending { marketPriceSingle(it) }

    private fun isSlotlessKept(obj: InvObj, rules: DeathDropRules): Boolean {
        val type = getInvObj(obj)
        if (type.param(params.bond_item)) return true
        if (!rules.isPvpDeath) {
            if (type.param(params.death_always_kept)) return true
            if (type.param(params.death_auto_protected)) return true
        }
        return false
    }

    public fun isNeverKept(obj: InvObj, rules: DeathDropRules): Boolean = isNeverKeptInternal(obj, rules)

    private fun isNeverKeptInternal(obj: InvObj, rules: DeathDropRules): Boolean {
        val type = getInvObj(obj)
        if (type.param(params.death_never_kept)) return true
        if (rules.isPvpDeath && isRunePouch(type.internalName)) return true
        return false
    }

    private fun isRunePouch(internalName: String): Boolean =
        internalName.startsWith("rune_pouch") || internalName.startsWith("bh_rune_pouch") ||
            internalName.startsWith("divine_rune_pouch")

    // In the Wilderness and on PvP worlds "food, potions, and phoenix necklaces cannot be sent to a
    // grave or dropped, and are instead deleted".
    private fun isDeletedSupply(obj: InvObj): Boolean {
        val type = getInvObj(obj)
        return SupplyItems.isFoodOrPotion(type) || type.isType(PHOENIX_NECKLACE)
    }

    private fun isSupplyPileItem(obj: InvObj): Boolean {
        return SupplyItems.isFoodOrPotion(getInvObj(obj))
    }

    private fun isUntradeable(obj: InvObj): Boolean = !getInvObj(obj).tradeable

    private fun marketPriceSingle(obj: InvObj): Long = effectiveDeathValue(getInvObj(obj))

    private fun effectiveDeathValue(type: dev.openrune.types.ItemServerType): Long =
        (marketPrices[type] ?: type.cost).toLong().coerceAtLeast(1)

    private fun untradeableConversionValue(obj: InvObj): Long {
        val type = getInvObj(obj)
        val override = type.paramOrNull(params.death_pvp_coin_value)
        if (override != null && override > 0) return override.toLong()
        return (marketPrices[type] ?: type.cost).toLong()
    }

    public data class DeathDropResult(
        val kept: List<InvObj>,
        val supplyPile: List<InvObj>,
        val lostTradeable: List<InvObj>,
        val lostUntradeable: List<InvObj>,
        val coinsForKiller: Long,
    )

    public companion object {
        public const val DROP_DURATION_STANDARD: Int = 6000
        public const val DROP_DURATION_PVP: Int = 500
        public const val DROP_DURATION_PVP_EXTERNAL: Int = 6100
        public const val DROP_DURATION_REVENANT: Int = 6000
        public const val PVP_REVEAL_DELAY: Int = 100

        private const val COINS_OBJ = "obj.coins"
        private const val PHOENIX_NECKLACE = "obj.jewl_necklace_of_phoenix"
        private const val BONES_OBJ = "obj.bones"

        public fun standardKeepCount(hasProtectItem: Boolean): Int = if (hasProtectItem) 4 else 3

        public fun wildernessKeepCount(isSkulled: Boolean, hasProtectItem: Boolean): Int {
            val base = if (isSkulled) 0 else 3
            return if (hasProtectItem) base + 1 else base
        }

        public fun ultimateIronmanPile(
            player: Player,
            dropCoords: CoordGrid? = null,
        ): PlayerDeathHandling =
            PlayerDeathHandling(
                keepCount = 0,
                dropReceiver = player,
                dropDuration = DROP_DURATION_STANDARD,
                revealDelay = Int.MAX_VALUE,
                supplyPile = false,
                untradeableHandling = UntradeableHandling.DROP,
                dropCoords = dropCoords,
            )
    }
}
