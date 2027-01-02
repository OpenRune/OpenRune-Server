package org.rsmod.api.analytics

import dev.openrune.ServerCacheManager
import dev.openrune.types.InvScope
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.death.DeathLossListener
import org.rsmod.api.death.DeathLossTracker
import org.rsmod.api.death.PlayerDeathListener
import org.rsmod.api.death.PlayerDeathTracker
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.inv.storage.ItemActionIds
import org.rsmod.api.invtx.PlayerInvChangedEvent
import org.rsmod.api.invtx.PlayerInvVarsChangedEvent
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.events.PlayerLootEvents
import org.rsmod.api.player.events.PlayerShopEvents
import org.rsmod.api.player.events.PlayerTeleportEvent
import org.rsmod.api.player.events.prayer.PrayerSkillAction
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.TrainingXpListener
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.TrainingXpSources
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.registry.player.PlayerRegistry
import org.rsmod.api.repo.obj.GroundObjListener
import org.rsmod.api.repo.obj.GroundObjTracker
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcKilled
import org.rsmod.api.script.onPlayerInvChanged
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerXpGain
import org.rsmod.api.table.PetsRow
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionNpc
import org.rsmod.game.obj.Obj
import org.rsmod.game.stat.PlayerSkillXPTable
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class TrackingScript
@Inject
constructor(
    private val tracking: TrackingAgent,
    private val players: PlayerRegistry,
    private val npcs: NpcList,
    private val areas: AreaChecker,
) : PluginScript() {
    private var cycles = 0
    private val flows = ItemFlowCorrelator()
    private val activity = CycleActivity()

    override fun ScriptContext.startup() {
        // Has to read the boot classpath scan before the server releases it.
        VirtualStorageTracker.discover()
        onEvent<GameLifecycle.Startup> {
            tracking.start()
            recordItemCosts()
            QuestProgressTracker.listener = QuestProgressListener { player, questKey, stage, completed ->
                tracking.record(
                    player,
                    if (completed) "QUEST_COMPLETE" else "QUEST_PROGRESS",
                    payloadOf("questKey" to questKey, "stage" to stage),
                )
            }
            PlayerDeathTracker.listener =
                PlayerDeathListener { player, x, z, plane, pvp ->
                    tracking.record(
                        player,
                        "PLAYER_DEATH",
                        payloadOf(
                            "x" to x,
                            "z" to z,
                            "plane" to plane,
                            "activity" to if (pvp) "pvp_death" else "pvm_death",
                            "pvp" to pvp,
                            "zone" to CombatZone.of(areas, player.coords),
                        ),
                    )
                }
            VirtualStorageTracker.listener =
                VirtualStorageListener { player, store, itemId, delta, actionId ->
                    flows.invChange(
                        characterId = player.characterId,
                        container =
                            VirtualStorageTracker.containerId(
                                player.worldType.key,
                                player.characterId,
                                store,
                            ),
                        itemId = itemId,
                        delta = delta,
                        x = player.coords.x,
                        z = player.coords.z,
                        plane = player.coords.level,
                        worldType = player.worldType.key,
                        actionId = actionId,
                    )
                }
            TrainingXpSource.listener =
                TrainingXpListener { player, source ->
                    activity.skill(player.characterId, source)
                }
            SlayerTaskTracker.listener =
                SlayerTaskListener { player, action, taskId, amount, masterId, extended ->
                    tracking.record(
                        player,
                        "SLAYER_TASK",
                        payloadOf(
                            "action" to action,
                            "taskId" to taskId,
                            "amount" to amount,
                            "masterId" to masterId,
                            "extended" to extended,
                        ),
                    )
                }
            ClueTrailTracker.listener =
                ClueTrailListener { player, eventType, difficulty, completed ->
                    tracking.record(
                        player,
                        eventType,
                        payloadOf("difficulty" to difficulty, "completed" to completed),
                    )
                }
            CollectionLogTracker.listener =
                CollectionLogListener { player, itemId, count ->
                    val item = ServerCacheManager.getItem(itemId)
                    tracking.record(
                        player,
                        "COLLECTION_UNLOCK",
                        payloadOf(
                            "itemId" to itemId,
                            "itemName" to (item?.gameval ?: "unknown"),
                            "quantity" to count,
                            "gamemode" to player.gamemodeName(),
                        ),
                    )
                }
            MinigameTracker.listener =
                MinigameListener { player, activity, mode, durationTicks ->
                    tracking.record(
                        player,
                        "MINIGAME_COMPLETE",
                        payloadOf(
                            "activity" to activity,
                            "mode" to mode,
                            "durationTicks" to durationTicks,
                            "gamemode" to player.gamemodeName(),
                        ),
                    )
                }
            DeathFeeTracker.listener =
                DeathFeeListener { player, fee, source, place ->
                    tracking.record(
                        player,
                        "DEATH_FEE",
                        payloadOf(
                            "fee" to fee,
                            "source" to source,
                            "place" to place,
                            "gamemode" to player.gamemodeName(),
                        ),
                    )
                }
            DeathLossTracker.listener =
                DeathLossListener { player, itemId, quantity, fate ->
                    val item = ServerCacheManager.getItem(itemId)
                    tracking.record(
                        player,
                        "DEATH_LOSS",
                        payloadOf(
                            "itemId" to itemId,
                            "itemName" to (item?.gameval ?: "unknown"),
                            "quantity" to quantity,
                            "fate" to fate,
                            "gamemode" to player.gamemodeName(),
                        ),
                    )
                }
            GroundObjTracker.listener =
                object : GroundObjListener {
                    override fun onSpawn(obj: Obj) {
                        if (!GroundSpawnTracking.recordSpawn(obj)) {
                            return
                        }
                        val ownerId = characterIdFor(obj.ownerId)
                        val worldType = worldTypeFor(ownerId)
                        flows.groundSpawn(
                            ownerCharacterId = ownerId,
                            container = groundContainer(obj, worldType),
                            itemId = obj.type,
                            quantity = obj.count,
                            x = obj.x,
                            z = obj.z,
                            plane = obj.level,
                            worldType = worldType,
                        )
                    }

                    override fun onRemove(obj: Obj, reason: String, actorCharacterId: Int?) {
                        if (!GroundSpawnTracking.recordRemove(obj, reason)) {
                            return
                        }
                        val worldType = worldTypeFor(actorCharacterId ?: characterIdFor(obj.ownerId))
                        flows.groundRemove(
                            container = groundContainer(obj, worldType),
                            itemId = obj.type,
                            quantity = obj.count,
                            reason = reason,
                            x = obj.x,
                            z = obj.z,
                            plane = obj.level,
                            worldType = worldType,
                            actorCharacterId = actorCharacterId,
                        )
                    }
                }
        }
        onEvent<GameLifecycle.Shutdown> {
            flushFlows()
            flushXp()
            GroundObjTracker.listener = null
            QuestProgressTracker.listener = null
            PlayerDeathTracker.listener = null
            VirtualStorageTracker.listener = null
            SlayerTaskTracker.listener = null
            ClueTrailTracker.listener = null
            CollectionLogTracker.listener = null
            MinigameTracker.listener = null
            DeathFeeTracker.listener = null
            DeathLossTracker.listener = null
            TrainingXpSource.listener = null
            tracking.stop()
        }
        onPlayerLogin {
            tracking.record(
                player,
                "PLAYER_LOGIN",
                payloadOf(
                    "username" to player.username,
                    "x" to player.coords.x,
                    "z" to player.coords.z,
                    "plane" to player.coords.level,
                    "gamemode" to player.gamemodeName(),
                ),
            )
            VirtualStorageTracker.capture(player)
            snapshotInventory(player)
            snapshotStats(player)
            snapshotGear(player)
            snapshotPets(player)
        }
        onPlayerLogout {
            VirtualStorageTracker.diff(player)
            snapshotInventory(player)
            snapshotStats(player)
            snapshotGear(player)
            snapshotPets(player)
            flushXp()
            VirtualStorageTracker.forget(player.characterId)
            tracking.record(
                player,
                "PLAYER_LOGOUT",
                payloadOf(
                    "reason" to "logout",
                    "x" to player.coords.x,
                    "z" to player.coords.z,
                    "plane" to player.coords.level,
                ),
            )
        }
        onPlayerInvChanged { recordInvDeltas(this) }
        onEvent<PlayerInvVarsChangedEvent> { recordInvVars(this) }
        onEvent<SkillingActionCompleteEvent> {
            activity.skill(player.characterId, context)
            val source = TrainingXpSources.of(context)
            tracking.record(
                player,
                "SKILL_ACTION",
                payloadOf(
                    "source" to source,
                    "xp" to context.experience(),
                    "coins" to (context as? SkillingActionContext.Alchemy)?.coins,
                    "gamemode" to player.gamemodeName(),
                ),
            )
        }
        onPlayerXpGain {
            rememberCombatTarget(player)
            activity.xp(player.characterId, stat, xp, player.worldType.key)
            val currentXp = player.statMap.getXP(stat)
            val previousLevel = PlayerSkillXPTable.getLevelFromXP((currentXp - xp).coerceAtLeast(0))
            val currentLevel = player.statBase(stat)
            if (previousLevel < 99 && currentLevel >= 99) {
                tracking.record(
                    player,
                    "LEVEL_99",
                    payloadOf("stat" to stat, "xp" to currentXp),
                )
            }
        }
        onNpcKilled {
            val gameval = npc.visType.gameval
            activity.npc(player.characterId, gameval)
            tracking.record(
                player,
                "NPC_KILL",
                payloadOf(
                    "npcId" to npc.id,
                    "npcName" to npc.visType.internalName,
                    "npcGameval" to gameval,
                    "damage" to damage,
                    "hero" to if (isHero) 1 else 0,
                    "x" to npc.coords.x,
                    "z" to npc.coords.z,
                    "plane" to npc.coords.level,
                    "zone" to CombatZone.of(areas, npc.coords),
                    "boss" to
                        if (CombatZone.isBoss(gameval, npc.visType.name, npc.visType.combatLevel, npc.visType.hitpoints)) {
                            1
                        } else {
                            0
                        },
                    "combatLevel" to npc.visType.combatLevel,
                    "style" to killingStyle?.name,
                    "activity" to "combat",
                ),
            )
        }
        onEvent<PlayerShopEvents.Bought> {
            tracking.record(
                player,
                "SHOP_BUY",
                payloadOf(
                    "itemId" to item.id,
                    "itemName" to item.gameval,
                    "quantity" to count,
                    "cost" to cost,
                    "movementType" to "SHOP_PURCHASE",
                    "originType" to "SHOP_PURCHASE",
                    "gamemode" to player.gamemodeName(),
                ),
            )
        }
        onEvent<PlayerShopEvents.Sold> {
            tracking.record(
                player,
                "SHOP_SELL",
                payloadOf(
                    "itemId" to item.id,
                    "itemName" to item.gameval,
                    "quantity" to count,
                    "payment" to payment,
                    "movementType" to "SHOP_SALE",
                    "gamemode" to player.gamemodeName(),
                ),
            )
        }
        onEvent<PlayerLootEvents.Received> {
            val (sourceType, sourceName) = lootSource(source)
            for (item in items) {
                tracking.record(
                    player,
                    "LOOT_RECEIVED",
                    payloadOf(
                        "itemId" to ServerCacheManager.getItem(item.item)?.id,
                        "itemName" to item.item,
                        "quantity" to item.count,
                        "sourceType" to sourceType,
                        "source" to sourceName,
                        "movementType" to if (sourceType == "npc") "NPC_DROP" else "LOOT",
                        "originType" to if (sourceType == "npc") "NPC_DROP" else "GAME_MECHANIC",
                        "gamemode" to player.gamemodeName(),
                    ),
                )
            }
        }
        onEvent<ChatCapturedEvent> {
            tracking.record(
                player,
                if (channel == "private") "CHAT_PRIVATE" else "CHAT_PUBLIC",
                payloadOf(
                    "message" to message,
                    "recipientName" to recipientName,
                ),
            )
        }
        onEvent<TradeCompletedEvent> {
            tracking.record(
                player,
                "TRADE_COMPLETE",
                payloadOf(
                    "partnerCharacterId" to partner.characterId,
                    "givenCount" to given.size,
                    "receivedCount" to received.size,
                    "x" to player.coords.x,
                    "z" to player.coords.z,
                    "plane" to player.coords.level,
                    "activity" to "trading",
                    "gamemode" to player.gamemodeName(),
                    "partnerGamemode" to partner.gamemodeName(),
                ),
            )
            for (obj in given) {
                flows.trade(
                    player.characterId,
                    partner.characterId,
                    obj.id,
                    obj.count,
                    player.worldType.key,
                )
            }
        }
        onEvent<QuestProgressEvent> {
            tracking.record(
                player,
                if (completed) "QUEST_COMPLETE" else "QUEST_PROGRESS",
                payloadOf("questKey" to questKey, "stage" to stage),
            )
        }
        onEvent<StaffCommandEvent> {
            tracking.record(
                player,
                "STAFF_COMMAND",
                payloadOf("command" to command, "args" to args.joinToString(" ")),
            )
        }
        onEvent<PlayerTeleportEvent> {
            tracking.record(
                player,
                "TELEPORT",
                payloadOf(
                    "fromX" to fromX,
                    "fromZ" to fromZ,
                    "fromPlane" to fromPlane,
                    "x" to toX,
                    "z" to toZ,
                    "plane" to toPlane,
                    "teleportType" to teleportType,
                ),
            )
        }
        onEvent<GameLifecycle.LateCycle> {
            for (player in players.playerList) {
                VirtualStorageTracker.flushDirty(player)
            }
        }
        onEvent<GameLifecycle.EndCycle> {
            for (player in players.playerList) {
                VirtualStorageTracker.diff(player)
            }
            flushFlows()
            flushXp()
            activity.clear()
            cycles++
            if (cycles % POSITION_SAMPLE_CYCLES == 0) {
                samplePositions()
            }
            if (cycles % SNAPSHOT_CYCLES == 0) {
                snapshotOnlinePlayers()
            }
            if (cycles % METRICS_CYCLES == 0) {
                tracking.recordSystem(
                    "WORLD_METRICS",
                    payloadOf(
                        "onlinePlayers" to players.count(),
                        "spoolPending" to tracking.pendingCount(),
                        "spoolBytes" to tracking.spoolBytes(),
                        "ingestDelayMs" to tracking.ingestDelayMs(),
                        "heapUsedBytes" to (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()),
                    ),
                )
            }
        }
    }

    private fun recordInvVars(event: PlayerInvVarsChangedEvent) {
        val player = event.player
        for (delta in event.deltas) {
            tracking.record(
                player,
                "ITEM_VARS",
                payloadOf(
                    "itemId" to delta.obj,
                    "previousVars" to delta.previousVars,
                    "vars" to delta.vars,
                    "container" to containerId(player, delta.inv.internalName),
                    "x" to player.coords.x,
                    "z" to player.coords.z,
                    "plane" to player.coords.level,
                ),
            )
        }
    }

    private fun recordInvDeltas(event: PlayerInvChangedEvent) {
        val player = event.player
        val actionId = ItemActionIds.next()
        for (delta in event.deltas) {
            if (delta.delta == 0) continue
            flows.invChange(
                characterId = player.characterId,
                container = containerId(player, delta.inv.internalName),
                itemId = delta.obj,
                delta = delta.delta,
                x = player.coords.x,
                z = player.coords.z,
                plane = player.coords.level,
                worldType = player.worldType.key,
                actionId = actionId,
            )
        }
    }

    private fun flushXp() {
        for (gain in activity.drainXp()) {
            tracking.recordIds(
                accountId = null,
                characterId = gain.characterId,
                eventType = "XP_GAIN",
                payloadJson =
                    payloadOf(
                        "stat" to gain.stat,
                        "xp" to gain.amount,
                        "source" to gain.source,
                    ),
                worldType = gain.worldType,
            )
        }
    }

    private fun recordItemCosts() {
        val costs = LinkedHashMap<Int, Int>()
        for (item in ServerCacheManager.getItems().values) {
            if (item.cost > 0) {
                costs[item.id] = item.cost
            }
        }
        tracking.recordSystem("ITEM_COST_CATALOG", costPayload(costs))
    }

    private fun costPayload(costs: Map<Int, Int>): String =
        buildString {
            append("{\"costs\":{")
            var first = true
            for ((itemId, cost) in costs) {
                if (!first) append(',')
                first = false
                append('"').append(itemId).append("\":").append(cost)
            }
            append("}}")
        }

    private fun flushFlows() {
        for (flow in flows.flush()) {
            tracking.recordIds(
                accountId = null,
                characterId = flow.characterId,
                eventType = flow.eventType,
                worldType = flow.worldType,
                payloadJson =
                    payloadOf(
                    "itemId" to flow.itemId,
                    "quantity" to flow.quantity,
                    "sourceContainer" to flow.sourceContainer,
                    "destinationContainer" to flow.destinationContainer,
                    "movementType" to flow.movementType,
                    "originType" to flow.originType,
                    "inputItemId" to flow.inputItemId,
                    "x" to flow.x,
                    "z" to flow.z,
                    "plane" to flow.plane,
                    "characterId" to flow.characterId,
                ),
            )
        }
    }

    private fun samplePositions() {
        for (player in players.playerList) {
            tracking.record(
                player,
                "POSITION_SAMPLE",
                payloadOf(
                    "x" to player.coords.x,
                    "z" to player.coords.z,
                    "plane" to player.coords.level,
                    "activity" to "presence",
                ),
            )
        }
    }

    private fun snapshotOnlinePlayers() {
        for (player in players.playerList) {
            snapshotInventory(player)
            snapshotStats(player)
            snapshotGear(player)
            snapshotPets(player)
        }
    }

    private fun snapshotStats(player: Player) {
        val stats = LinkedHashMap<String, Int>()
        var totalXp = 0
        var nineties = 0
        for (type in ServerCacheManager.getStats().values) {
            val xp = player.statMap.getXP(type.gameval)
            stats[type.gameval] = xp
            totalXp += xp
            if (player.statBase(type.gameval) >= 99) {
                nineties++
            }
        }
        tracking.record(
            player,
            "STATS_SNAPSHOT",
            payloadOf(
                "totalXp" to totalXp,
                "nineties" to nineties,
                "combatLevel" to player.combatLevel,
                "gamemode" to player.gamemodeName(),
            ),
        )
        tracking.record(
            player,
            "STATS_DETAIL",
            statsPayload(player.characterId, stats),
        )
    }

    private fun snapshotGear(player: Player) {
        tracking.record(
            player,
            "GEAR_SNAPSHOT",
            payloadOf(
                "weaponId" to (player.righthand?.id ?: 0),
                "attackStyle" to player.vars["varp.com_mode"],
            ),
        )
    }

    private fun snapshotPets(player: Player) {
        val pets = LinkedHashMap<Int, Int>()
        val follower = player.vars["varp.follower_obj"]
        if (follower > 0) {
            pets[follower] = 1
        }
        val petIds = petItemIds()
        for (inventory in player.invMap.values) {
            if (inventory.type.scope != InvScope.Perm) continue
            for (obj in inventory) {
                if (obj == null || obj.id !in petIds) continue
                pets[obj.id] = (pets[obj.id] ?: 0) + obj.count
            }
        }
        if (pets.isEmpty()) return
        tracking.record(player, "PET_SNAPSHOT", InventorySnapshot.payload(player.characterId, mapOf("pets" to pets)))
    }

    private fun petItemIds(): Set<Int> {
        val ids = HashSet<Int>()
        for (row in PetsRow.all()) {
            ids += row.obj.id
        }
        return ids
    }

    private fun statsPayload(characterId: Int, stats: Map<String, Int>): String =
        buildString {
            append("{\"characterId\":").append(characterId).append(",\"xp\":{")
            var first = true
            for ((stat, xp) in stats) {
                if (!first) append(',')
                first = false
                append('"').append(escapeJson(stat)).append("\":").append(xp)
            }
            append("}}")
        }

    private fun snapshotInventory(player: Player) {
        val containers = LinkedHashMap<String, Map<Int, Int>>()
        for (inventory in player.invMap.values) {
            if (inventory.type.scope != InvScope.Perm) continue
            val counts = InventorySnapshot.counts(inventory)
            if (counts.isNotEmpty()) {
                containers[inventory.internalName] = counts
            }
        }
        for ((store, counts) in VirtualStorageTracker.snapshot(player)) {
            containers[
                VirtualStorageTracker.containerId(player.worldType.key, player.characterId, store),
            ] = counts
        }
        tracking.record(
            player,
            "INVENTORY_SNAPSHOT",
            InventorySnapshot.payload(player.characterId, containers),
        )
    }

    private fun rememberCombatTarget(player: Player) {
        val interacting = (player.interaction as? InteractionNpc)?.target
        if (interacting != null) {
            activity.npc(player.characterId, interacting.visType.gameval)
            return
        }
        if (!player.isFacingNpc) {
            return
        }
        val npc = npcs[player.faceEntity.npcSlot] ?: return
        activity.npc(player.characterId, npc.visType.gameval)
    }

    private fun lootSource(source: LootSource): Pair<String, String> =
        when (source) {
            is LootSource.Npc -> "npc" to source.npc.visType.gameval
            is LootSource.Loc -> "loc" to source.loc
            is LootSource.Obj -> "obj" to source.obj
        }

    private fun SkillingActionContext.experience(): Int =
        when (this) {
            is SkillingActionContext.Product -> experienceGranted.toInt()
            is SkillingActionContext.Firemaking -> experienceGranted.toInt()
            is SkillingActionContext.Prayer ->
                when (val prayer = action) {
                    is PrayerSkillAction.BuryComplete -> prayer.experienceGranted.toInt()
                    is PrayerSkillAction.BonecrusherCrushComplete -> prayer.experienceGranted.toInt()
                    is PrayerSkillAction.Offered -> prayer.experienceGranted.toInt()
                }
            is SkillingActionContext.Alchemy,
            is SkillingActionContext.Consumed,
            is SkillingActionContext.SpellCast -> 0
        }

    private fun Player.gamemodeName(): String =
        when (gamemode) {
            PlayerGamemode.NORMAL -> "normal"
            PlayerGamemode.IRONMAN -> "ironman"
            PlayerGamemode.ULTIMATE_IRONMAN -> "ultimate_ironman"
            PlayerGamemode.HARDCORE_IRONMAN -> "hardcore_ironman"
            PlayerGamemode.GROUP_IRONMAN -> "group_ironman"
            PlayerGamemode.HARDCORE_GROUP_IRONMAN -> "hardcore_group_ironman"
            PlayerGamemode.UNRANKED_GROUP_IRONMAN -> "unranked_group_ironman"
            else -> "unknown"
        }

    private fun characterIdFor(ownerId: Long): Int? {
        if (ownerId == Long.MIN_VALUE) return null
        for (player in players.playerList) {
            if (player.observerUUID == ownerId) {
                return player.characterId
            }
        }
        return null
    }

    private fun containerId(player: Player, invName: String): String =
        "inv:${player.worldType.key}:${player.characterId}:$invName"

    private fun groundContainer(obj: Obj, worldType: String): String =
        "ground:$worldType:${obj.x}:${obj.z}:${obj.level}"

    private fun worldTypeFor(characterId: Int?): String {
        if (characterId == null) return "main"
        for (player in players.playerList) {
            if (player.characterId == characterId) {
                return player.worldType.key
            }
        }
        return "main"
    }

    private companion object {
        const val POSITION_SAMPLE_CYCLES = 50
        const val METRICS_CYCLES = 100
        const val SNAPSHOT_CYCLES = 500
    }
}
