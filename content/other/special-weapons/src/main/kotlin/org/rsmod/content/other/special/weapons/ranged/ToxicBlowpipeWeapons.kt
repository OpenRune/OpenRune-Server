package org.rsmod.content.other.special.weapons.ranged

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.ranged.RangedAmmunition
import org.rsmod.api.config.constants
import org.rsmod.api.config.refs.params
import org.rsmod.api.mechanics.toxins.impl.NpcVenom
import org.rsmod.api.mechanics.toxins.impl.PlayerVenom
import org.rsmod.api.player.hat
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.worn.ToxicBlowpipe
import org.rsmod.api.random.GameRandom
import org.rsmod.api.weapons.RangedWeapon
import org.rsmod.api.weapons.WeaponAttackManager
import org.rsmod.api.weapons.WeaponMap
import org.rsmod.api.weapons.WeaponRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType

class ToxicBlowpipeWeapons @Inject constructor(private val random: GameRandom) : WeaponMap {
    override fun WeaponRepository.register(manager: WeaponAttackManager) {
        for (pipe in ToxicBlowpipe.LOADED_PIPES) {
            register(pipe, ToxicBlowpipeWeapon(manager, random))
        }
        for (pipe in ToxicBlowpipe.EMPTY_PIPES) {
            register(pipe, EmptyBlowpipe(manager))
        }
    }

    private class ToxicBlowpipeWeapon(
        private val manager: WeaponAttackManager,
        private val random: GameRandom,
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

        private fun ProtectedAccess.shoot(target: PathingEntity, attack: CombatAttack.Ranged) {
            val pipe = player.worn[Wearpos.RightHand.slot]
            if (pipe == null || !ToxicBlowpipe.isLoaded(pipe) || ToxicBlowpipe.scales(pipe) <= 0) {
                manager.stopCombat(this)
                mes("Your blowpipe needs to be charged with Zulrah's scales.")
                return
            }
            val dart = ToxicBlowpipe.dartItem(pipe)
            if (ToxicBlowpipe.dartCount(pipe) <= 0 || dart == null) {
                manager.stopCombat(this)
                mes("Your blowpipe contains no darts.")
                return
            }

            manager.playWeaponFx(this, attack)
            val projectileType = projectileDart(dart)
            val travel = projectileType.paramOrNull(params.proj_travel)
            if (travel == null) {
                manager.stopCombat(this)
                mes("You are unable to fire your ammunition.")
                return
            }
            val launch = projectileType.paramOrNull(params.proj_launch)?.id ?: NULL_SPOTANIM
            val launchName =
                launch.takeUnless { it == NULL_SPOTANIM }?.let {
                    RSCM.getReverseMapping(RSCMType.SPOTANIM, it)
                }
            spotanim(launchName, height = 96, slot = constants.spotanim_slot_combat)
            val travelName = RSCM.getReverseMapping(RSCMType.SPOTANIM, travel.id)
            val proj = manager.spawnProjectile(this, target, travelName, "projanim.thrown")
            val (serverDelay, clientDelay) = proj.durations

            val damage = manager.rollRangedDamage(this, target, attack)
            manager.giveCombatXp(this, target, attack, damage)
            manager.queueRangedHit(this, target, dart, damage, clientDelay, serverDelay)
            if (damage > 0) {
                tryVenom(target)
            }
            consumeShot(pipe)
            manager.continueCombat(this, target)
        }

        private fun ProtectedAccess.consumeShot(pipe: InvObj) {
            val prevDarts = ToxicBlowpipe.dartCount(pipe)
            val prevScales = ToxicBlowpipe.scales(pipe)
            val saved = random.of(maxExclusive = 100) < RangedAmmunition.ammoRecoveryRate(player)
            val saveScale = random.of(maxExclusive = 3) == 0
            val updated = ToxicBlowpipe.consumeShot(pipe, saved, saveScale)
            player.worn[Wearpos.RightHand.slot] = updated
            player.rebuildAppearance()
            val dartCount = ToxicBlowpipe.dartCount(updated)
            val scales = ToxicBlowpipe.scales(updated)
            if (prevDarts > 100 && dartCount <= 100 && dartCount > 0) {
                mes("Your blowpipe has 100 darts left.")
            }
            val onePercent = ToxicBlowpipe.MAX_CHARGES / 100
            if (prevScales > onePercent && scales in 1..onePercent) {
                mes("Your blowpipe has 1% scales left.")
            }
            if (scales <= 0 || dartCount <= 0) {
                mes("Your blowpipe has run out of scales and darts.")
            }
        }

        private fun ProtectedAccess.tryVenom(target: PathingEntity) {
            val serpentine = SERPENTINE_HELMS.any { player.hat.isType(it) }
            if (!(serpentine && target is Npc) && !random.randomBoolean(VENOM_ODDS)) {
                return
            }
            when (target) {
                is Npc -> NpcVenom.tryVenom(target)
                is Player -> PlayerVenom.tryVenom(target)
            }
        }

        private fun projectileDart(dart: ItemServerType): ItemServerType {
            if (dart.paramOrNull(params.proj_travel) != null) {
                return dart
            }
            return ToxicBlowpipe.dartItem(
                ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 6, 1, 1)
            ) ?: dart
        }
    }

    private class EmptyBlowpipe(private val manager: WeaponAttackManager) : RangedWeapon {
        override suspend fun ProtectedAccess.attack(
            target: Npc,
            attack: CombatAttack.Ranged,
        ): Boolean {
            refuse()
            return true
        }

        override suspend fun ProtectedAccess.attack(
            target: Player,
            attack: CombatAttack.Ranged,
        ): Boolean {
            refuse()
            return true
        }

        private fun ProtectedAccess.refuse() {
            mes("Your blowpipe needs to be charged with Zulrah's scales.")
            manager.stopCombat(this)
        }
    }

    private companion object {
        const val NULL_SPOTANIM = 0xFFFF
        const val VENOM_ODDS = 4
        val SERPENTINE_HELMS =
            arrayOf(
                "obj.serpentine_helm_charged",
                "obj.serpentine_helm_charged_cyan",
                "obj.serpentine_helm_charged_red",
            )
    }
}
