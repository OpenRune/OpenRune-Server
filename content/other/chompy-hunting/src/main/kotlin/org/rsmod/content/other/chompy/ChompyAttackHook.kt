package org.rsmod.content.other.chompy

import dev.openrune.ServerCacheManager
import dev.openrune.util.WeaponCategory
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.player.righthand
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/** Which arrows an ogre bow takes is left to the bow's own ammunition check. */
class ChompyAttackHook : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult {
        val kind = npc.huntBird
        if (kind == null || OGRE_BOWS.any { it in player.worn }) {
            return NpcAttackValidateResult.Pass
        }
        val bird = if (kind === CHOMPY) "Chompy Bird" else npc.name
        val weapon = player.righthand?.let { ServerCacheManager.getItem(it.id) }
        val message =
            when (weapon?.weaponCategory) {
                null -> "You'll need a weapon to try and attack this beast."
                WeaponCategory.Staff,
                WeaponCategory.BladedStaff,
                WeaponCategory.PoweredStaff,
                WeaponCategory.Spellblade -> "Magic simply won't affect this beast!"
                WeaponCategory.Bow,
                WeaponCategory.Crossbow,
                WeaponCategory.Thrown,
                WeaponCategory.Chinchompas,
                WeaponCategory.Salamander,
                WeaponCategory.Gun ->
                    "Your ranged weapon isn't powerful enough to hurt the ${npc.name}."
                else -> "The $bird is too quick for your melee weapon."
            }
        return NpcAttackValidateResult.Deny(message)
    }
}
