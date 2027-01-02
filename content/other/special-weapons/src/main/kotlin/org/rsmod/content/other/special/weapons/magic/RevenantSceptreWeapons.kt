package org.rsmod.content.other.special.weapons.magic

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.magicLvl
import org.rsmod.api.weapons.MagicWeapon
import org.rsmod.api.weapons.WeaponAttackManager
import org.rsmod.api.weapons.WeaponMap
import org.rsmod.api.weapons.WeaponRepository
import org.rsmod.content.other.special.weapons.ether.EtherCharges
import org.rsmod.content.other.special.weapons.ether.EtherWeapon
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player

class RevenantSceptreWeapons @Inject constructor(private val ether: EtherCharges) : WeaponMap {
    override fun WeaponRepository.register(manager: WeaponAttackManager) {
        register(
            "obj.wild_cave_sceptre_charged",
            Sceptre(manager, ether, EtherWeapon.THAMMARONS_SCEPTRE) { it / 3 - 8 },
        )
        register(
            "obj.wild_cave_accursed_charged",
            Sceptre(manager, ether, EtherWeapon.ACCURSED_SCEPTRE) { it / 3 - 6 },
        )
        register("obj.wild_cave_sceptre_uncharged", UnchargedSceptre(manager))
        register("obj.wild_cave_accursed_uncharged", UnchargedSceptre(manager))
    }

    private class Sceptre(
        private val manager: WeaponAttackManager,
        private val ether: EtherCharges,
        private val weapon: EtherWeapon,
        private val maxHit: (Int) -> Int,
    ) : MagicWeapon {
        override suspend fun ProtectedAccess.attack(
            target: Npc,
            attack: CombatAttack.Staff,
        ): Boolean {
            cast(target, attack)
            return true
        }

        override suspend fun ProtectedAccess.attack(
            target: Player,
            attack: CombatAttack.Staff,
        ): Boolean {
            cast(target, attack)
            return true
        }

        private fun ProtectedAccess.cast(target: PathingEntity, attack: CombatAttack.Staff) {
            if (!ether.spend(this, weapon)) {
                manager.stopCombat(this)
                return
            }

            anim("seq.human_castwave_staff_walkmerge")
            val proj =
                manager.spawnProjectile(
                    this,
                    target,
                    "spotanim.spells_thammaron01_travel01",
                    "projanim.powered_staff",
                )
            val (serverDelay, clientDelay) = proj.durations

            if (manager.rollStaffSplash(this, target, attack)) {
                manager.playSplashFx(this, target, clientDelay, CAST_SOUND, SOUND_RADIUS)
                manager.queueSplashHit(this, target, clientDelay, serverDelay)
            } else {
                val baseMaxHit = maxOf(0, maxHit(player.magicLvl))
                val damage = manager.rollStaffMaxHit(this, target, baseMaxHit)
                manager.playMagicHitFx(
                    source = this,
                    target = target,
                    clientDelay = clientDelay,
                    castSound = CAST_SOUND,
                    soundRadius = SOUND_RADIUS,
                    hitSpot = null,
                    hitSpotHeight = 0,
                    hitSound = null,
                )
                manager.giveCombatXp(this, target, attack, damage)
                manager.queueMagicHit(this, target, damage, clientDelay, serverDelay)
            }
            manager.continueCombat(this, target)
        }
    }

    private class UnchargedSceptre(private val manager: WeaponAttackManager) : MagicWeapon {
        override suspend fun ProtectedAccess.attack(
            target: Npc,
            attack: CombatAttack.Staff,
        ): Boolean {
            terminateAttack()
            return true
        }

        override suspend fun ProtectedAccess.attack(
            target: Player,
            attack: CombatAttack.Staff,
        ): Boolean {
            terminateAttack()
            return true
        }

        private fun ProtectedAccess.terminateAttack() {
            mes("Your sceptre has no revenant ether powering it. You need to charge it first.")
            manager.stopCombat(this)
        }
    }

    private companion object {
        const val CAST_SOUND = "synth.shadow_cast"
        const val SOUND_RADIUS = 10
    }
}
