package org.rsmod.content.raids.toa.raid

import dev.openrune.ServerCacheManager
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

/**
 * The loot of a player's last raid. It is saved with the player, so what they leave in the vault can
 * still be claimed from the niche in the lobby. Entering another raid destroys it.
 */
internal object ToaRewardChest {
    const val INV = "inv.toa_chests"
    private const val PET = "obj.wardenpet_tumeken"

    private const val OPENED = 0
    private const val SEALED = 1
    private const val SEALED_WITH_PET = 2

    private var Player.nicheOpen by boolVarBit("varbit.toa_should_have_loot")
    private var Player.seal by intVarp("varp.toa_reward_chest_seal")

    val Player.rewardChest: Inventory
        get() = invMap.getOrPut(INV)

    fun clear(player: Player) {
        player.rewardChest.fillNulls()
        player.seal = OPENED
        refreshNiche(player)
    }

    fun seal(player: Player, withPet: Boolean) {
        player.seal = if (withPet) SEALED_WITH_PET else SEALED
        refreshNiche(player)
    }

    private fun refreshNiche(player: Player) {
        player.nicheOpen = player.rewardChest.isNotEmpty()
    }

    fun unseal(player: Player, pets: PetRewards, witnesses: List<Player>) {
        val seal = player.seal
        if (seal == OPENED) return
        player.seal = OPENED
        player.personalContribution = 0
        if (seal == SEALED_WITH_PET && pets.give(player, PET)) {
            CollectionLog.grant(player, PET)
            announce(player, PET, witnesses)
        }
        for (obj in player.rewardChest.filterNotNull { true }) {
            CollectionLog.grant(player, obj.id, obj.count)
        }
    }

    fun announce(winner: Player, obj: String, witnesses: List<Player>) {
        val name = ServerCacheManager.getItem(obj)?.name ?: return
        for (player in witnesses) {
            player.mes(
                "<col=ef1020>${winner.displayName}</col> found something special: " +
                    "<col=ef1020>$name</col>"
            )
        }
    }
}
