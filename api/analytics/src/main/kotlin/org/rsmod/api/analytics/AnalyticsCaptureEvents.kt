package org.rsmod.api.analytics

import org.rsmod.events.UnboundEvent
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerEvent
import org.rsmod.game.inv.InvObj

public data class ChatCapturedEvent(
    override val player: Player,
    val channel: String,
    val message: String,
    val recipientName: String? = null,
) : UnboundEvent, PlayerEvent

public data class TradeCompletedEvent(
    override val player: Player,
    val partner: Player,
    val given: List<InvObj>,
    val received: List<InvObj>,
) : UnboundEvent, PlayerEvent

public data class QuestProgressEvent(
    override val player: Player,
    val questKey: String,
    val stage: Int,
    val completed: Boolean,
) : UnboundEvent, PlayerEvent

public data class StaffCommandEvent(
    override val player: Player,
    val command: String,
    val args: List<String>,
) : UnboundEvent, PlayerEvent
