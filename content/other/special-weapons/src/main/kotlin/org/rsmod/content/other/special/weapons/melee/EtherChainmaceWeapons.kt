package org.rsmod.content.other.special.weapons.melee

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.weapons.MeleeWeapon
import org.rsmod.api.weapons.WeaponAttackManager
import org.rsmod.api.weapons.WeaponMap
import org.rsmod.api.weapons.WeaponRepository
import org.rsmod.content.other.special.weapons.ether.EtherCharges
import org.rsmod.content.other.special.weapons.ether.EtherWeapon
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/** The chainmaces hit like any other weapon, but use up revenant ether once activated. */
class EtherChainmaceWeapons @Inject constructor(private val ether: EtherCharges) : WeaponMap {
    override fun WeaponRepository.register(manager: WeaponAttackManager) {
        for (weapon in EtherWeapon.CHAINMACES) {
            for (form in weapon.forms) {
                register(form.charged, EtherChainmace(manager, ether, weapon))
            }
        }
    }

    private class EtherChainmace(
        private val manager: WeaponAttackManager,
        private val ether: EtherCharges,
        private val weapon: EtherWeapon,
    ) : MeleeWeapon {
        override suspend fun ProtectedAccess.attack(
            target: Npc,
            attack: CombatAttack.Melee,
        ): Boolean = outOfEther()

        override suspend fun ProtectedAccess.attack(
            target: Player,
            attack: CombatAttack.Melee,
        ): Boolean = outOfEther()

        override fun ProtectedAccess.canAttack(target: Player, attack: CombatAttack.Melee) =
            ether.canSpend(this, weapon)

        private fun ProtectedAccess.outOfEther(): Boolean {
            if (ether.spend(this, weapon)) return false
            manager.stopCombat(this)
            return true
        }
    }
}
