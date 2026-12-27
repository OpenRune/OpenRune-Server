package org.rsmod.content.skills.magic.spell.attacks.standard

import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.npc.stat.stat
import org.rsmod.api.npc.stat.statBase
import org.rsmod.api.npc.stat.statDrain
import org.rsmod.api.player.lefthand
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.stat.statDrain
import org.rsmod.api.spells.attack.SpellAttack
import org.rsmod.api.spells.attack.SpellAttackManager
import org.rsmod.api.spells.attack.SpellAttackMap
import org.rsmod.api.spells.attack.SpellAttackRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType

/** Confuse, Weaken, Curse and their stronger versions lower one stat the moment they are cast. */
class StatSpells : SpellAttackMap {
    override fun SpellAttackRepository.register(manager: SpellAttackManager) {
        for (spell in StatSpell.entries) {
            register(spell.obj, StatSpellAttack(manager, spell))
        }
    }

    // UNVERIFIED: only Weaken is recorded for a player's cast. The other impact heights follow it,
    // and Vulnerability has no cast animation of its own, so it borrows Curse's.
    private enum class StatSpell(
        val obj: String,
        val stat: String,
        val percent: Int,
        val anim: String,
        val staffAnim: String,
        val casting: String,
        val travel: String,
        val projanim: String,
        val impact: String,
        val castSound: String,
        val hitSound: String,
    ) {
        Confuse(
            obj = "obj.03_confuse",
            stat = "stat.attack",
            percent = 5,
            anim = "seq.human_castconfuse",
            staffAnim = "seq.human_castconfuse_staff",
            casting = "spotanim.confuse_casting",
            travel = "spotanim.confuse_travel",
            projanim = "projanim.confuse",
            impact = "spotanim.confuse_impact",
            castSound = "synth.confuse_cast_and_fire",
            hitSound = "synth.confuse_hit",
        ),
        Weaken(
            obj = "obj.11_weaken",
            stat = "stat.strength",
            percent = 5,
            anim = "seq.human_castweaken",
            staffAnim = "seq.human_castweaken_staff",
            casting = "spotanim.weaken_casting",
            travel = "spotanim.weaken_travel",
            projanim = "projanim.weaken",
            impact = "spotanim.weaken_impact",
            castSound = "synth.weaken_cast_and_fire",
            hitSound = "synth.weaken_hit",
        ),
        Curse(
            obj = "obj.19_curse",
            stat = "stat.defence",
            percent = 5,
            anim = "seq.human_castcurse",
            staffAnim = "seq.human_castcurse_staff",
            casting = "spotanim.curse_casting",
            travel = "spotanim.curse_travel",
            projanim = "projanim.curse",
            impact = "spotanim.curse_impact",
            castSound = "synth.curse_cast_and_fire",
            hitSound = "synth.curse_hit",
        ),
        Vulnerability(
            obj = "obj.66_vulnerability",
            stat = "stat.defence",
            percent = 10,
            anim = "seq.human_castcurse",
            staffAnim = "seq.human_castcurse_staff",
            casting = "spotanim.vulnerability_casting",
            travel = "spotanim.vulnerability_travel",
            projanim = "projanim.vulnerability",
            impact = "spotanim.vulnerability_impact",
            castSound = "synth.vulnerability_cast_and_fire",
            hitSound = "synth.vulnerability_impact",
        ),
        Enfeeble(
            obj = "obj.73_enfeeble",
            stat = "stat.strength",
            percent = 10,
            anim = "seq.human_castenfeeble",
            staffAnim = "seq.human_castenfeeble_staff",
            casting = "spotanim.enfeeble_casting",
            travel = "spotanim.enfeeble_travel",
            projanim = "projanim.enfeeble",
            impact = "spotanim.enfeeble_impact",
            castSound = "synth.enfeeble_cast_and_fire",
            hitSound = "synth.enfeeble_hit",
        ),
        Stun(
            obj = "obj.80_stun",
            stat = "stat.attack",
            percent = 10,
            anim = "seq.human_caststun",
            staffAnim = "seq.human_caststun_staff",
            casting = "spotanim.stun_casting",
            travel = "spotanim.stun_travel",
            projanim = "projanim.stun",
            impact = "spotanim.stun_impact",
            castSound = "synth.stun_cast_and_fire",
            hitSound = "synth.stun_impact",
        ),
    }

    private class StatSpellAttack(
        private val manager: SpellAttackManager,
        private val spell: StatSpell,
    ) : SpellAttack {
        override suspend fun ProtectedAccess.attack(target: Npc, attack: CombatAttack.Spell) {
            cast(target, attack)
        }

        override suspend fun ProtectedAccess.attack(target: Player, attack: CombatAttack.Spell) {
            cast(target, attack)
        }

        private fun ProtectedAccess.cast(target: PathingEntity, attack: CombatAttack.Spell) {
            // UNVERIFIED: the line shown for a target whose stat is already lowered is unknown.
            if (target.isAlreadyLowered()) {
                manager.stopCombat(this)
                return
            }

            val castResult = manager.attemptCast(this, attack)
            if (castResult.isFailure()) {
                return
            }

            player.anim(attack.castAnim(spell.staffAnim, spell.anim), priority = 6)
            spotanim(spell.casting, height = CAST_HEIGHT)

            val proj = manager.spawnProjectile(this, target, spell.travel, spell.projanim)
            val (serverDelay, clientDelay) = proj.durations

            if (manager.rollSplash(this, target, attack, castResult)) {
                manager.playSplashFx(this, target, clientDelay, spell.castSound, soundRadius = 8)
                manager.queueSplashHit(this, target, attack.spell.obj, clientDelay, serverDelay)
                manager.continueCombatIfAutocast(this, target)
                return
            }

            manager.playHitFx(
                source = this,
                target = target,
                clientDelay = clientDelay,
                castSound = spell.castSound,
                soundRadius = 8,
                hitSpot = spell.impact,
                hitSpotHeight = IMPACT_HEIGHT,
                hitSound = spell.hitSound,
            )
            lower(target, player.drainPercent())
            target.retaliateAgainst(player, serverDelay)
            manager.continueCombatIfAutocast(this, target)
        }

        private fun PathingEntity.isAlreadyLowered(): Boolean =
            when (this) {
                is Npc -> stat(spell.stat) < statBase(spell.stat)
                is Player -> stat(spell.stat) < statBase(spell.stat)
            }

        private fun lower(target: PathingEntity, percent: Int) {
            when (target) {
                is Npc -> target.statDrain(spell.stat, constant = 0, percent = percent)
                is Player -> {
                    target.statDrain(spell.stat, constant = 0, percent = percent)
                    target.mes("You feel weakened.")
                }
            }
        }

        private fun Player.drainPercent(): Int {
            val tome = spell == StatSpell.Vulnerability && lefthand.isType("obj.tome_of_water")
            return if (tome) TOME_VULNERABILITY_PERCENT else spell.percent
        }
    }

    private companion object {
        const val CAST_HEIGHT = 92
        const val IMPACT_HEIGHT = 200
        const val TOME_VULNERABILITY_PERCENT = 15
    }
}
