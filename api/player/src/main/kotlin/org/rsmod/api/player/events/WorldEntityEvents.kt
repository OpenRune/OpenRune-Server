package org.rsmod.api.player.events

import org.rsmod.events.UnboundEvent
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

public class WorldEntityEvents {
    /** The client's steering input while its interaction mode steers by heading (0 to 15). */
    public data class SetHeading(val player: Player, val heading: Int) : UnboundEvent

    /** A walk click in the root world from a player standing on a world entity's deck. */
    public data class RootClick(val player: Player, val coords: CoordGrid) : UnboundEvent

    /** An admin teleport while the player is aboard a world entity (Ctrl+Shift click or world map). */
    public data class AdminTeleport(val player: Player, val coords: CoordGrid) : UnboundEvent
}
