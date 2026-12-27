package org.rsmod.api.player.events

import org.rsmod.events.UnboundEvent
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerEvent

/**
 * Published when a player finishes something worth tracking that no other event describes, such as
 * arriving by magic carpet or selling silk.
 *
 * @param activity what was done, as `kind:detail` (`carpet:Uzer`).
 * @param amount how much of it was done, where that means something (points restored).
 */
public data class PlayerActivityEvent(
    override val player: Player,
    public val activity: String,
    public val amount: Int = 1,
) : UnboundEvent, PlayerEvent
