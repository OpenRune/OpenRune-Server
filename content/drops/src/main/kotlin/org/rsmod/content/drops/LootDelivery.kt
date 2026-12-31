package org.rsmod.content.drops

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Provider
import jakarta.inject.Singleton
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.config.constants
import org.rsmod.api.death.NpcDeathDropContext
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.resolveObj
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.events.LootItem
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.events.PlayerLootEvents
import org.rsmod.api.player.events.ReceivedLoot
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.map.CoordGrid

private const val LOC_LOOT_SOURCE = 3

/**
 * Hands rolled loot to a player and publishes [PlayerLootEvents] around it. Pets from any source go
 * to [PetRewards]. Npc sources also pass through the receive and consume hooks (bonecrusher, Gauntlet
 * shards). Npc and loc sources both reach the loot tracker; a loc registers itself as a tracker
 * source on every delivery, since nothing else tells the client the container was opened.
 *
 * [collectionLog] false leaves the log to the caller, for loot that can still be lost (Doom's pile).
 * Pets are logged either way, since they are given on the spot.
 *
 * [lootTracker] false leaves the tracker to the caller, for locs it lists under a name of their own
 * (the Rogues' Den safes).
 */
@Singleton
public class LootDelivery
@Inject
constructor(
    private val areaChecker: AreaChecker,
    private val objRepo: ObjRepository,
    private val random: GameRandom,
    private val pets: PetRewards,
    // Providers, because hook implementations can depend on LootDelivery (Gauntlet's shard hook).
    private val deathDropHooks: Provider<Set<NpcDeathDropHook>>,
    private val receiveHooks: Provider<Set<NpcDropReceiveHook>>,
    private val eventBus: EventBus,
) {
    private var locLootTrackerEventId: Int = 0

    public fun give(
        player: Player,
        source: LootSource,
        drops: List<DropRollItem>,
        destination: Inventory? = player.inv,
        coords: CoordGrid = player.coords,
        lootTrackerEventId: Int? = null,
        collectionLog: Boolean = true,
        lootTracker: Boolean = true,
    ): List<ReceivedLoot> =
        give(
            player,
            source,
            resolve(player, source, drops, destination),
            coords,
            lootTrackerEventId,
            collectionLog,
            lootTracker,
        )

    /** Gives [items] from [resolve], for callers that adjust the items before anyone else sees them. */
    public fun give(
        player: Player,
        source: LootSource,
        items: MutableList<LootItem>,
        coords: CoordGrid = player.coords,
        lootTrackerEventId: Int? = null,
        collectionLog: Boolean = true,
        lootTracker: Boolean = true,
    ): List<ReceivedLoot> {
        if (items.isEmpty()) {
            return emptyList()
        }
        eventBus.publish(PlayerLootEvents.Prepare(player, source, items))
        val delivering = items.filter { it.count > 0 }
        if (delivering.isEmpty()) {
            return emptyList()
        }
        val duration = player.lootDropDuration ?: constants.lootdrop_duration
        val eventId =
            if (lootTracker) lootTrackerEventId ?: registerLocSource(player, source) else null
        val received =
            delivering.map {
                deliver(player, source, it, coords, duration, eventId, collectionLog)
            }
        if (eventBus.unbound[PlayerLootEvents.Received::class.java] != null) {
            eventBus.publish(PlayerLootEvents.Received(player, source, received))
        }
        return received
    }

    public fun resolve(
        player: Player,
        source: LootSource,
        drops: List<DropRollItem>,
        destination: Inventory? = player.inv,
    ): MutableList<LootItem> {
        val npc = (source as? LootSource.Npc)?.npc
        val items = ArrayList<LootItem>()
        fun add(drop: DropRollItem) {
            if (drop.isNothing || !drop.condition(player)) {
                return
            }
            val killCondition = drop.killCondition
            if (npc != null && killCondition != null && !killCondition(player, npc, areaChecker)) {
                return
            }
            val item = drop.resolveObj(player) ?: return
            items +=
                LootItem(
                    item,
                    drop.rollCount(random),
                    destination,
                    drop.duration,
                    drop.keepPrivate,
                )
            drop.bonusDrops.forEach(::add)
        }
        drops.forEach(::add)
        return items
    }

    private fun deliver(
        player: Player,
        source: LootSource,
        loot: LootItem,
        coords: CoordGrid,
        defaultDuration: Int,
        lootTrackerEventId: Int?,
        collectionLog: Boolean,
    ): ReceivedLoot {
        val obj = loot.item
        val count = loot.count
        val duration = loot.duration ?: defaultDuration
        if (pets.give(player, obj)) {
            CollectionLog.grant(player, obj, count)
            return ReceivedLoot(obj, count, null)
        }
        if (collectionLog) {
            CollectionLog.grant(player, obj, count)
        }
        val npc = (source as? LootSource.Npc)?.npc
        if (npc != null && takenByHook(player, obj, count, coords, duration)) {
            return ReceivedLoot(obj, count, null)
        }
        val inventory = loot.destination?.takeIf { player.add(it, obj, count) }
        if (inventory == null) {
            val reveal = if (loot.keepPrivate) Int.MAX_VALUE else null
            objRepo.add(obj, coords, duration, player, count, reveal)
        }
        if (lootTrackerEventId != null) {
            trackLoot(player, source, lootTrackerEventId, obj, count)
        }
        return ReceivedLoot(obj, count, inventory)
    }

    private fun Player.add(inv: Inventory, obj: String, count: Int): Boolean =
        invAdd(inv, obj, count, ignoreVirtualStorage = true).success

    private fun registerLocSource(player: Player, source: LootSource): Int? {
        if (source !is LootSource.Loc) {
            return null
        }
        val eventId = nextLocLootTrackerEventId()
        val locId = source.loc.asRSCM(RSCMType.LOC)
        ClientScripts.lootTrackerAddLocSource(player, locId, eventId, LOC_LOOT_SOURCE)
        return eventId
    }

    private fun nextLocLootTrackerEventId(): Int {
        locLootTrackerEventId =
            if (locLootTrackerEventId == Int.MAX_VALUE) 1 else locLootTrackerEventId + 1
        return locLootTrackerEventId
    }

    private fun trackLoot(
        player: Player,
        source: LootSource,
        eventId: Int,
        obj: String,
        count: Int,
    ) {
        val objId = obj.asRSCM(RSCMType.OBJ)
        when (source) {
            is LootSource.Npc ->
                ClientScripts.lootTrackerAddLoot(
                    player,
                    source.npc.visType.id,
                    eventId,
                    objId,
                    count,
                )
            is LootSource.Loc ->
                ClientScripts.lootTrackerAddLocLoot(
                    player,
                    source.loc.asRSCM(RSCMType.LOC),
                    eventId,
                    objId,
                    count,
                )
            is LootSource.Obj -> Unit
        }
    }

    private fun takenByHook(
        player: Player,
        obj: String,
        count: Int,
        coords: CoordGrid,
        duration: Int,
    ): Boolean {
        if (receiveHooks.get().any { it.tryReceive(player, obj, count) }) {
            return true
        }
        if (count != 1) {
            return false
        }
        val type = ServerCacheManager.getItem(obj) ?: return false
        val context = NpcDeathDropContext(player, type, coords, duration, objRepo)
        return deathDropHooks.get().any { it.tryConsume(context) }
    }
}
