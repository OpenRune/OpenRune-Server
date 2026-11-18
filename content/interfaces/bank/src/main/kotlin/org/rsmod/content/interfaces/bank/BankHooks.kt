package org.rsmod.content.interfaces.bank

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.module.PluginModule

interface BankHook {
    fun opened(player: Player) {}

    fun closed(player: Player) {}

    /** Op1 (View/Configure) on a bankside obj; returns true when the hook switched the view. */
    fun banksideView(access: ProtectedAccess, slot: Int): Boolean = false

    /** Returns true when the hook stored the obj itself, so the bank must not deposit it. */
    fun deposit(access: ProtectedAccess, from: Inventory, slot: Int, count: Int): Boolean = false
}

class BankModule : PluginModule() {
    override fun bind() {
        newSetBinding<BankHook>()
    }
}
