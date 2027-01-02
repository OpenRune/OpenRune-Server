package org.rsmod.content.areas.misc.revenantcaves

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.hunt.HuntVis
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.npc.NpcAttackHook
import org.rsmod.api.combat.commons.npc.meleeAttackType
import org.rsmod.api.combat.commons.player.combatPlayDefendAnim
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.combat.commons.player.queueCombatRetaliate
import org.rsmod.api.combat.formulas.AccuracyFormulae
import org.rsmod.api.combat.formulas.MaxHitFormulae
import org.rsmod.api.config.refs.params
import org.rsmod.api.hunt.PlayerSearch
import org.rsmod.api.npc.vars.intVarn
import org.rsmod.api.npc.vars.typePlayerUidVarn
import org.rsmod.api.player.hit.modifier.PlayerHitModifier
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.player.vars.typeNpcUidVarp
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.proj.ProjAnim

/**
 * Revenants know all three combat styles. They never use the one the player prays against, and of
 * the others they pick what the player defends worst against.
 */
class RevenantCombat
@Inject
constructor(
    private val accuracy: AccuracyFormulae,
    private val maxHits: MaxHitFormulae,
    private val hitModifier: PlayerHitModifier,
    private val bracelet: EthereumBracelet,
    private val players: PlayerSearch,
    private val worldRepo: WorldRepository,
    private val random: GameRandom,
    private val mapClock: MapClock,
) : NpcAttackHook {
    override fun onAttack(npc: Npc, target: Player) {}

    override fun replacesAttack(npc: Npc, target: Player): Boolean {
        if (npc.type.param(params.revenant) != 1) return false
        npc.fight(target)
        if (npc.wantsToHeal()) npc.heal(target) else npc.attack(target)
        return true
    }

    // Healing counts as well, or another revenant could step in before the next attack.
    private fun Npc.fight(target: Player) {
        lastAttack = mapClock.cycle
        attackingPlayer = target.uid
        target.lastCombat = mapClock.cycle
        target.aggressiveNpc = uid
    }

    private fun Npc.wantsToHeal(): Boolean =
        hitpoints * 2 < baseHitpointsLvl && nextHeal <= mapClock.cycle && heals < maxHeals

    // UNVERIFIED: which revenant heals how often. Jagex only names the range of 8 to 36 times.
    private val Npc.maxHeals: Int
        get() = type.combatLevel.coerceIn(HEALS)

    private fun Npc.heal(target: Player) {
        hitpoints = (hitpoints + HEAL_AMOUNT).coerceAtMost(baseHitpointsLvl)
        heals++
        nextHeal = mapClock.cycle + HEAL_COOLDOWN
        actionDelay = mapClock.cycle + ATTACK_DELAY_AFTER_HEAL
        resetAnim()
        spotanim("spotanim.godwars_saradomin_light_attk_spot")
        target.soundSynth("synth.godwars_saradomin_magic_impact")
    }

    private fun Npc.attack(target: Player) {
        when (pickStyle(target)) {
            HitType.Melee -> attackMelee(target)
            HitType.Ranged -> attackRanged(target)
            else -> attackMagic(target)
        }
    }

    // UNVERIFIED: how the original weighs the defences. A player who put on rune armour was
    // attacked with magic instead of ranged from that very tick on.
    fun Npc.pickStyle(target: Player): HitType {
        val chances = buildMap {
            if (target.vars["varbit.prayer_protectfrommagic"] == 0) {
                put(HitType.Magic, accuracy.getMagicHitChance(this@pickStyle, target))
            }
            if (target.vars["varbit.prayer_protectfrommissiles"] == 0) {
                put(HitType.Ranged, accuracy.getRangedHitChance(this@pickStyle, target))
            }
            if (target.vars["varbit.prayer_protectfrommelee"] == 0 && standsNextTo(target)) {
                val type = meleeAttackType()
                put(HitType.Melee, accuracy.getMeleeHitChance(this@pickStyle, target, type))
            }
        }
        return chances.maxBy { it.value }.key
    }

    private fun Npc.attackMelee(target: Player) {
        anim(styleAnimation("param.attack_anim"))
        visType.paramOrNull(params.attack_sound)?.let(target::soundSynth)
        val type = meleeAttackType()
        val accurate = accuracy.rollMeleeAccuracy(this, target, type, random)
        val damage = rollDamage(accurate, maxHits.getMeleeMaxHit(this, target, type))
        hit(target, MELEE_HIT_DELAY, HitType.Melee, damage)
    }

    private fun Npc.attackRanged(target: Player) {
        anim(styleAnimation("param.revenant_ranged_anim"))
        val flight = launch(target, "spotanim.mm2_kruk_ninjastar", "projanim.revenant_ranged")
        val accurate = accuracy.rollRangedAccuracy(this, target, random)
        val damage = rollDamage(accurate, maxHits.getRangedMaxHit(this, target))
        val hitDelay = if (distanceTo(target) <= 1) CLOSE_RANGED_HIT_DELAY else RANGED_HIT_DELAY
        hit(target, hitDelay, HitType.Ranged, damage, flight.clientDelay)
    }

    private fun Npc.attackMagic(target: Player) {
        anim(styleAnimation("param.revenant_magic_anim"))
        worldRepo.soundArea(this, "synth.firewave_cast_and_fire", radius = MAGIC_SOUND_RADIUS)
        val flight = launch(target, "spotanim.revenant_magic_travel", "projanim.revenant_magic")
        val bystanders =
            players.findAll(target.coords, maxDistance = 0, HuntVis.Off).filter {
                it !== target && it.isValidTarget()
            }
        for (victim in (sequenceOf(target) + bystanders).take(MAX_MAGIC_TARGETS).toList()) {
            strikeWithMagic(victim, flight)
        }
    }

    private fun Npc.strikeWithMagic(victim: Player, flight: ProjAnim.Duration) {
        if (!accuracy.rollMagicAccuracy(this, victim, random)) {
            bracelet.shield(victim, damage = 0)
            victim.queueCombatRetaliate(this)
            victim.spotanim("spotanim.failedspell_impact", flight.clientDelay, IMPACT_HEIGHT)
            victim.soundSynth("synth.spellfail", delay = flight.clientDelay)
            victim.combatPlayDefendAnim(flight.clientDelay)
            return
        }
        victim.spotanim("spotanim.revenant_magic_impact", flight.clientDelay, IMPACT_HEIGHT)
        victim.soundSynth("synth.firewave_hit", delay = flight.clientDelay)
        val damage = rollDamage(accurate = true, maxHits.getMagicMaxHit(this, victim))
        hit(victim, flight.serverDelay, HitType.Magic, damage, flight.clientDelay)
    }

    private fun Npc.hit(
        target: Player,
        delay: Int,
        type: HitType,
        damage: Int,
        defendDelay: Int = 0,
    ) {
        val reduced = bracelet.shield(target, damage)
        target.finishNpcHit(this, delay, type, reduced, hitModifier, defendAnimDelay = defendDelay)
    }

    private fun Npc.launch(target: Player, spotanim: String, type: String): ProjAnim.Duration {
        val flight = checkNotNull(ServerCacheManager.getProjectile(type)) { type }
        val projectile =
            ProjAnim.fromNpcToPlayer(this, target, spotanim.asRSCM(RSCMType.SPOTANIM), flight)
        worldRepo.projAnim(projectile)
        return projectile.durations
    }

    private fun rollDamage(accurate: Boolean, maxHit: Int): Int =
        if (accurate) random.of(0..maxHit) else 0

    private fun Npc.styleAnimation(param: String): String {
        val own = visType.paramMap?.primitiveMap?.get(param.asRSCM(RSCMType.PARAM)) as? Int
        return RSCM.getReverseMapping(RSCMType.SEQ, own ?: visType.param(params.attack_anim).id)
    }

    private fun Npc.standsNextTo(target: Player): Boolean {
        val dx = maxOf(coords.x - target.coords.x, target.coords.x - (coords.x + size - 1), 0)
        val dz = maxOf(coords.z - target.coords.z, target.coords.z - (coords.z + size - 1), 0)
        return dx + dz == 1
    }

    private companion object {
        private const val HEAL_AMOUNT = 20
        private const val HEAL_COOLDOWN = 15
        private val HEALS = 8..36
        private const val ATTACK_DELAY_AFTER_HEAL = 4

        private const val MELEE_HIT_DELAY = 1
        private const val CLOSE_RANGED_HIT_DELAY = 2
        private const val RANGED_HIT_DELAY = 3
        private const val MAX_MAGIC_TARGETS = 10
        private const val MAGIC_SOUND_RADIUS = 10
        private const val IMPACT_HEIGHT = 124

        private var Npc.nextHeal by intVarn("varn.revenant_next_heal")
        private var Npc.heals by intVarn("varn.revenant_heals")
        private var Npc.lastAttack by intVarn("varn.lastattack")
        private var Npc.attackingPlayer by typePlayerUidVarn("varn.attacking_player")
        private var Player.lastCombat by intVarp("varp.lastcombat")
        private var Player.aggressiveNpc by typeNpcUidVarp("varp.aggressive_npc")
    }
}
