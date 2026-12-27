package org.rsmod.content.skills.magic.spell.attacks.standard

import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.spells.attack.SpellAttack
import org.rsmod.api.spells.attack.SpellAttackManager
import org.rsmod.api.spells.attack.SpellAttackMap
import org.rsmod.api.spells.attack.SpellAttackRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType

class MagicDartSpell : SpellAttackMap {
    override fun SpellAttackRepository.register(manager: SpellAttackManager) {
        register("obj.50_magic_dart", MagicDartAttack(manager))
    }

    private class MagicDartAttack(private val manager: SpellAttackManager) : SpellAttack {
        override suspend fun ProtectedAccess.attack(target: Npc, attack: CombatAttack.Spell) {
            cast(target, attack)
        }

        override suspend fun ProtectedAccess.attack(target: Player, attack: CombatAttack.Spell) {
            cast(target, attack)
        }

        private fun ProtectedAccess.cast(target: PathingEntity, attack: CombatAttack.Spell) {
            if (player.statBase("stat.slayer") < SLAYER_LEVEL) {
                manager.stopCombat(this)
                // UNVERIFIED: the wiki gives the level but not the line.
                mes("You need a Slayer level of $SLAYER_LEVEL to cast this spell.")
                return
            }

            val castResult = manager.attemptCast(this, attack)
            if (castResult.isFailure()) {
                return
            }

            // UNVERIFIED: no recording of a player's cast; the flight is that of the other spells.
            player.anim("seq.slayer_magicdart_cast", priority = 6)
            val enchanted = player.righthand.isType("obj.slayer_staff_enchanted")
            val splash = manager.rollSplash(this, target, attack, castResult)
            val travel =
                if (enchanted && !splash) "spotanim.slayer_magicdart_enchanted_travel"
                else "spotanim.slayer_magicdart_travel"
            val proj = manager.spawnProjectile(this, target, travel, "projanim.magic_spell")
            val (serverDelay, clientDelay) = proj.durations
            val spellObj = attack.spell.obj

            if (splash) {
                manager.playSplashFx(this, target, clientDelay, CAST_SOUND, soundRadius = 8)
                manager.queueSplashHit(this, target, spellObj, clientDelay, serverDelay)
                manager.continueCombatIfAutocast(this, target)
                return
            }

            val damage = manager.rollMaxHit(this, target, attack, castResult, baseMaxHit = 0)
            manager.playHitFx(
                source = this,
                target = target,
                clientDelay = clientDelay,
                castSound = CAST_SOUND,
                soundRadius = 8,
                hitSpot =
                    if (enchanted) "spotanim.slayer_magicdart_enchanted_impact"
                    else "spotanim.slayer_magicdart_impact",
                hitSpotHeight = 124,
                hitSound = "synth.magic_dart_hit",
            )
            manager.giveCombatXp(this, target, attack, damage)
            manager.queueMagicHit(this, target, spellObj, damage, clientDelay, serverDelay)
            manager.continueCombatIfAutocast(this, target)
        }
    }

    private companion object {
        const val SLAYER_LEVEL = 55
        const val CAST_SOUND = "synth.magic_dart_fire"
    }
}
