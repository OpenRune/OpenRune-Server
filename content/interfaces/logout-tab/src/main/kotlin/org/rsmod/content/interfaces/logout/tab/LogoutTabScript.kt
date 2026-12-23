package org.rsmod.content.interfaces.logout.tab

import jakarta.inject.Inject
import org.rsmod.api.player.hook.PlayerLogoutRequestHook
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LogoutTabScript
@Inject
constructor(
    private val eventBus: EventBus,
    private val protectedAccess: ProtectedAccessLauncher,
    private val logoutRequestHooks: Set<PlayerLogoutRequestHook>,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onIfOverlayButton("component.logout:logout") { player.requestLogout() }
    }

    private fun Player.requestLogout() {
        ifClose(eventBus)
        if (logoutRequestHooks.any { it.onLogoutRequest(this) }) return
        protectedAccess.launch(this) {
            if (isBusy2 && mapClock > preventLogoutUntil) {
                playerWalk(coords)
            }
            logOut()
        }
    }
}
