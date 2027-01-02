package org.rsmod.api.game.process.player

import jakarta.inject.Inject
import org.rsmod.api.player.forceDisconnect
import org.rsmod.api.player.isLogoutBlocked
import org.rsmod.api.player.logoutBlockedMessage
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.ui.ifCloseModals
import org.rsmod.api.registry.account.AccountRegistry
import org.rsmod.api.utils.logging.GameExceptionHandler
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.entity.util.ShuffledPlayerList
import org.rsmod.game.queue.QueueCategory

public class PlayerLogoutProcess
@Inject
constructor(
    private val eventBus: EventBus,
    private val playerList: ShuffledPlayerList,
    private val accountRegistry: AccountRegistry,
    private val exceptionHandler: GameExceptionHandler,
    private val logoutProcessor: PlayerLogoutProcessor,
    private val engineQueues: PlayerEngineQueueProcessor,
) {
    public fun process() {
        processPendingLogouts()
        accountRegistry.handleLogouts()
    }

    private fun processPendingLogouts() {
        for (player in playerList) {
            player.tryOrDisconnect {
                processServerShutdown()
                processForcedDisconnect()
                processClientDisconnect()
                processManualLogout()
                processPendingLogout()
            }
        }
    }

    private fun Player.processServerShutdown() {
        if (pendingShutdown && !loggingOut && !pendingLogout) {
            val closeClient = !clientDisconnected.get()
            if (closeClient) {
                closeClient()
            }
            queueLogout()
            clientDisconnected.set(false)
            forceDisconnect = false
        }
    }

    /**
     * A kick can arrive while a logout queued by another cause is still waiting on a non-discardable
     * queue, so neither request may be repeated: both helpers assert they are called once, and the
     * exception sets [forceDisconnect] again, so the pending logout would never finish.
     */
    private fun Player.processForcedDisconnect() {
        if (!forceDisconnect || loggingOut) {
            return
        }
        if (!pendingLogout) {
            queueLogout()
        }
        if (!pendingCloseClient && !closeClient) {
            closeClient()
        }
        forceDisconnect = false
    }

    private fun Player.processClientDisconnect() {
        if (!clientDisconnected.get()) {
            clientDisconnectedCycles = 0
            preventLogoutCounter = 0
            return
        }

        if (loggingOut) {
            return
        }

        val disconnectLogoutQueued = clientDisconnectedCycles > RECONNECT_GRACE_PERIOD
        if (disconnectLogoutQueued) {
            return
        }

        if (clientDisconnectedCycles == RECONNECT_GRACE_PERIOD) {
            val preventLogout = isLogoutBlocked()
            val bypassPrevention = preventLogoutCounter++ >= PREVENT_LOGOUT_HARD_CAP_PERIOD
            if (!preventLogout || bypassPrevention) {
                queueLogout()
                clientDisconnectedCycles = RECONNECT_GRACE_PERIOD + 1
            }
            return
        }

        clientDisconnectedCycles++
    }

    private fun Player.processManualLogout() {
        if (!manualLogout) {
            return
        }
        // A kick or a lost connection can queue the logout while this one is deferred.
        if (pendingLogout || loggingOut) {
            manualLogout = false
            logoutDeferCycles = 0
            return
        }
        if (logoutDeferCycles == 0) {
            if (isLogoutBlocked()) {
                manualLogout = false
                idleLogout = false
                mes(logoutBlockedMessage(), ChatType.Engine)
                return
            }
            val request = SessionStateEvent.LogoutRequest(this)
            eventBus.publish(request)
            logoutDeferCycles = request.defer
        }
        if (logoutDeferCycles > 0 && --logoutDeferCycles > 0) {
            return
        }
        manualLogout = false

        queueLogout()
        closeClient()
    }

    private fun Player.queueLogout() {
        check(!pendingLogout) { "`queueLogout` has already been called." }
        check(!loggingOut) { "`loggingOut` flag has already been set." }
        pendingLogout = true
    }

    private fun Player.closeClient() {
        check(!pendingCloseClient) { "`closeClient` has already been called." }
        check(!closeClient) { "`closeClient` flag has already been set." }
        pendingCloseClient = true
    }

    private fun Player.processPendingLogout() {
        if (!pendingLogout) {
            return
        }
        ifCloseModals(eventBus)
        forceExitAreas()
        engineQueues.process(this)

        if (isAccessProtected || engineQueueList.isNotEmpty || hasNonDiscardableQueue()) {
            return
        }

        pendingLogout = false
        loggingOut = true
        logoutProcessor.process(this)

        if (pendingCloseClient) {
            pendingCloseClient = false
            closeClient = true
        }
    }

    private fun Player.forceExitAreas() {
        for (area in activeAreas.iterator()) {
            engineQueueAreaExit(area)
        }
        activeAreas.clear()
    }

    private fun Player.hasNonDiscardableQueue(): Boolean {
        val iterator = queueList.iterator() ?: return false
        while (iterator.hasNext()) {
            val queue = iterator.next()
            val cannotDiscard = queue.category != QueueCategory.LongDiscard.id
            if (cannotDiscard) {
                iterator.cleanUp()
                return true
            }
        }
        iterator.cleanUp()
        return false
    }

    private inline fun Player.tryOrDisconnect(block: Player.() -> Unit) =
        try {
            block(this)
        } catch (e: Exception) {
            forceDisconnect()
            exceptionHandler.handle(e) { "Error processing logout for player: $this." }
        } catch (e: NotImplementedError) {
            forceDisconnect()
            exceptionHandler.handle(e) { "Error processing logout for player: $this." }
        }

    private companion object {
        /**
         * The grace period (in server cycles) during which a disconnected player is allowed to
         * remain in the world before their logout is queued. This gives them a chance to reconnect
         * in time, based on this constant.
         */
        private const val RECONNECT_GRACE_PERIOD: Int = 16

        /**
         * A hard cap period (in server cycles) after which the logout block no longer applies. This
         * prevents players from permanently being stuck online after x-logging.
         */
        private const val PREVENT_LOGOUT_HARD_CAP_PERIOD: Int = 100
    }
}
