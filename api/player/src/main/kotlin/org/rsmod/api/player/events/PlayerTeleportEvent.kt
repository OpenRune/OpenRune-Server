package org.rsmod.api.player.events

import org.rsmod.events.UnboundEvent
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerEvent

public data class PlayerTeleportEvent(
    override val player: Player,
    val fromX: Int,
    val fromZ: Int,
    val fromPlane: Int,
    val toX: Int,
    val toZ: Int,
    val toPlane: Int,
    val teleportType: String,
) : UnboundEvent, PlayerEvent
