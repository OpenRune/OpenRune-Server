package org.rsmod.api.player.events

import org.rsmod.events.UnboundEvent
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerEvent

public data class PlayerHealthRegenEvent(override val player: Player) : UnboundEvent, PlayerEvent
