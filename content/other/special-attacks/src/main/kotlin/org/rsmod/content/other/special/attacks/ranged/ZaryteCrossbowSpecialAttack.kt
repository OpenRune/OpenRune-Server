package org.rsmod.content.other.special.attacks.ranged

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.manager.RangedAmmoManager
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.quiver
import org.rsmod.api.specials.SpecialAttackManager
import org.rsmod.api.specials.SpecialAttackMap
import org.rsmod.api.specials.SpecialAttackRepository
import org.rsmod.api.specials.combat.RangedSpecialAttack
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.type.getInvObj
import org.rsmod.game.type.getOrNull

class ZaryteCrossbowSpecialAttack @Inject constructor(private val ammunition: RangedAmmoManager) :
    SpecialAttackMap {
    override fun SpecialAttackRepository.register(manager: SpecialAttackManager) {
        registerRanged("obj.zaryte_xbow", Evoke(manager, ammunition))
    }

    private class Evoke(
        private val manager: SpecialAttackManager,
        private val ammunition: RangedAmmoManager,
    ) : RangedSpecialAttack {
        override suspend fun ProtectedAccess.attack(
            target: Npc,
            attack: CombatAttack.Ranged,
        ): Boolean = evoke(target, attack)

        override suspend fun ProtectedAccess.attack(
            target: Player,
            attack: CombatAttack.Ranged,
        ): Boolean = evoke(target, attack)

        private fun ProtectedAccess.evoke(
            target: PathingEntity,
            attack: CombatAttack.Ranged,
        ): Boolean {
            val weapon = getInvObj(attack.weapon)
            val ammo = getOrNull(player.quiver)
            if (!ammunition.attemptAmmoUsage(player, weapon, ammo)) {
                manager.stopCombat(this)
                return false
            }
            val travel = ammo?.paramOrNull(params.proj_travel)
            if (ammo == null || travel == null) {
                manager.stopCombat(this)
                mes("You are unable to fire your ammunition.")
                return false
            }
            val travelSpot = RSCM.getReverseMapping(RSCMType.SPOTANIM, travel.id)

            anim("seq.zcb_attack")
            spotanim("spotanim.zcb_specialattack", height = 92)

            val projectile = manager.spawnProjectile(this, target, travelSpot, "projanim.bolt")
            val damage =
                manager.rollRangedDamage(
                    source = this,
                    target = target,
                    attack = attack,
                    accuracyMultiplier = EVOKE_ACCURACY_MULTIPLIER,
                    clientDelay = projectile.clientCycles,
                    forceBoltEffect = true,
                )
            manager.giveCombatXp(this, target, attack, damage)
            ammunition.useQuiverAmmo(
                player = player,
                quiverType = ammo,
                dropCoord = target.coords,
                dropDelay = projectile.serverCycles,
            )
            manager.queueRangedHit(
                this,
                target,
                ammo,
                damage,
                projectile.clientCycles,
                projectile.serverCycles,
            )
            manager.continueCombat(this, target)
            return true
        }
    }

    private companion object {
        const val EVOKE_ACCURACY_MULTIPLIER = 2.0
    }
}
