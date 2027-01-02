package org.rsmod.api.analytics

import dev.openrune.types.InvScope
import jakarta.inject.Inject
import org.rsmod.api.death.PlayerDeathListener
import org.rsmod.api.death.PlayerDeathTracker
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.invtx.PlayerInvChangedEvent
import org.rsmod.api.player.events.PlayerLootEvents
import org.rsmod.api.player.events.PlayerShopEvents
import org.rsmod.api.player.events.PlayerTeleportEvent
import org.rsmod.api.registry.player.PlayerRegistry
import org.rsmod.api.repo.obj.GroundObjListener
import org.rsmod.api.repo.obj.GroundObjTracker
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcKilled
import org.rsmod.api.script.onPlayerInvChanged
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerXpGain
import org.rsmod.game.entity.Player
import org.rsmod.game.obj.Obj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class TrackingScript
@Inject
constructor(
    private val tracking: TrackingAgent,
    private val players: PlayerRegistry,
) : PluginScript() {
    private var cycles = 0
    private val flows = ItemFlowCorrelator()

    override fun ScriptContext.startup() {
        onEvent<GameLifecycle.Startup> {
            tracking.start()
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
                        ),
                    )
                }
            VirtualStorageTracker.listener =
                VirtualStorageListener { player, store, itemId, delta ->
                    flows.invChange(
                        characterId = player.characterId,
                        container = VirtualStorageTracker.containerId(player.characterId, store),
                        itemId = itemId,
                        delta = delta,
                        x = player.coords.x,
                        z = player.coords.z,
                        plane = player.coords.level,
                    )
                }
            SlayerTaskTracker.listener =
                SlayerTaskListener { player, action, taskId, amount, masterId ->
                    tracking.record(
                        player,
                        "SLAYER_TASK",
                        payloadOf(
                            "action" to action,
                            "taskId" to taskId,
                            "amount" to amount,
                            "masterId" to masterId,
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
            GroundObjTracker.listener =
                object : GroundObjListener {
                    override fun onSpawn(obj: Obj) {
                        flows.groundSpawn(
                            ownerCharacterId = characterIdFor(obj.ownerId),
                            container = groundContainer(obj),
                            itemId = obj.type,
                            quantity = obj.count,
                            x = obj.x,
                            z = obj.z,
                            plane = obj.level,
                        )
                    }

                    override fun onRemove(obj: Obj, reason: String) {
                        flows.groundRemove(
                            container = groundContainer(obj),
                            itemId = obj.type,
                            quantity = obj.count,
                            reason = reason,
                            x = obj.x,
                            z = obj.z,
                            plane = obj.level,
                        )
                    }
                }
        }
        onEvent<GameLifecycle.Shutdown> {
            flushFlows()
            GroundObjTracker.listener = null
            QuestProgressTracker.listener = null
            PlayerDeathTracker.listener = null
            VirtualStorageTracker.listener = null
            SlayerTaskTracker.listener = null
            ClueTrailTracker.listener = null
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
                ),
            )
        }
        onPlayerLogout {
            snapshotInventory(player)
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
        onPlayerXpGain {
            tracking.record(
                player,
                "XP_GAIN",
                payloadOf(
                    "stat" to stat,
                    "xp" to xp,
                    "source" to "natural",
                    "x" to player.coords.x,
                    "z" to player.coords.z,
                    "plane" to player.coords.level,
                    "activity" to "skilling",
                ),
            )
        }
        onNpcKilled {
            tracking.record(
                player,
                "NPC_KILL",
                payloadOf(
                    "npcId" to npc.id,
                    "npcName" to npc.visType.internalName,
                    "damage" to damage,
                    "hero" to if (isHero) 1 else 0,
                    "x" to npc.coords.x,
                    "z" to npc.coords.z,
                    "plane" to npc.coords.level,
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
                    "quantity" to count,
                    "cost" to cost,
                    "movementType" to "SHOP_PURCHASE",
                    "originType" to "SHOP_PURCHASE",
                ),
            )
        }
        onEvent<PlayerShopEvents.Sold> {
            tracking.record(
                player,
                "SHOP_SELL",
                payloadOf(
                    "itemId" to item.id,
                    "quantity" to count,
                    "payment" to payment,
                    "movementType" to "SHOP_SALE",
                ),
            )
        }
        onEvent<PlayerLootEvents.Received> {
            for (item in items) {
                tracking.record(
                    player,
                    "LOOT_RECEIVED",
                    payloadOf(
                        "itemName" to item.item,
                        "quantity" to item.count,
                        "movementType" to "NPC_DROP",
                        "originType" to "NPC_DROP",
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
                ),
            )
            for (obj in given) {
                flows.trade(player.characterId, partner.characterId, obj.id, obj.count)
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
        onEvent<GameLifecycle.EndCycle> {
            flushFlows()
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

    private fun recordInvDeltas(event: PlayerInvChangedEvent) {
        val player = event.player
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
            )
        }
    }

    private fun flushFlows() {
        for (flow in flows.flush()) {
            tracking.recordIds(
                accountId = null,
                characterId = flow.characterId,
                eventType = flow.eventType,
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
        }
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
        tracking.record(
            player,
            "INVENTORY_SNAPSHOT",
            InventorySnapshot.payload(player.characterId, containers),
        )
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
        "inv:${player.characterId}:$invName"

    private fun groundContainer(obj: Obj): String = "ground:${obj.x}:${obj.z}:${obj.level}"

    private companion object {
        const val POSITION_SAMPLE_CYCLES = 50
        const val METRICS_CYCLES = 100
        const val SNAPSHOT_CYCLES = 500
    }
}
