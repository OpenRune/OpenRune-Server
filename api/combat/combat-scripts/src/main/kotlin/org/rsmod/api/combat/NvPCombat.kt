package org.rsmod.api.combat

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ProjAnimType
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.CombatAttack.NpcDefenceRoll
import org.rsmod.api.combat.commons.npc.NpcAttackHook
import org.rsmod.api.combat.commons.npc.NpcAttackOverride
import org.rsmod.api.combat.commons.npc.NpcAttackOverrideHook
import org.rsmod.api.combat.commons.npc.attackRate
import org.rsmod.api.combat.commons.npc.guaranteesHit
import org.rsmod.api.combat.commons.npc.penetration
import org.rsmod.api.combat.commons.npc.rollDamage
import org.rsmod.api.combat.commons.player.combatPlayDefendAnim
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.combat.commons.player.queueCombatRetaliate
import org.rsmod.api.combat.formulas.AccuracyFormulae
import org.rsmod.api.combat.formulas.MaxHitFormulae
import org.rsmod.api.combat.npc.attackingPlayer
import org.rsmod.api.combat.npc.lastAttack
import org.rsmod.api.combat.player.aggressiveNpc
import org.rsmod.api.combat.player.lastCombat
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.isInCombat
import org.rsmod.api.player.hit.modifier.PlayerHitModifier
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.stat.statDrain
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.table.NpcCursesRow
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.WorldQueueList

