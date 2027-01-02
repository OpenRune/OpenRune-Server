package org.rsmod.content.other.special.weapons.ether

import jakarta.inject.Inject
import org.rsmod.api.death.PlayerDeathStorageHook
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

/** Ether always drops on a death in the Wilderness, even when the weapon that held it is kept. */
class EtherWeaponDeath @Inject constructor(private val ether: EtherCharges) :
    PlayerDeathStorageHook {
    private val Player.insideWilderness by boolVarBit("varbit.inside_wilderness")

    override fun empty(player: Player, isPvpDeath: Boolean): List<InvObj> {
        if (!player.insideWilderness) return emptyList()
        val lost =
            listOf(player.inv, player.worn).sumOf { inventory ->
                inventory.indices.sumOf { ether.drain(inventory, it) }
            }
        return if (lost == 0) emptyList() else listOf(InvObj(EtherWeapon.ETHER, lost))
    }
}
