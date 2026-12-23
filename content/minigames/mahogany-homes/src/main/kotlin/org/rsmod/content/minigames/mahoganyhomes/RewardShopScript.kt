package org.rsmod.content.minigames.mahoganyhomes

import dev.openrune.definition.type.widget.IfEvent
import org.rsmod.api.enums.MahoganyHomesEnums.mahogany_homes_reward_costs
import org.rsmod.api.enums.NamedEnums.mahogany_homes_rewards
import org.rsmod.api.player.output.UpdateInventory
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onIfModalButton
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class RewardShopScript : PluginScript() {
    override fun ScriptContext.startup() {
        onIfModalButton(CONFIRM) { buyReward(it.comsub) }
    }

    private companion object {
        const val CONFIRM = "component.construction_contract_shop:confirm"
    }
}

private var Player.shownPoints by intVarp("varp.if1")

/** The interface reads the points from a varp and each price from the amount in a list of items. */
internal fun ProtectedAccess.openRewardShop() {
    if (!player.joinedCompany) return
    player.shownPoints = player.carpenterPoints
    val prices = Inventory("inv.castlewars_trade_coins")
    for ((slot, cost) in mahogany_homes_reward_costs.backing) {
        prices[slot] = InvObj("obj.burntfish1", cost ?: continue)
    }
    UpdateInventory.updateInvFull(player, prices)
    ifOpenMainModal("interface.construction_contract_shop")
    ifSetEvents(
        "component.construction_contract_shop:confirm",
        0 until mahogany_homes_rewards.backing.size,
        IfEvent.Op1,
    )
}

/** Returns whether the reward was handed over. */
internal fun ProtectedAccess.buyReward(slot: Int): Boolean {
    val reward = mahogany_homes_rewards.backing[slot] ?: return false
    val cost = mahogany_homes_reward_costs.backing[slot] ?: return false
    // UNVERIFIED: no recording buys a reward, so what a refusal or a purchase says is unknown.
    if (player.carpenterPoints < cost) {
        return false
    }
    if (invAdd(inv, reward.gameval).failure) {
        mes("You don't have enough inventory space.")
        return false
    }
    player.carpenterPoints -= cost
    player.shownPoints = player.carpenterPoints
    return true
}
