package org.rsmod.content.skills.magic.spell.attacks.standard

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.combat.commons.npc.queueCombatRetaliate
import org.rsmod.api.combat.commons.player.queueCombatRetaliate
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.hat
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.legs
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.torso
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.spells.attack.SpellAttack
import org.rsmod.api.spells.attack.SpellAttackManager
import org.rsmod.api.spells.attack.SpellAttackMap
import org.rsmod.api.spells.attack.SpellAttackRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.game.queue.WorldQueueList

/** Bind, Snare and Entangle hold their target from the tick of the cast, before they land. */
class HoldSpells
@Inject
constructor(
    private val random: GameRandom,
    private val worldRepo: WorldRepository,
    private val worldQueues: WorldQueueList,
) : SpellAttackMap {
    override fun SpellAttackRepository.register(manager: SpellAttackManager) {
        for (spell in HoldSpell.entries) {
            register(spell.obj, HoldSpellAttack(manager, spell))
        }
    }

    private enum class HoldSpell(
        val obj: String,
        val ticks: Int,
        val maxHit: Int,
        val landedXp: Double,
        val impact: String,
        val castSound: String,
        val hitSound: String,
    ) {
        Bind(
            obj = "obj.20_bind",
            ticks = 8,
            maxHit = 0,
            landedXp = 1.0,
            impact = "spotanim.bind_impact",
            castSound = "synth.bind_cast",
            hitSound = "synth.bind_impact",
        ),
        Snare(
            obj = "obj.50_snare",
            ticks = 16,
            maxHit = 2,
            landedXp = 1.0,
            impact = "spotanim.snare_impact",
            castSound = "synth.snare_cast_and_fire",
            hitSound = "synth.snare_impact",
        ),
        Entangle(
            obj = "obj.79_entangle",
            ticks = 24,
            maxHit = 5,
            landedXp = 19.0,
            impact = "spotanim.entangle_impact",
            castSound = "synth.entangle_cast_and_fire",
            hitSound = "synth.entangle_hit",
        ),
    }

    private inner class HoldSpellAttack(
        private val manager: SpellAttackManager,
        private val spell: HoldSpell,
    ) : SpellAttack {
        override suspend fun ProtectedAccess.attack(target: Npc, attack: CombatAttack.Spell) {
            cast(target, attack)
        }

        override suspend fun ProtectedAccess.attack(target: Player, attack: CombatAttack.Spell) {
            cast(target, attack)
        }

        private fun ProtectedAccess.cast(target: PathingEntity, attack: CombatAttack.Spell) {
            val refusal = target.holdRefusal()
            if (refusal != null) {
                manager.stopCombat(this)
                mes(refusal)
                return
            }

            val castResult = manager.attemptCast(this, attack)
            if (castResult.isFailure()) {
                return
            }

            val staffAnim = "seq.human_castentangle_staff"
            player.anim(attack.castAnim(staffAnim, "seq.human_castentangle"), priority = 6)
            spotanim("spotanim.entangle_casting", height = CAST_HEIGHT)

            val travel = "spotanim.entangle_travel"
            val proj = manager.spawnProjectile(this, target, travel, "projanim.bind")
            val (serverDelay, clientDelay) = proj.durations
            val spellObj = attack.spell.obj

            if (manager.rollSplash(this, target, attack, castResult)) {
                manager.playSplashFx(this, target, clientDelay, spell.castSound, soundRadius = 8)
                manager.queueSplashHit(this, target, spellObj, clientDelay, serverDelay)
                manager.continueCombatIfAutocast(this, target)
                return
            }

            statAdvance("stat.magic", spell.landedXp)
            manager.playHitFx(
                source = this,
                target = target,
                clientDelay = clientDelay,
                castSound = spell.castSound,
                soundRadius = 8,
                hitSpot = spell.impact,
                hitSpotHeight = IMPACT_HEIGHT,
                hitSound = spell.hitSound.takeIf { spell != HoldSpell.Bind },
            )
            if (spell == HoldSpell.Bind) {
                // Recorded with the ticks until it lands where every other spell sends client cycles.
                worldRepo.soundArea(target, spell.hitSound, delay = serverDelay - 1, radius = 10)
                target.retaliateAgainst(player, serverDelay)
            } else {
                val damage = manager.rollMaxHit(this, target, attack, castResult, spell.maxHit)
                manager.giveCombatXp(this, target, attack, damage)
                manager.queueMagicHit(this, target, spellObj, damage, clientDelay, serverDelay)
            }
            hold(target, spell.ticks + player.swampbarkTicks())
            manager.continueCombatIfAutocast(this, target)
        }

        private fun hold(target: PathingEntity, ticks: Int) {
            when (target) {
                is Npc -> {
                    val resistance = target.visType.paramOrNull(params.freeze_resistance) ?: 0
                    if (resistance == 0 || random.of(100) >= resistance) {
                        CombatEffects.freeze(target, ticks)
                    }
                }
                is Player -> {
                    if (CombatEffects.freeze(target, ticks, message = null)) {
                        warnBeforeRelease(target, ticks)
                    }
                }
            }
        }

        // UNVERIFIED: two ticks before the end, as recorded for the druids' eight-tick hold.
        private fun warnBeforeRelease(target: Player, ticks: Int) {
            worldQueues.add(ticks - RELEASE_WARNING_TICKS) {
                if (target.isValidTarget() && target.isFrozen) {
                    target.mes("<col=ef1020>The holding effect is beginning to fade.</col>")
                    target.soundSynth("synth.bell1")
                }
            }
        }
    }

    private fun PathingEntity.holdRefusal(): String? {
        val held = if (this is Npc) CombatEffects.isFrozen(this) else (this as Player).isFrozen
        return when {
            held -> "Your target is already held by a magical force."
            isHoldImmune() -> "The target is currently immune to that spell."
            else -> null
        }
    }

    private fun PathingEntity.isHoldImmune(): Boolean =
        when (this) {
            is Npc -> CombatEffects.isFreezeImmune(this)
            is Player -> freezeImmune
        }

    private fun Player.swampbarkTicks(): Int {
        val pieces =
            listOf(
                hat.isType("obj.swampbark_helm"),
                torso.isType("obj.swampbark_body"),
                legs.isType("obj.swampbark_legs"),
            )
        return SWAMPBARK_TICKS * pieces.count { it }
    }

    private companion object {
        const val CAST_HEIGHT = 120
        const val IMPACT_HEIGHT = 124
        const val SWAMPBARK_TICKS = 2
        const val RELEASE_WARNING_TICKS = 2
    }
}

internal fun PathingEntity.retaliateAgainst(source: Player, delay: Int) {
    when (this) {
        is Npc -> queueCombatRetaliate(source, delay)
        is Player -> queueCombatRetaliate(source, delay)
    }
}
