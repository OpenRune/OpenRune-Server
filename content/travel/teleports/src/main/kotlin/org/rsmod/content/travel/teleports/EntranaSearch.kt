package org.rsmod.content.travel.teleports

import dev.openrune.ServerCacheManager
import dev.openrune.util.Wearpos
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.inv.InvObj

/** Saradomin's edict on Entrana: nothing that is worn and gives a combat bonus. */
object EntranaSearch {
    fun ProtectedAccess.carriesWeaponsOrArmour(): Boolean =
        inv.any { it != null && it.isWeaponOrArmour() } ||
            worn.any { it != null && it.isWeaponOrArmour() }

    private fun InvObj.isWeaponOrArmour(): Boolean {
        val type = ServerCacheManager.getItem(id) ?: return false
        if (type.wearpos1 == -1 || type.wearpos1 in ALLOWED_SLOTS) {
            return false
        }
        return COMBAT_BONUSES.any { (type.paramOrNull(it) ?: 0) != 0 }
    }

    private val ALLOWED_SLOTS = setOf(Wearpos.Front.slot, Wearpos.Ring.slot)
    private val COMBAT_BONUSES =
        listOf(
            params.attack_stab,
            params.attack_slash,
            params.attack_crush,
            params.attack_magic,
            params.attack_ranged,
            params.defence_stab,
            params.defence_slash,
            params.defence_crush,
            params.defence_magic,
            params.defence_ranged,
            params.melee_strength,
            params.ranged_strength,
            params.magic_damage,
        )
}
