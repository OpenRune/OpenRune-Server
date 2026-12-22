package org.rsmod.api.player.hook

import org.rsmod.game.entity.Player

/** Asked when a player clicks the logout button; true holds the logout back. */
public fun interface PlayerLogoutRequestHook {
    public fun onLogoutRequest(player: Player): Boolean
}
