package org.rsmod.content.interfaces.bank

import org.rsmod.api.player.ironman.IronmanRestrictions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.events.UnboundEvent
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerEvent

class BankEmptyContainers(override val player: Player) : UnboundEvent, PlayerEvent

fun ProtectedAccess.tryOpenBank(): Boolean {
    if (IronmanRestrictions.blockUimBank(player)) {
        return false
    }
    ifOpenMainSidePair(main = "interface.bankmain", side = "interface.bankside", transparency = -2)
    return true
}

fun ProtectedAccess.openCollectionBox() {
    ifOpenMainModal("interface.ge_collect")
}
