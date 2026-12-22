package org.rsmod.api.death

import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

public interface PlayerRespawnHook {
    public fun respawnCoords(player: Player): CoordGrid?

    /**
     * Runs once per hooked death, right before the player is moved. Return true if the hook sent
     * its own message and jingle in place of the standard ones.
     */
    public fun announceDeath(player: Player): Boolean = false
}
