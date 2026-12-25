package org.rsmod.content.bosses.vorkath

import jakarta.inject.Inject
import org.rsmod.api.death.DeathRetrieval
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops.Companion.DROP_DURATION_STANDARD
import org.rsmod.api.death.PlayerDeathDrops.Companion.PVP_REVEAL_DELAY
import org.rsmod.api.death.PlayerDeathDrops.Companion.wildernessKeepCount
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerDeathPreDropHook
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.boolVarp
import org.rsmod.content.other.gravestones.RetrievalService
import org.rsmod.content.other.gravestones.storeForRetrieval
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.WorldQueueList

/** A death in the crater sends the lost items to Torfinn, untradeables included. */
internal class VorkathDeathHook
@Inject
constructor(private val instances: InstanceManager, private val torfinn: TorfinnRetrieval) :
    PlayerDeathHook {
    override val priority: Int = 10

    override fun handleDeath(context: PlayerDeathContext): PlayerDeathHandling? {
        val player = context.player
        if (!context.inInstance || instances.sessionForPlayer(player)?.key != INSTANCE_KEY) {
            return null
        }
        return PlayerDeathHandling(
            keepCount = wildernessKeepCount(context.isSkulled, context.hasProtectItem),
            dropReceiver = player,
            dropDuration = DROP_DURATION_STANDARD,
            revealDelay = PVP_REVEAL_DELAY,
            supplyPile = false,
            untradeableHandling = UntradeableHandling.DROP,
            retrieval = torfinn,
        )
    }

    private companion object {
        private const val INSTANCE_KEY = "vorkath"
    }
}

/** Torfinn keeps the items until they're collected or the player dies again anywhere. */
internal class TorfinnRetrieval @Inject constructor(private val worldQueues: WorldQueueList) :
    RetrievalService, DeathRetrieval, PlayerDeathPreDropHook {
    override val lockedType: Int = 5
    override val unlockedType: Int = 6

    override fun storage(player: Player): Inventory =
        player.invMap.getOrPut("inv.vorkath_retrieval")

    override fun isLocked(player: Player): Boolean = player.retrievalLocked

    override fun setLocked(player: Player, locked: Boolean) {
        player.retrievalLocked = locked
    }

    override fun fee(player: Player): Int = FEE

    override fun beforeDrops(player: Player) {
        val storage = storage(player)
        if (storage.isEmpty()) {
            return
        }
        storage.fillNulls()
        player.retrievalLocked = false
        player.mes("You have died again, so Torfinn has lost the items he was holding for you.")
    }

    override fun store(player: Player, items: List<InvObj>): List<InvObj> {
        if (items.isEmpty()) {
            return items
        }
        val unheld = storeForRetrieval(player, storage(player), items)
        player.retrievalLocked = true
        worldQueues.add(1) { player.mes(STORED_MESSAGE) }
        return unheld
    }

    internal companion object {
        private var Player.retrievalLocked by boolVarp("varp.vorkath_retrieval_locked")

        const val FEE = 100_000
        private const val STORED_MESSAGE =
            "Torfinn has retrieved some of your items. You can collect them from him in Rellekka."
    }
}
