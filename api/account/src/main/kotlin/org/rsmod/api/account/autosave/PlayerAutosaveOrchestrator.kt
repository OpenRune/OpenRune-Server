package org.rsmod.api.account.autosave

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.types.InvScope
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.concurrent.ConcurrentHashMap
import org.rsmod.api.account.AccountManager
import org.rsmod.api.account.saver.request.AccountSaveResponse
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.attr.AttributeMap
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerPersistenceHints

/**
 * Queues background character saves (same pipeline as logout) on a timer and when important state
 * changes. Coalesces overlapping requests per player while a save is already in flight.
 */
@Singleton
public class PlayerAutosaveOrchestrator
@Inject
constructor(
    private val accountManager: AccountManager,
) {
    private val logger = InlineLogger()

    private val queuedSave: MutableSet<Player> =
        ConcurrentHashMap.newKeySet()
    private val dirtyPlayers: MutableSet<Player> = HashSet()

    private var periodicCounter: Int = PERIODIC_INTERVAL_CYCLES

    init {
        PlayerPersistenceHints.bind(this::onPersistenceRelevantChange)
        AttributeMap.persistenceMutationSink = { key ->
            onPersistentAttrMutated(key)
        }
    }

    /**
     * Run once per game tick after inventory updates (while [InvScope.Perm] inventories may still
     * report [org.rsmod.game.inv.Inventory.hasModifiedSlots]).
     */
    public fun processEndOfTick(players: Iterable<Player>) {
        for (player in players) {
            if (player.persistenceSaveEligible()) {
                markModifiedInvs(player)
            }
        }
        periodicCounter--
        if (periodicCounter <= 0) {
            periodicCounter = PERIODIC_INTERVAL_CYCLES
            for (player in players) {
                if (player.canProcess && player.persistenceSaveEligible()) {
                    onPersistenceRelevantChange(player)
                }
            }
        }
        val iterator = dirtyPlayers.iterator()
        while (iterator.hasNext()) {
            val player = iterator.next()
            if (!player.persistenceSaveEligible()) {
                iterator.remove()
            } else if (requestBackgroundSave(player)) {
                iterator.remove()
            }
        }
        accountManager.capturePendingSaves()
    }

    /**
     * The inventory update processor only clears transmitted invs. The rest are cleared here, or one
     * change would request a new save every tick until logout.
     */
    private fun markModifiedInvs(player: Player) {
        for (inv in player.invMap.values) {
            if (inv.type.scope != InvScope.Perm || !inv.hasModifiedSlots()) {
                continue
            }
            onPersistenceRelevantChange(player)
            val id = inv.type.id
            if (id !in player.transmittedInvs && id !in player.transmittedInvAddQueue) {
                inv.clearModifiedSlots()
            }
        }
    }

    private fun onPersistentAttrMutated(@Suppress("UNUSED_PARAMETER") key: AttributeKey<*>) {
        val player = PlayerPersistenceHints.activeOrNull() ?: return
        onPersistenceRelevantChange(player)
    }

    private fun onPersistenceRelevantChange(player: Player) {
        if (!player.persistenceSaveEligible()) {
            return
        }
        dirtyPlayers.add(player)
    }

    private fun requestBackgroundSave(player: Player): Boolean {
        if (!player.persistenceSaveEligible() || !queuedSave.add(player)) {
            return false
        }
        val displayName = player.displayName
        accountManager.save(player) { response ->
            queuedSave.remove(player)
            when (response) {
                is AccountSaveResponse.Success -> {}
                is AccountSaveResponse.ExcessiveRetries ->
                    logger.error { "Background autosave failed after retries for $displayName" }
                is AccountSaveResponse.InternalShutdownError ->
                    logger.error { "Background autosave shutdown error for $displayName" }
            }
        }
        return true
    }

    private companion object {
        private const val PERIODIC_INTERVAL_CYCLES: Int = 500
    }
}

private fun Player.persistenceSaveEligible(): Boolean =
    accountId > 0 && characterId > 0 && processedMapClock > 0 &&
        !persistenceSuspended && canProcess && !pendingLogout
