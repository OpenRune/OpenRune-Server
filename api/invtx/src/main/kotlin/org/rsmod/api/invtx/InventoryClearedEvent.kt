package org.rsmod.api.invtx

import org.rsmod.events.UnboundEvent
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerEvent
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

public data class InventoryClearedEvent(
    override val player: Player,
    val inventory: Inventory,
    val removed: List<InvObj>,
) : UnboundEvent, PlayerEvent
