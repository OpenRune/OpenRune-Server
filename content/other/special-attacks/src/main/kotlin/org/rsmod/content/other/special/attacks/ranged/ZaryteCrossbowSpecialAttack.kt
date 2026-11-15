package org.rsmod.content.other.special.attacks.ranged

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.manager.RangedAmmoManager
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.quiver
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.specials.SpecialAttackManager
import org.rsmod.api.specials.SpecialAttackMap
import org.rsmod.api.specials.SpecialAttackRepository
import org.rsmod.api.specials.combat.RangedSpecialAttack
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.type.getInvObj
import org.rsmod.game.type.getOrNull

object ZaryteBoltProcs {
    const val EVOKE_ACCURACY_MULTIPLIER = 2.0
    const val RUBY_PERCENT = 22
    const val RUBY_CAP = 110
    const val RUBY_PERCENT_PLAIN = 20
    const val RUBY_CAP_PLAIN = 100
    const val DIAMOND_MAX_HIT_PERCENT = 126

    fun rubyDamage(currentHitpoints: Int, zaryte: Boolean): Int {
        val percent = if (zaryte) RUBY_PERCENT else RUBY_PERCENT_PLAIN
        val cap = if (zaryte) RUBY_CAP else RUBY_CAP_PLAIN
        return minOf(currentHitpoints * percent / 100, cap)
    }

    fun diamondMaxHit(maxHit: Int, zaryte: Boolean): Int =
        if (zaryte) maxHit * DIAMOND_MAX_HIT_PERCENT / 100 else maxHit * 115 / 100
}

class ZaryteCrossbowSpecialAttack @Inject constructor(private val ammunition: RangedAmmoManager) :
    SpecialAttackMap {
    override fun SpecialAttackRepository.register(manager: SpecialAttackManager) {
        registerRanged("obj.zaryte_xbow", Evoke(manager, ammunition))
    }

    private class Evoke(
        private val manager: SpecialAttackManager,
        private val ammunition: RangedAmmoManager,
    ) : RangedSpecialAttack {
        private val rubyIds = RUBY_BOLTS.map { RSCM.getRSCM(it) }.toSet()
        private val diamondIds = DIAMOND_BOLTS.map { RSCM.getRSCM(it) }.toSet()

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
            val landed =
                manager.rollRangedAccuracy(
                    source = this,
                    target = target,
                    attackType = attack.type,
                    attackStyle = attack.style,
                    blockType = attack.type,
                    multiplier = ZaryteBoltProcs.EVOKE_ACCURACY_MULTIPLIER,
                )
            var damage = 0
            if (landed) {
                val maxHit =
                    manager.calculateRangedMaxHit(
                        source = this,
                        target = target,
                        attackType = attack.type,
                        attackStyle = attack.style,
                        multiplier = 1.0,
                        boltSpecDamage = 0,
                    )
                damage =
                    when {
                        (ammo.id in rubyIds) ->
                            ZaryteBoltProcs.rubyDamage(currentHitpoints(target), zaryte = true)
                        (ammo.id in diamondIds) ->
                            random.of(0..ZaryteBoltProcs.diamondMaxHit(maxHit, zaryte = true))
                        else -> random.of(0..maxHit)
                    }
            }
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

        private fun currentHitpoints(target: PathingEntity): Int =
            when (target) {
                is Npc -> target.hitpoints
                is Player -> target.hitpoints
                else -> 0
            }
    }
}

private val RUBY_BOLTS =
    listOf(
        "obj.xbows_crossbow_bolts_adamantite_tipped_ruby_enchanted",
        "obj.dragon_bolts_enchanted_ruby",
    )

private val DIAMOND_BOLTS =
    listOf(
        "obj.xbows_crossbow_bolts_adamantite_tipped_diamond_enchanted",
        "obj.dragon_bolts_enchanted_diamond",
    )
