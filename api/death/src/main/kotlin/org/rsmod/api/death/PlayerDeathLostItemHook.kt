package org.rsmod.api.death

import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

public fun interface PlayerDeathLostItemHook {
    public fun expandLost(player: Player, item: InvObj): List<InvObj>?
}
