package org.rsmod.content.other.special.weapons.ranged

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.config.constants
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.weapons.RangedWeapon
import org.rsmod.api.weapons.WeaponAttackManager
import org.rsmod.api.weapons.WeaponMap
import org.rsmod.api.weapons.WeaponRepository
import org.rsmod.content.other.special.weapons.ether.EtherCharges
import org.rsmod.content.other.special.weapons.ether.EtherWeapon
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.type.getInvObj

/** The bows that turn revenant ether into arrows of their own. */
class EtherBowWeapons @Inject constructor(private val ether: EtherCharges) : WeaponMap {
    override fun WeaponRepository.register(manager: WeaponAttackManager) {
        for (weapon in listOf(EtherWeapon.CRAWS_BOW, EtherWeapon.WEBWEAVER_BOW)) {
            val bow = EtherBow(manager, ether, weapon)
            for (form in weapon.forms) {
                register(form.uncharged, bow)
                register(form.charged, bow)
            }
        }
    }

    private class EtherBow(
        private val manager: WeaponAttackManager,
        private val ether: EtherCharges,
        private val weapon: EtherWeapon,
    ) : RangedWeapon {
        override suspend fun ProtectedAccess.attack(
            target: Npc,
            attack: CombatAttack.Ranged,
        ): Boolean {
            shoot(target, attack)
            return true
        }

        override suspend fun ProtectedAccess.attack(
            target: Player,
            attack: CombatAttack.Ranged,
        ): Boolean {
            shoot(target, attack)
            return true
        }

        override fun ProtectedAccess.canAttack(target: Player, attack: CombatAttack.Ranged) =
            ether.canSpend(this, weapon)

        private fun ProtectedAccess.shoot(target: PathingEntity, attack: CombatAttack.Ranged) {
            if (!ether.spend(this, weapon)) {
                manager.stopCombat(this)
                return
            }
            val bow = getInvObj(attack.weapon)
            manager.playWeaponFx(this, attack)
            spotanim(
                bow.param(params.proj_launch).gameval,
                height = 96,
                slot = constants.spotanim_slot_combat,
            )
            val arrow =
                manager.spawnProjectile(
                    source = this,
                    target = target,
                    spotanim = bow.param(params.proj_travel).gameval,
                    projanim = "projanim.arrow",
                )
            val (serverDelay, clientDelay) = arrow.durations

            val damage = manager.rollRangedDamage(this, target, attack)
            manager.giveCombatXp(this, target, attack, damage)
            manager.queueRangedHit(this, target, null, damage, clientDelay, serverDelay)
            manager.continueCombat(this, target)
        }
    }
}
