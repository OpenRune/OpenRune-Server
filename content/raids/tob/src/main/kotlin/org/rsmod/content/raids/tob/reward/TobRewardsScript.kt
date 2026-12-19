package org.rsmod.content.raids.tob.reward

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.raids.tob.raid.TobEncounters
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The vault's chests, its loot interface, the crystal out, and the Rewards Chest in Ver Sinhaza. */
class TobRewardsScript
@Inject
constructor(
    private val encounters: TobEncounters,
    private val raids: TobRaids,
    private val rewards: TobRewards,
    private val random: GameRandom,
) : PluginScript() {
    override fun ScriptContext.startup() {
        encounters.register(TobRoom.Vault) { raid, raids -> TobVaultFight(raid, raids, rewards, random) }
        for (chest in TobVaultFight.CHEST_LOCS) onOpLoc1(chest) { useChest(it.loc) }
        onOpLoc1(TobVaultFight.OPENED) { useChest(it.loc) }
        onOpLoc1(TobVaultFight.OPENED_UNIQUE) { useChest(it.loc) }
        onOpLoc1(TELEPORT_CRYSTAL) { leave() }
        onOpLoc1(CLAIM_CHEST) { claim() }

        onIfModalButton(ITEMS) { takeItem(it) }
        onIfModalButton("component.tob_chests:inventory") { takeAll() }
        onIfModalButton("component.tob_chests:bank") { bankAll() }
        onIfModalButton("component.tob_chests:discard") { discardAll() }
        onIfClose(REWARD_INTERFACE) { player.stopInvTransmit(rewards.rewards(player)) }
        onPlayerLogin { rewards.refreshClaimChest(player) }
        onPlayerLogout { rewards.lose(player) }
    }

    private val ProtectedAccess.vault: TobVaultFight?
        get() {
            val raid = raids.of(player) ?: return null
            if (raid.member(player).room != TobRoom.Vault) return null
            return raid.fight as? TobVaultFight
        }

    private suspend fun ProtectedAccess.useChest(loc: BoundLocInfo) {
        val vault = vault ?: return
        val slot = vault.slotAt(loc.coords)
        if (slot < 0) return
        if (!vault.isOwn(player, slot)) {
            mes("This isn't your chest!")
            return
        }
        if (vault.isOpened(slot)) {
            openRewards()
            return
        }
        anim(OPEN_SEQ)
        delay(1)
        vault.open(slot)
        openRewards()
    }

    private fun ProtectedAccess.openRewards() {
        rewards.claimPet(player)
        if (rewards.isEmpty(player)) {
            mes("Your reward chest is empty.")
            return
        }
        val pile = rewards.rewards(player)
        invTransmit(pile)
        ifOpenMainModal(REWARD_INTERFACE)
        player.runClientScript(
            INV_INIT.asRSCM(RSCMType.CLIENTSCRIPT),
            ITEMS.asRSCM(RSCMType.COMPONENT),
            REWARD_INV.asRSCM(RSCMType.INV),
            COLUMNS,
            ROWS,
            0,
            NO_COMPONENT,
            "Take",
            "",
            "",
            "",
            "",
        )
        ifSetEvents("component.tob_chests:inventory", -1..-1, IfEvent.Op1)
        ifSetEvents("component.tob_chests:bank", -1..-1, IfEvent.Op6)
        ifSetEvents("component.tob_chests:discard", -1..-1, IfEvent.Op6)
        ifSetEvents(ITEMS, 0 until pile.size, IfEvent.Op1, IfEvent.Op10)
    }

    private fun ProtectedAccess.takeItem(button: IfModalButton) {
        when (button.op) {
            IfButtonOp.Op1 -> {
                rewards.move(player, button.comsub, Int.MAX_VALUE, inv, banking = false)
                finishClaim()
            }
            IfButtonOp.Op10 -> button.obj?.let { mes(it.examine) }
            else -> Unit
        }
    }

    private fun ProtectedAccess.takeAll() {
        if (rewards.isEmpty(player)) {
            mes("Your reward chest is empty.")
            return
        }
        rewards.moveAll(player, inv, banking = false)
        if (!rewards.isEmpty(player)) mes("You don't have enough inventory space.")
        finishClaim()
    }

    private fun ProtectedAccess.bankAll() {
        rewards.moveAll(player, bank, banking = true)
        if (!rewards.isEmpty(player)) mes("You need more space in your bank.")
        finishClaim()
    }

    private suspend fun ProtectedAccess.discardAll() {
        if (rewards.isEmpty(player)) return
        val destroy =
            choice2(
                "<col=ff0000>DESTROY!",
                true,
                "Cancel",
                false,
                title = "Are you sure you want to destroy the items?",
            )
        if (!destroy) {
            openRewards()
            return
        }
        rewards.discardAll(player)
        finishClaim()
    }

    private fun ProtectedAccess.finishClaim() {
        if (rewards.isEmpty(player)) ifClose()
    }

    private suspend fun ProtectedAccess.leave() {
        if (raids.of(player) == null) return
        val leave =
            choice2(
                "Leave the Theatre.",
                true,
                "Stay in the Theatre.",
                false,
                title = "Make sure you've collected all your stuff!",
            )
        if (!leave) return
        if (!rewards.isEmpty(player)) {
            mes(
                "Your unclaimed rewards can be collected from the Rewards Chest by the bank in " +
                    "Ver Sinhaza."
            )
        }
        raids.leave(player, "")
    }

    private fun ProtectedAccess.claim() {
        if (rewards.isEmpty(player)) {
            mes("You have nothing to collect.")
            return
        }
        openRewards()
    }

    private companion object {
        const val REWARD_INTERFACE = "interface.tob_chests"
        const val REWARD_INV = TobRewards.REWARD_INV
        const val ITEMS = "component.tob_chests:items"
        const val INV_INIT = "clientscript.[clientscript,interface_inv_init]"
        const val COLUMNS = 2
        const val ROWS = 3
        const val NO_COMPONENT = -1
        const val OPEN_SEQ = "seq.human_openchest"
        const val TELEPORT_CRYSTAL = "loc.tob_treasureroom_teleportout"
        const val CLAIM_CHEST = "loc.tob_rewards_chest_lobby_multi"
    }
}
