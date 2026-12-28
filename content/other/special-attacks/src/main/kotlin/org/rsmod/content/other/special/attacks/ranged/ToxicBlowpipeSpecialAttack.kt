package org.rsmod.content.other.special.attacks.ranged

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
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
import org.rsmod.api.player.stat.statHeal
import org.rsmod.api.player.worn.ToxicBlowpipe
import org.rsmod.api.random.GameRandom
import org.rsmod.api.specials.SpecialAttackManager
import org.rsmod.api.specials.SpecialAttackMap
import org.rsmod.api.specials.SpecialAttackRepository
import org.rsmod.api.specials.combat.RangedSpecialAttack
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType

class ToxicBlowpipeSpecialAttack @Inject constructor(private val random: GameRandom) :
    SpecialAttackMap {
    override fun SpecialAttackRepository.register(manager: SpecialAttackManager) {
        for (pipe in ToxicBlowpipe.LOADED_PIPES) {
            registerRanged(pipe, ToxicSiphon(manager, random))
        }
    }

    private class ToxicSiphon(
        private val manager: SpecialAttackManager,
        private val random: GameRandom,
    ) : RangedSpecialAttack {
        override suspend fun ProtectedAccess.attack(
            target: Npc,
            attack: CombatAttack.Ranged,
        ): Boolean = siphon(target, attack)

        override suspend fun ProtectedAccess.attack(
            target: Player,
            attack: CombatAttack.Ranged,
        ): Boolean = siphon(target, attack)

        private fun ProtectedAccess.siphon(
            target: PathingEntity,
            attack: CombatAttack.Ranged,
        ): Boolean {
            val pipe = player.worn[Wearpos.RightHand.slot]
            if (pipe == null || !ToxicBlowpipe.isLoaded(pipe) || ToxicBlowpipe.scales(pipe) <= 0) {
                manager.stopCombat(this)
                mes("Your blowpipe needs to be charged with Zulrah's scales.")
                return false
            }
            val dart = ToxicBlowpipe.dartItem(pipe)
            if (ToxicBlowpipe.dartCount(pipe) <= 0 || dart == null) {
                manager.stopCombat(this)
                mes("Your blowpipe contains no darts.")
                return false
            }
            val projectileType =
                if (dart.paramOrNull(params.proj_travel) != null) {
                    dart
                } else {
                    ToxicBlowpipe.dartItem(
                        ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 6, 1, 1)
                    ) ?: dart
                }
            val travel = projectileType.paramOrNull(params.proj_travel)
            if (travel == null) {
                manager.stopCombat(this)
                mes("You are unable to fire your ammunition.")
                return false
            }

            anim("seq.toxic_blowpipe_special_updated")
            soundSynth("synth.snake_hit")
            spotanim(
                "spotanim.toxic_blowpipe_specialattack",
                height = 96,
                slot = constants.spotanim_slot_combat,
            )
            val travelName = RSCM.getReverseMapping(RSCMType.SPOTANIM, travel.id)
            val proj = manager.spawnProjectile(this, target, travelName, "projanim.thrown")
            val damage =
                manager.rollRangedDamage(
                    source = this,
                    target = target,
                    attack = attack,
                    accuracyMultiplier = ACCURACY_MULTIPLIER,
                    maxHitMultiplier = DAMAGE_MULTIPLIER,
                    clientDelay = proj.clientCycles,
                )
            manager.giveCombatXp(this, target, attack, damage)
            manager.queueRangedHit(
                this,
                target,
                dart,
                damage,
                proj.clientCycles,
                proj.serverCycles,
            )
            if (damage > 0) {
                tryVenom(target)
                statHeal("stat.hitpoints", constant = damage / 2, percent = 0)
            }
            consumeShot(pipe)
            manager.continueCombat(this, target)
            return true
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
    }

    private companion object {
        const val ACCURACY_MULTIPLIER = 2.0
        const val DAMAGE_MULTIPLIER = 1.5
        const val VENOM_ODDS = 4
        val SERPENTINE_HELMS =
            arrayOf(
                "obj.serpentine_helm_charged",
                "obj.serpentine_helm_charged_cyan",
                "obj.serpentine_helm_charged_red",
            )
    }
}
