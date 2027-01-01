package org.rsmod.content.skills.magic.spell.attacks.standard

import dev.openrune.types.ItemServerType
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.spells.attack.SpellAttack
import org.rsmod.api.spells.attack.SpellAttackManager
import org.rsmod.api.spells.attack.SpellAttackMap
import org.rsmod.api.spells.attack.SpellAttackRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.type.getOrNull

class CrumbleUndeadSpell : SpellAttackMap {
    override fun SpellAttackRepository.register(manager: SpellAttackManager) {
        register(spell = "obj.39_crumble_undead", attack = CrumbleUndeadAttack(manager))
    }

    private class CrumbleUndeadAttack(private val manager: SpellAttackManager) : SpellAttack {
        override suspend fun ProtectedAccess.attack(target: Npc, attack: CombatAttack.Spell) {
            if (target.visType.param(params.undead) == 0) {
                refuse()
                return
            }
            cast(target, attack)
        }

        override suspend fun ProtectedAccess.attack(
            target: Player,
            attack: CombatAttack.Spell,
            onCastAccepted: () -> Unit,
        ) {
            refuse()
        }

        private fun ProtectedAccess.refuse() {
            mes("This spell only affects skeletons, zombies, ghosts and shades.")
            manager.stopCombat(this)
        }

        private fun ProtectedAccess.cast(target: Npc, attack: CombatAttack.Spell) {
            val castResult = manager.attemptCast(this, attack)
            if (castResult.isFailure()) {
                return
            }
            player.anim(getOrNull(attack.weapon).castAnim(), priority = 6)
            spotanim("spotanim.crumbleundead_casting", height = 92)

            val proj =
                manager.spawnProjectile(
                    this,
                    target,
                    "spotanim.crumbleundead_travel",
                    "projanim.crumble_undead",
                )
            val (serverDelay, clientDelay) = proj.durations
            val spell = attack.spell.obj

            val splash = manager.rollSplash(this, target, attack, castResult)
            if (splash) {
                manager.playSplashFx(this, target, clientDelay, CAST_SOUND, soundRadius = 8)
                manager.queueSplashHit(this, target, spell, clientDelay, serverDelay)
                manager.continueCombatIfAutocast(this, target)
                return
            }

            // A 0 has to mean a splash: anything the spell lands on may treat the hit as lethal.
            val damage =
                manager.rollMaxHit(this, target, attack, castResult, BASE_MAX_HIT).coerceAtLeast(1)
            manager.playHitFx(
                source = this,
                target = target,
                clientDelay = clientDelay,
                castSound = CAST_SOUND,
                soundRadius = 8,
                hitSpot = "spotanim.crumbleundead_impact",
                hitSpotHeight = 124,
                hitSound = null,
            )
            manager.giveCombatXp(this, target, attack, damage)
            manager.queueMagicHit(this, target, spell, damage, clientDelay, serverDelay)
            manager.continueCombatIfAutocast(this, target)
        }

        private fun ItemServerType?.castAnim(): String =
            if (this != null && isCategoryType("category.staff")) {
                "seq.human_castcrumbleundead_staff"
            } else {
                "seq.human_castcrumbleundead"
            }
    }

    private companion object {
        private const val CAST_SOUND = "synth.crumble_cast_and_fire"
        private const val BASE_MAX_HIT = 15
    }
}