internal class NvPCombat
@Inject
constructor(
    private val accuracy: AccuracyFormulae,
    private val maxHits: MaxHitFormulae,
    private val worldRepo: WorldRepository,
    private val hitModifier: PlayerHitModifier,
    private val attackHooks: Set<NpcAttackHook>,
    private val attackOverrideHooks: Set<NpcAttackOverrideHook>,
    private val worldQueues: WorldQueueList,
) {
    fun attack(access: StandardNpcAccess, target: Player, attack: CombatAttack.NpcAttack) {
        when (attack) {
            is CombatAttack.NpcMelee -> access.attackMelee(target, attack)
            is CombatAttack.NpcRanged -> access.attackRanged(target, attack)
            is CombatAttack.NpcMagic -> access.attackMagic(target, attack)
        }
    }

    private fun StandardNpcAccess.attackMelee(target: Player, attack: CombatAttack.NpcMelee) {
        if (!beginAttack(target)) {
            return
        }
        playAttackFx(target)

        val override = resolveOverride(target)
        val successfulHit = override.guaranteesHit() || rollMeleeAccuracy(target, attack)
        val damage =
            override.rollDamage(
                accurate = successfulHit,
                standardMaxHit = { maxHits.getMeleeMaxHit(npc, target, attack.type) },
                roll = { random.of(0..it) },
            )

        finishAttack(
            target,
            delay = MELEE_HIT_DELAY,
            type = HitType.Melee,
            damage = damage,
            penetration = override.penetration(),
        )
    }

    private fun StandardNpcAccess.attackRanged(target: Player, attack: CombatAttack.NpcRanged) {
        if (!beginAttack(target)) {
            return
        }
        playAttackFx(target)
        val (hitDelay, clientDelay) = spawnProjectile(target)

        val override = resolveOverride(target)
        val successfulHit = override.guaranteesHit() || rollRangedAccuracy(target, attack)
        val damage =
            override.rollDamage(
                accurate = successfulHit,
                standardMaxHit = { maxHits.getRangedMaxHit(npc, target) },
                roll = { random.of(0..it) },
            )

        playImpactFx(target, successfulHit, clientDelay)
        finishAttack(
            target,
            delay = hitDelay,
            type = HitType.Ranged,
            damage = damage,
            penetration = override.penetration(),
            defendAnimDelay = clientDelay,
        )
    }

    private fun StandardNpcAccess.attackMagic(target: Player, attack: CombatAttack.NpcMagic) {
        if (!beginAttack(target)) {
            return
        }

        val curse = selectCurse(target)
        if (curse != null) {
            castCurse(target, curse, attack)
            return
        }

        playAttackFx(target)
        val (hitDelay, clientDelay) = spawnProjectile(target)

        // A fixed `maxHit` (e.g. from a scripted attack) takes precedence; otherwise derive it from
        // the npc's magic level and magic strength.
        val maxHit = if (attack.maxHit > 0) attack.maxHit else maxHits.getMagicMaxHit(npc, target)
        val override = resolveOverride(target)
        val successfulHit = override.guaranteesHit() || rollMagicAccuracy(target, attack)
        val damage =
            override.rollDamage(
                accurate = successfulHit,
                standardMaxHit = { maxHit },
                roll = { random.of(0..it) },
            )

        if (!successfulHit && damage == 0 && splashesOnMiss()) {
            finishSplash(target, clientDelay)
            return
        }

        playImpactFx(target, successfulHit, clientDelay)
        finishAttack(
            target,
            delay = hitDelay,
            type = HitType.Magic,
            damage = damage,
            penetration = override.penetration(),
            defendAnimDelay = clientDelay.takeIf { firesProjectile() },
        )
    }

    /** Recorded wizards stop cursing until the stat they drain has recovered. */
    private fun StandardNpcAccess.selectCurse(target: Player): NpcCursesRow? {
        val drained = npc.visType.paramOrNull(params.spell_drain_stat)?.gameval ?: return null
        val curse = NpcCursesRow.all().firstOrNull { it.statGameval == drained }
        if (curse == null || target.stat(drained) < target.statBase(drained)) {
            return null
        }
        // UNVERIFIED: 10 of the 28 recorded casts on an undrained stat were curses.
        return curse.takeIf { random.of(maxExclusive = 3) == 0 }
    }

    private fun StandardNpcAccess.castCurse(
        target: Player,
        curse: NpcCursesRow,
        attack: CombatAttack.NpcMagic,
    ) {
        anim(curse.castSeqGameval)
        spotanim(curse.launch, height = npc.visType.param(params.proj_launch_height))
        target.soundSynth(curse.castSynth)
        val travel = curse.travel.asRSCM(RSCMType.SPOTANIM)
        val projType = checkNotNull(ServerCacheManager.getProjectile(curse.projectile.id))
        val projectile = ProjAnim.fromNpcToPlayer(npc, target, travel, projType)
        worldRepo.projAnim(projectile)
        val (hitDelay, clientDelay) = projectile.durations

        if (!rollMagicAccuracy(target, attack)) {
            finishSplash(target, clientDelay, projectile = true)
            return
        }

        setAttackVars(target)
        target.queueCombatRetaliate(npc)
        target.spotanim(curse.impact, clientDelay, SPLASH_HEIGHT)
        target.soundSynth(curse.hitSynth, delay = clientDelay)
        target.combatPlayDefendAnim(clientDelay)
        worldQueues.add(hitDelay - 1) {
            if (target.isValidTarget()) {
                target.statDrain(curse.statGameval, constant = 0, percent = CURSE_DRAIN_PERCENT)
            }
        }
    }

    private fun StandardNpcAccess.rollMeleeAccuracy(
        target: Player,
        attack: CombatAttack.NpcMelee,
    ): Boolean =
        when (attack.defence) {
            NpcDefenceRoll.SameStyle ->
                accuracy.rollMeleeAccuracy(npc, target, attack.type, random)
            NpcDefenceRoll.Ranged -> accuracy.rollRangedMeleeAccuracy(npc, target, random)
            NpcDefenceRoll.Magic -> accuracy.rollMagicalMeleeAccuracy(npc, target, random)
        }

    private fun StandardNpcAccess.rollRangedAccuracy(
        target: Player,
        attack: CombatAttack.NpcRanged,
    ): Boolean =
        when (attack.defence) {
            NpcDefenceRoll.SameStyle,
            NpcDefenceRoll.Ranged -> accuracy.rollRangedAccuracy(npc, target, random)
            NpcDefenceRoll.Magic -> accuracy.rollMagicalRangedAccuracy(npc, target, random)
        }

    private fun StandardNpcAccess.rollMagicAccuracy(
        target: Player,
        attack: CombatAttack.NpcMagic,
    ): Boolean =
        when (attack.defence) {
            NpcDefenceRoll.SameStyle,
            NpcDefenceRoll.Magic -> accuracy.rollMagicAccuracy(npc, target, random)
            NpcDefenceRoll.Ranged -> accuracy.rollRangedMagicAccuracy(npc, target, random)
        }

    /**
     * Shared attack gating and attack-rate arming. Returns `false` when the npc cannot attack this
     * cycle (invalid target, still on cooldown, no longer in combat, or a hook replaced the attack).
     */
    private fun StandardNpcAccess.beginAttack(target: Player): Boolean {
        if (!canAttack(target)) {
            resetMode()
            return false
        }

        // Note: We do not need to explicitly call `opplayer2`/`applayer2` because npcs will
        // automatically repeat their last interaction until it is canceled (e.g., by changing their
        // `npcmode`).
        if (actionDelay > mapClock) {
            return false
        }

        if (!npc.isInCombat()) {
            resetMode()
            return false
        }

        actionDelay = mapClock + npc.attackRate()
        return attackHooks.none { it.replacesAttack(npc, target) }
    }

    private fun StandardNpcAccess.playAttackFx(target: Player) {
        val attackAnim =
            RSCM.getReverseMapping(RSCMType.SEQ, npc.visType.param(params.attack_anim).id)
        anim(attackAnim)
        npc.visType.paramOrNull(params.attack_sound)?.let(target::soundSynth)
        npc.visType.paramOrNull(params.proj_launch)?.let { launch ->
            val delay = npc.visType.param(params.proj_launch_delay)
            val height = npc.visType.param(params.proj_launch_height)
            spotanim(launch.gameval, delay, height)
        }
        attackHooks.forEach { it.onAttack(npc, target) }
    }

    private fun StandardNpcAccess.playImpactFx(target: Player, accurate: Boolean, delay: Int) {
        if (!accurate && !npc.visType.param(params.proj_impact_on_miss)) {
            return
        }
        npc.visType.paramOrNull(params.proj_impact)?.let { impact ->
            val height = npc.visType.param(params.proj_impact_height)
            target.spotanim(impact.gameval, delay, height)
        }
        npc.visType.paramOrNull(params.proj_impact_sound)?.let { sound ->
            target.soundSynth(sound, delay = soundDelay(delay))
        }
    }

    private fun StandardNpcAccess.splashesOnMiss(): Boolean =
        npc.visType.paramOrNull(params.proj_impact) != null &&
            !npc.visType.param(params.proj_impact_on_miss)

    /** A spell that misses shows no hitsplat. */
    private fun StandardNpcAccess.finishSplash(
        target: Player,
        clientDelay: Int,
        projectile: Boolean = firesProjectile(),
    ) {
        setAttackVars(target)
        target.queueCombatRetaliate(npc)
        target.spotanim("spotanim.failedspell_impact", clientDelay, SPLASH_HEIGHT)
        val missSound = npc.visType.paramOrNull(params.proj_miss_sound)
        if (missSound != null) {
            target.soundSynth(missSound, delay = if (projectile) clientDelay else 0)
        } else {
            target.soundSynth("synth.spellfail", delay = if (projectile) clientDelay else 0)
        }
        if (projectile) {
            target.combatPlayDefendAnim(clientDelay)
        }
    }

    /** Spells that strike without a projectile are heard as they are cast. */
    private fun StandardNpcAccess.soundDelay(clientDelay: Int): Int =
        if (firesProjectile()) clientDelay else 0

    private fun StandardNpcAccess.firesProjectile(): Boolean =
        npc.visType.paramOrNull(params.proj_travel) != null

    /**
     * Spawns a projectile from the npc to [target], returning how long it takes to land.
     *
     * The projectile graphic comes from the npc's `proj_travel` (spotanim) param; its flight is
     * described by the `proj_type` (projanim) param when present, otherwise
     * [DEFAULT_PROJECTILE_TYPE]. When the npc defines no `proj_travel`, no projectile is spawned
     * and the attack lands after [NO_PROJECTILE_DURATION].
     */
    private fun StandardNpcAccess.spawnProjectile(target: Player): ProjAnim.Duration {
        val travelSpot =
            npc.visType.paramOrNull(params.proj_travel) ?: return NO_PROJECTILE_DURATION
        val projType = npc.visType.paramOrNull(params.proj_type) ?: DEFAULT_PROJECTILE_TYPE
        val proj = ProjAnim.fromNpcToPlayer(npc, target, travelSpot.id, projType)
        val startsAtOrigin = npc.visType.param(params.proj_start_at_origin)
        worldRepo.projAnim(if (startsAtOrigin) proj.copy(startCoord = npc.coords) else proj)
        return proj.durations
    }

    private fun StandardNpcAccess.finishAttack(
        target: Player,
        delay: Int,
        type: HitType,
        damage: Int,
        penetration: Int = 0,
        defendAnimDelay: Int? = 0,
    ) {
        setAttackVars(target)
        target.finishNpcHit(npc, delay, type, damage, hitModifier, penetration, defendAnimDelay)
    }

    private fun StandardNpcAccess.resolveOverride(target: Player): NpcAttackOverride? =
        attackOverrideHooks.firstNotNullOfOrNull { it.override(npc, target) }

    private fun canAttack(target: Player): Boolean {
        return target.isValidTarget()
    }

    private fun StandardNpcAccess.setAttackVars(target: Player) {
        npc.lastAttack = mapClock
        npc.attackingPlayer = target.uid
        target.lastCombat = mapClock
        target.aggressiveNpc = npc.uid
    }

    private companion object {
        private const val MELEE_HIT_DELAY = 1
        private const val SPLASH_HEIGHT = 124
        private const val CURSE_DRAIN_PERCENT = 5

        /** Spells that strike without a projectile, such as the god spells. */
        private val NO_PROJECTILE_DURATION = ProjAnim.Duration(serverDelay = 2, clientDelay = 64)

        /**
         * Standard projectile arc used when an npc provides a `proj_travel` graphic but no
         * `proj_type`.
         */
        private val DEFAULT_PROJECTILE_TYPE =
            ProjAnimType(
                startHeight = 43,
                endHeight = 31,
                delay = 51,
                angle = 10,
                lengthAdjustment = 56,
                progress = 15,
                stepMultiplier = 5,
            )
    }
}
