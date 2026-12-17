package org.rsmod.content.skills.magic.spell.attacks.standard

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.magic.MagicSpellChecks
import org.rsmod.api.combat.commons.magic.Spellbook
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.magicLvl
import org.rsmod.api.player.worn.EquipmentChecks
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.api.spells.attack.SpellAttack
import org.rsmod.api.spells.attack.SpellAttackManager
import org.rsmod.api.spells.attack.SpellAttackMap
import org.rsmod.api.spells.attack.SpellAttackRepository
import org.rsmod.api.spells.attack.SpellCastFx
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.type.getOrNull

class ElementalSpells
@Inject
constructor(
    private val spells: MagicSpellRegistry,
    private val runes: MagicRuneManager,
) : SpellAttackMap {
    private val spellAttacks = hashMapOf<Int, ElementalSpellAttack>()

    override fun SpellAttackRepository.register(manager: SpellAttackManager) {
        registerStrikes(manager)
        registerBolts(manager)
        registerBlasts(manager)
        registerWaves(manager)
        registerSurges(manager)
    }

    private fun SpellAttackRepository.registerElemental(
        spell: String,
        attack: ElementalSpellAttack,
    ) {
        spellAttacks[spell.asRSCM(RSCMType.OBJ)] = attack
        register(spell, attack)
    }

    private fun SpellAttackRepository.registerStrikes(manager: SpellAttackManager) {
        fun getMaxHit(magicLvl: Int): Int =
            when {
                magicLvl >= 13 -> 8
                magicLvl >= 9 -> 6
                magicLvl >= 5 -> 4
                else -> 2
            }

        registerElemental(
            spell = "obj.01_wind_strike",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_caststrike_staff",
                    unarmedAnim = "seq.human_caststrike",
                    launch = "spotanim.windstrike_casting",
                    travel = "spotanim.windstrike_travel",
                    impact = "spotanim.windstrike_impact",
                    castSound = "synth.windstrike_cast_and_fire",
                    hitSound = "synth.windstrike_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.05_water_strike",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_caststrike_staff",
                    unarmedAnim = "seq.human_caststrike",
                    launch = "spotanim.waterstrike_casting",
                    travel = "spotanim.waterstrike_travel",
                    impact = "spotanim.waterstrike_impact",
                    castSound = "synth.waterstrike_cast_and_fire",
                    hitSound = "synth.waterstrike_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.09_earth_strike",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_caststrike_staff",
                    unarmedAnim = "seq.human_caststrike",
                    launch = "spotanim.earthstrike_casting",
                    travel = "spotanim.earthstrike_travel",
                    impact = "spotanim.earthstrike_impact",
                    castSound = "synth.earthstrike_cast_and_fire",
                    hitSound = "synth.earthstrike_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.13_fire_strike",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_caststrike_staff",
                    unarmedAnim = "seq.human_caststrike",
                    launch = "spotanim.firestrike_casting",
                    travel = "spotanim.firestrike_travel",
                    impact = "spotanim.firestrike_impact",
                    castSound = "synth.firestrike_cast_and_fire",
                    hitSound = "synth.firestrike_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )
    }

    private fun SpellAttackRepository.registerBolts(manager: SpellAttackManager) {
        fun getMaxHit(magicLvl: Int): Int =
            when {
                magicLvl >= 35 -> 12
                magicLvl >= 29 -> 11
                magicLvl >= 23 -> 10
                else -> 9
            }

        registerElemental(
            spell = "obj.17_wind_bolt",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_caststrike_staff",
                    unarmedAnim = "seq.human_caststrike",
                    launch = "spotanim.windbolt_casting",
                    travel = "spotanim.windbolt_travel",
                    impact = "spotanim.windbolt_impact",
                    castSound = "synth.windbolt_cast_and_fire",
                    hitSound = "synth.windbolt_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.23_water_bolt",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_caststrike_staff",
                    unarmedAnim = "seq.human_caststrike",
                    launch = "spotanim.waterbolt_casting",
                    travel = "spotanim.waterbolt_travel",
                    impact = "spotanim.waterbolt_impact",
                    castSound = "synth.waterbolt_cast_and_fire",
                    hitSound = "synth.waterbolt_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.29_earth_bolt",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_caststrike_staff",
                    unarmedAnim = "seq.human_caststrike",
                    launch = "spotanim.earthbolt_casting",
                    travel = "spotanim.earthbolt_travel",
                    impact = "spotanim.earthbolt_impact",
                    castSound = "synth.earthbolt_cast_and_fire",
                    hitSound = "synth.earthbolt_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.35_fire_bolt",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_caststrike_staff",
                    unarmedAnim = "seq.human_caststrike",
                    launch = "spotanim.firebolt_casting",
                    travel = "spotanim.firebolt_travel",
                    impact = "spotanim.firebolt_impact",
                    castSound = "synth.firebolt_cast_and_fire",
                    hitSound = "synth.firebolt_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )
    }

    private fun SpellAttackRepository.registerBlasts(manager: SpellAttackManager) {
        fun getMaxHit(magicLvl: Int): Int =
            when {
                magicLvl >= 59 -> 16
                magicLvl >= 53 -> 15
                magicLvl >= 47 -> 14
                else -> 13
            }

        registerElemental(
            spell = "obj.41_wind_blast",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_caststrike_staff",
                    unarmedAnim = "seq.human_caststrike",
                    launch = "spotanim.windblast_casting",
                    travel = "spotanim.windblast_travel",
                    impact = "spotanim.windblast_impact",
                    castSound = "synth.windblast_cast_and_fire",
                    hitSound = "synth.windblast_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.47_water_blast",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_caststrike_staff",
                    unarmedAnim = "seq.human_caststrike",
                    launch = "spotanim.waterblast_casting",
                    travel = "spotanim.waterblast_travel",
                    impact = "spotanim.waterblast_impact",
                    castSound = "synth.waterblast_cast_and_fire",
                    hitSound = "synth.waterblast_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.53_earth_blast",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_caststrike_staff",
                    unarmedAnim = "seq.human_caststrike",
                    launch = "spotanim.earthblast_casting",
                    travel = "spotanim.earthblast_travel",
                    impact = "spotanim.earthblast_impact",
                    castSound = "synth.earthblast_cast_and_fire",
                    hitSound = "synth.earthblast_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.59_fire_blast",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_caststrike_staff",
                    unarmedAnim = "seq.human_caststrike",
                    launch = "spotanim.fireblast_casting",
                    travel = "spotanim.fireblast_travel",
                    impact = "spotanim.fireblast_impact",
                    castSound = "synth.fireblast_cast_and_fire",
                    hitSound = "synth.fireblast_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )
    }

    private fun SpellAttackRepository.registerWaves(manager: SpellAttackManager) {
        fun getMaxHit(magicLvl: Int): Int =
            when {
                magicLvl >= 75 -> 20
                magicLvl >= 70 -> 19
                magicLvl >= 65 -> 18
                else -> 17
            }

        registerElemental(
            spell = "obj.62_wind_wave",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_castwave_staff",
                    unarmedAnim = "seq.human_castwave",
                    launch = "spotanim.windwave_casting",
                    travel = "spotanim.windwave_travel",
                    impact = "spotanim.windwave_impact",
                    castSound = "synth.windwave_cast_and_fire",
                    hitSound = "synth.windwave_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.65_water_wave",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_castwave_staff",
                    unarmedAnim = "seq.human_castwave",
                    launch = "spotanim.waterwave_casting",
                    travel = "spotanim.waterwave_travel",
                    impact = "spotanim.waterwave_impact",
                    castSound = "synth.waterwave_cast_and_fire",
                    hitSound = "synth.waterwave_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.70_earth_wave",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_castwave_staff",
                    unarmedAnim = "seq.human_castwave",
                    launch = "spotanim.earthwave_casting",
                    travel = "spotanim.earthwave_travel",
                    impact = "spotanim.earthwave_impact",
                    castSound = "synth.earthwave_cast_and_fire",
                    hitSound = "synth.earthwave_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.75_fire_wave",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_castwave_staff",
                    unarmedAnim = "seq.human_castwave",
                    launch = "spotanim.firewave_casting",
                    travel = "spotanim.firewave_travel",
                    impact = "spotanim.firewave_impact",
                    castSound = "synth.firewave_cast_and_fire",
                    hitSound = "synth.firewave_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )
    }

    private fun SpellAttackRepository.registerSurges(manager: SpellAttackManager) {
        fun getMaxHit(magicLvl: Int): Int =
            when {
                magicLvl >= 95 -> 24
                magicLvl >= 90 -> 23
                magicLvl >= 85 -> 22
                else -> 21
            }

        registerElemental(
            spell = "obj.81_wind_surge",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_cast_surge",
                    unarmedAnim = "seq.human_cast_surge",
                    launch = "spotanim.windsurge_casting",
                    travel = "spotanim.windsurge_travel",
                    impact = "spotanim.windsurge_impact",
                    castSound = "synth.windsurge_cast_and_fire",
                    hitSound = "synth.windsurge_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.85_water_surge",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_cast_surge",
                    unarmedAnim = "seq.human_cast_surge",
                    launch = "spotanim.watersurge_casting",
                    travel = "spotanim.watersurge_travel",
                    impact = "spotanim.watersurge_impact",
                    castSound = "synth.watersurge_cast_and_fire",
                    hitSound = "synth.watersurge_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.90_earth_surge",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_cast_surge",
                    unarmedAnim = "seq.human_cast_surge",
                    launch = "spotanim.earthsurge_casting",
                    travel = "spotanim.earthsurge_travel",
                    impact = "spotanim.earthsurge_impact",
                    castSound = "synth.earthsurge_cast_and_fire",
                    hitSound = "synth.earthsurge_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )

        registerElemental(
            spell = "obj.95_fire_surge",
            attack =
                ElementalSpellAttack(
                    manager = manager,
                    staffAnim = "seq.human_cast_surge",
                    unarmedAnim = "seq.human_cast_surge",
                    launch = "spotanim.firesurge_casting",
                    travel = "spotanim.firesurge_travel",
                    impact = "spotanim.firesurge_impact",
                    castSound = "synth.firesurge_cast_and_fire",
                    hitSound = "synth.firesurge_hit",
                    getMaxHit = ::getMaxHit,
                ),
        )
    }

    private inner class ElementalSpellAttack(
        private val manager: SpellAttackManager,
        private val staffAnim: String,
        private val unarmedAnim: String,
        private val launch: String,
        private val travel: String,
        private val impact: String,
        private val castSound: String,
        private val hitSound: String,
        private val getMaxHit: (Int) -> Int,
    ) : SpellAttack, SpellCastFx {
        override suspend fun ProtectedAccess.attack(target: Npc, attack: CombatAttack.Spell) {
            cast(target, attack)
        }

        override suspend fun ProtectedAccess.attack(target: Player, attack: CombatAttack.Spell) {
            cast(target, attack)
        }

        override fun ProtectedAccess.playCast(
            target: PathingEntity,
            weapon: ItemServerType?,
        ): ProjAnim {
            player.anim(weapon.castStrikeAnim(), priority = 6)
            spotanim(launch, height = 92)
            return manager.spawnProjectile(this, target, travel, "projanim.magic_spell")
        }

        override fun ProtectedAccess.playImpact(target: PathingEntity, clientDelay: Int) {
            playImpactFx(target, clientDelay, castSound)
        }

        private fun ProtectedAccess.playImpactFx(
            target: PathingEntity,
            clientDelay: Int,
            castSound: String?,
        ) {
            manager.playHitFx(
                source = this,
                target = target,
                clientDelay = clientDelay,
                castSound = castSound,
                soundRadius = 8,
                hitSpot = impact,
                hitSpotHeight = 124,
                hitSound = hitSound,
            )
        }

        private suspend fun ProtectedAccess.cast(target: PathingEntity, attack: CombatAttack.Spell) {
            val resolved = resolveSmartCast(target, attack)
            if (resolved !== attack) {
                val targetAttack = spellAttacks[resolved.spell.obj.id]
                if (targetAttack != null) {
                    targetAttack.runResolvedCast(this, target, resolved)
                    return
                }
            }
            runResolvedCast(this, target, attack)
        }

        private fun ProtectedAccess.resolveSmartCast(
            target: PathingEntity,
            attack: CombatAttack.Spell,
        ): CombatAttack.Spell {
            if (!manager.isAutocastEnabled(this)) {
                return attack
            }
            if (!EquipmentChecks.isTwinflameStaff(attack.weapon)) {
                return attack
            }
            if (target !is Npc) {
                return attack
            }
            val selected = attack.spell
            if (selected.spellbook != Spellbook.Standard) {
                return attack
            }
            val targetType = target.visType
            val weaknessPercent =
                targetType.paramOrNull(params.elemental_weakness_percent) ?: return attack
            val weakness =
                targetType.paramOrNull(params.elemental_weakness_type) ?: return attack
            val targetName =
                TwinflameStaffMechanics.smartCastSpellName(
                    selected.obj,
                    weaknessPercent,
                    weakness,
                ) ?: return attack
            val targetObj =
                ServerCacheManager.getItem(targetName.asRSCM(RSCMType.OBJ)) ?: return attack
            val targetSpell = spells.getObjSpell(targetObj) ?: return attack
            if (!runes.canCastSpellSilently(player, targetSpell)) {
                mes(TwinflameStaffMechanics.SMART_CAST_FAILURE_MESSAGE)
                return attack
            }
            return attack.copy(spell = targetSpell)
        }

        private suspend fun runResolvedCast(
            access: ProtectedAccess,
            target: PathingEntity,
            attack: CombatAttack.Spell,
        ) {
            with(access) {
                castResolved(target, attack)
            }
        }

        private suspend fun ProtectedAccess.castResolved(
            target: PathingEntity,
            attack: CombatAttack.Spell,
        ) {
            val castResult = manager.attemptCast(this, attack)
            if (castResult.isFailure()) {
                return
            }
            val spell = attack.spell.obj
            val echo =
                EquipmentChecks.isTwinflameStaff(attack.weapon) &&
                    MagicSpellChecks.isEchoSpell(spell)
            val proj = playCast(target, getOrNull(attack.weapon))
            if (echo) {
                manager.spawnProjectile(
                    this,
                    target,
                    travel,
                    "projanim.magic_spell",
                    endTimeOffset = TwinflameStaffMechanics.ECHO_CLIENT_DELAY,
                )
            }
            val (serverDelay, clientDelay) = proj.durations
            val baseMaxHit = getMaxHit(player.magicLvl)
            val extras =
                if (target is Npc) manager.splashTargets(player, target, spell) else emptyList()

            val splash = manager.rollSplash(this, target, attack, castResult)
            if (splash) {
                manager.playSplashFx(this, target, clientDelay, castSound, soundRadius = 8)
                manager.queueSplashHit(this, target, spell, clientDelay, serverDelay)
                if (echo) {
                    playEchoSplash(target, clientDelay)
                }
            } else {
                val damage = manager.rollMaxHit(this, target, attack, castResult, baseMaxHit)
                playImpact(target, clientDelay)
                manager.giveCombatXp(this, target, attack, damage)
                val hit = manager.queueMagicHit(this, target, spell, damage, clientDelay, serverDelay)
                if (echo) {
                    playEchoImpact(target, clientDelay)
                    queueEchoHit(target, spell, hit.damage, clientDelay, serverDelay)
                }
            }

            for (other in extras) {
                if (!other.isValidTarget()) continue
                val otherSplash = manager.rollSplash(this, other, attack, castResult)
                if (otherSplash) {
                    manager.playSplashFx(this, other, clientDelay, castSound = null, soundRadius = 8)
                    manager.queueSplashHit(this, other, spell, clientDelay, serverDelay)
                    if (echo) {
                        playEchoSplash(other, clientDelay)
                    }
                } else {
                    val damage = manager.rollMaxHit(this, other, attack, castResult, baseMaxHit)
                    playImpactFx(other, clientDelay, castSound = null)
                    manager.giveCombatXp(this, other, attack, damage)
                    val hit =
                        manager.queueMagicHit(this, other, spell, damage, clientDelay, serverDelay)
                    if (echo) {
                        playEchoImpact(other, clientDelay)
                        queueEchoHit(other, spell, hit.damage, clientDelay, serverDelay)
                    }
                }
            }
            manager.continueCombatIfAutocast(this, target)
        }

        private fun ProtectedAccess.playEchoImpact(target: PathingEntity, clientDelay: Int) {
            playImpactFx(
                target,
                clientDelay + TwinflameStaffMechanics.ECHO_CLIENT_DELAY,
                castSound = null,
            )
        }

        private fun ProtectedAccess.playEchoSplash(target: PathingEntity, clientDelay: Int) {
            manager.playSplashFx(
                this,
                target,
                clientDelay + TwinflameStaffMechanics.ECHO_CLIENT_DELAY,
                castSound = null,
                soundRadius = 8,
            )
        }

        private fun ProtectedAccess.queueEchoHit(
            target: PathingEntity,
            spell: ItemServerType,
            firstDamage: Int,
            clientDelay: Int,
            serverDelay: Int,
        ) {
            manager.queueMagicHit(
                source = this,
                target = target,
                spell = spell,
                damage = TwinflameStaffMechanics.echoDamage(firstDamage),
                clientDelay = clientDelay + TwinflameStaffMechanics.ECHO_CLIENT_DELAY,
                hitDelay = serverDelay + TwinflameStaffMechanics.ECHO_HIT_DELAY_OFFSET,
            )
        }

        private fun ItemServerType?.castStrikeAnim(): String =
            if (this != null && isCategoryType("category.staff")) {
                staffAnim
            } else {
                unarmedAnim
            }
    }
}
