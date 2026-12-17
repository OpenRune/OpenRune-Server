package org.rsmod.api.player.hook

import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionOp

/** Called when a player initiates an interaction with an [Npc]. */
public fun interface PlayerNpcInteractHook {
    public fun onInteract(player: Player, npc: Npc, op: InteractionOp)
}
