package org.rsmod.content.bosses.whisperer

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.sign
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.combat.commons.player.combatPlayDefendAnim
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.map.CoordGrid

internal enum class Style(
    val projectile: String,
    val impact: String?,
    val impactSynth: String,
    val hitType: HitType,
) {
    Ranged(
        projectile = "spotanim.proj_whisperer_01_ranged_01",
        impact = null,
        impactSynth = "synth.dt2_whisperer_range_impact_03",
        hitType = HitType.Ranged,
    ),
    Magic(
        projectile = "spotanim.proj_whisperer_01_magic_01",
        impact = "spotanim.whisperer_magic_impact",
        impactSynth = "synth.dt2_whisperer_magic_impact_02",
        hitType = HitType.Magic,
    );

    val other: Style
        get() = if (this == Ranged) Magic else Ranged

    fun seq(variant: Int): String =
        when (this) {
            Ranged -> if (variant == 0) RANGED_SEQ_1 else RANGED_SEQ_2
            Magic -> if (variant == 0) MAGIC_SEQ_1 else MAGIC_SEQ_2
        }

    private companion object {
        private const val RANGED_SEQ_1 = "seq.npc_whisperer_01_attack_ranged_03"
        private const val RANGED_SEQ_2 = "seq.npc_whisperer_01_attack_ranged_04"
        private const val MAGIC_SEQ_1 = "seq.npc_whisperer_01_attack_magic_03"
        private const val MAGIC_SEQ_2 = "seq.npc_whisperer_01_attack_magic_04"
    }
}

/** Her volleys, tentacles, bind and melee. */
@Singleton
internal class WhispererAttacks @Inject constructor(private val fights: WhispererFights) {
    private val deps = fights.deps

    fun volley(fight: WhispererFight, target: Player, style: Style) {
        val stage = fight.volleyStage
        fight.action++
        fights.encounter(fight).nextAttackTick = deps.mapClock.cycle + stage.rate
        stage.sameStyle.forEachIndexed { index, same ->
            val shot = if (same) style else style.other
            if (index == 0) {
                fireShot(fight, target, shot, variant = 0)
            } else {
                fights.later(fight, index) { fireShot(fight, target, shot, index % 2) }
            }
        }
        fights.later(fight, stage.sameStyle.size + 1) {
            spawnTentacles(fight, target, formation(fight))
        }
    }

    fun enragedShot(fight: WhispererFight, target: Player, style: Style, variant: Int) {
        fireShot(fight, target, style, variant)
        val directions =
            when {
                !fight.awakened -> 1
                style == Style.Ranged -> ENRAGED_TENTACLES_AWAKENED
                else -> 0
            }
        if (directions == 0) return
        spawnTentacles(fight, target, List(directions) { deps.random.pick(RING) })
    }

    private fun fireShot(fight: WhispererFight, target: Player, style: Style, variant: Int) {
        if (!target.isValidTarget()) return
        val boss = fight.boss
        boss.anim(style.seq(variant))
        deps.bossProjectile(
            spotanim = style.projectile.asRSCM(RSCMType.SPOTANIM),
            src = boss.coords.translate(1, 1),
            target = target.coords,
            startHeight = SHOT_START_HEIGHT,
            endHeight = SHOT_END_HEIGHT,
            delay = SHOT_START_DELAY,
            travel = SHOT_TRAVEL,
            curve = SHOT_ANGLE,
            progress = SHOT_PROGRESS,
            homing = target,
        )
        val difficulty = fight.difficulty
        val maxHit =
            if (style == Style.Ranged) difficulty.rangedMaxHit else difficulty.magicMaxHit
        deps.worldQueues.add(SHOT_FLIGHT_TICKS) {
            if (boss.isSlotAssigned && target.isValidTarget()) landShot(boss, target, style, maxHit)
        }
    }

    private fun landShot(boss: Npc, target: Player, style: Style, maxHit: Int) {
        style.impact?.let { target.spotanim(it, height = SHOT_IMPACT_HEIGHT, slot = IMPACT_SLOT) }
        target.soundSynth(style.impactSynth)
        val dealt = fights.hit(boss, target, style.hitType, deps.random.of(maxHit + 1))
        if (dealt == 0) return
        target.combatPlayDefendAnim(DEFEND_ANIM_DELAY)
        fights.spoilPerfectKill(boss)
    }

    private fun formation(fight: WhispererFight): List<Pair<Int, Int>> =
        if (fight.awakened) {
            val wall = fight.specialsUsed >= WALL_FROM_SPECIALS && deps.random.of(2) == 0
            if (wall) WALL else ringWithGap()
        } else {
            val plus = fight.specialsUsed > 0 && deps.random.of(2) == 0
            if (plus) PLUS else X
        }

    /** One direction stays open; its tentacle rises north of the player on top of another one. */
    private fun ringWithGap(): List<Pair<Int, Int>> {
        val gap = deps.random.of(RING.size)
        return RING.mapIndexed { index, direction -> if (index == gap) NORTH else direction }
    }

    private fun spawnTentacles(
        fight: WhispererFight,
        target: Player,
        formation: List<Pair<Int, Int>>,
    ) {
        if (!target.isValidTarget()) return
        val boss = fight.boss
        val type = ServerCacheManager.getNpc(TENTACLE_NPC)!!
        val anchor = target.coords
        val lines = mutableListOf<List<CoordGrid>>()

        for ((dx, dz) in formation) {
            val centre = anchor.translate(dx, dz)
            val southWest = centre.translate(-1, -1)
            if (!footprintClear(southWest)) continue

            val tentacle = Npc(type, southWest)
            tentacle.mode = NpcMode.None
            deps.npcRepo.add(tentacle, TENTACLE_LIFETIME)
            tentacle.faceSquare(anchor)
            tentacle.anim(TENTACLE_SPAWN_SEQ)
            tentacle.spotanim(TENTACLE_SPAWN_SPOTANIM)
            deps.worldQueues.add(TENTACLE_ATTACK_DELAY) {
                if (tentacle.isSlotAssigned) {
                    tentacle.anim(TENTACLE_ATTACK_SEQ)
                    tentacle.spotanim(TENTACLE_ATTACK_SPOTANIM)
                }
            }
            lines += splashLine(centre, dx, dz)
        }
        if (lines.isEmpty()) return

        target.soundSynth(TENTACLE_SPAWN_SYNTH)
        deps.worldQueues.add(TENTACLE_ATTACK_DELAY) {
            TENTACLE_ATTACK_SYNTHS.forEach { target.soundSynth(it) }
        }
        deps.worldQueues.add(TENTACLE_SPLASH_DELAY) { splash(target, lines) }
        deps.worldQueues.add(TENTACLE_STRIKE_DELAY) {
            if (boss.isSlotAssigned) strike(boss, lines, fight.difficulty.tentacleDamage)
        }
    }

    private fun footprintClear(southWest: CoordGrid): Boolean {
        for (dx in 0 until TENTACLE_SIZE) {
            for (dz in 0 until TENTACLE_SIZE) {
                if (deps.collision.isWalkBlocked(southWest.translate(dx, dz))) return false
            }
        }
        return true
    }

    /** Four tiles towards where the player stood; the tentacles of a wall run side by side. */
    private fun splashLine(centre: CoordGrid, dx: Int, dz: Int): List<CoordGrid> {
        val stepX = if (dx in -1..1) 0 else -dx.sign
        val stepZ = -dz.sign
        return (1..SPLASH_STEPS).map { centre.translate(stepX * it, stepZ * it) }
    }

    private fun splash(target: Player, lines: List<List<CoordGrid>>) {
        for (line in lines) {
            target.soundSynth(TENTACLE_SPLASH_SYNTH)
            line.forEachIndexed { index, tile ->
                val delay = SPLASH_STEP_CYCLES * (index + 1)
                fights.mapSpot(SPLASH_SPOTANIMS[index], tile, delay)
            }
        }
    }

    private fun strike(boss: Npc, lines: List<List<CoordGrid>>, damage: Int) {
        val struck = lines.flatten().toSet()
        for (player in fights.playersWith(boss)) {
            if (player.hitpoints <= 0 || player.coords !in struck) continue
            player.soundSynth(TENTACLE_HIT_SYNTH)
            fights.hitWithSanity(boss, player, damage)
        }
    }

    /** She launches the bind and comes after her target, until she reaches it or gives up. */
    fun bind(fight: WhispererFight, target: Player, afterChase: () -> Unit) {
        fights.startAction(fight)
        val boss = fight.boss
        val now = deps.mapClock.cycle
        fight.chaseStart = now
        fight.meleeReadyAt = now + fight.difficulty.chaseDelay
        fights.engage(boss, target)
        boss.anim(BIND_SEQ)
        boss.spotanim(BIND_CAST_SPOTANIM, height = BIND_CAST_HEIGHT)
        target.soundSynth(BIND_CAST_SYNTH)

        val endCycle = bindEndCycle(fight, target)
        deps.bossProjectile(
            spotanim = BIND_TRAVEL_SPOTANIM.asRSCM(RSCMType.SPOTANIM),
            src = boss.coords.translate(1, 1),
            target = target.coords,
            startHeight = BIND_START_HEIGHT,
            endHeight = BIND_END_HEIGHT,
            delay = BIND_START_DELAY,
            travel = endCycle - BIND_START_DELAY,
            curve = BIND_ANGLE,
            progress = BIND_PROGRESS,
            homing = target,
        )
        val landsAt = (endCycle + CLIENT_CYCLES_PER_TICK - 1) / CLIENT_CYCLES_PER_TICK
        deps.worldQueues.add(landsAt) {
            if (boss.isSlotAssigned && target.isValidTarget()) landBind(fight, target)
        }

        enterMeleeForm(boss)
        boss.movementLocked = true
        fights.later(fight, fight.difficulty.chaseDelay) { boss.movementLocked = false }
        var wasFrozen = CombatEffects.isFrozen(boss)
        var frozenAt = CHASE_TICKS
        for (tick in 1..CHASE_TICKS) {
            fights.later(fight, tick) {
                val frozen = CombatEffects.isFrozen(boss)
                // Frozen any earlier, she stands still but does not give up.
                if (frozen && !wasFrozen && tick >= landsAt) frozenAt = tick - 1
                wasFrozen = frozen
                if (frozen && CombatEffects.frozenTicks(target) > 0) {
                    CombatEffects.unfreeze(target)
                }
                val outOfTime = tick == CHASE_TICKS
                val nearDeath = fight.specialsDone && boss.hitpoints < CHASE_ENDS_BELOW
                val heldBack = tick >= frozenAt + FROZEN_CHASE_TICKS
                if (outOfTime || nearDeath || heldBack) {
                    leaveMeleeForm(boss)
                    afterChase()
                }
            }
        }
    }

    private fun bindEndCycle(fight: WhispererFight, target: Player): Int {
        val centre = fight.boss.coords.translate(1, 1)
        val slowdown =
            when (centre.chebyshevDistance(target.coords)) {
                in 0..3 -> 30
                4 -> 10
                else -> 0
            }
        return fight.difficulty.bindEndCycle + if (fight.awakened) 0 else slowdown
    }

    private fun landBind(fight: WhispererFight, target: Player) {
        target.mes(BIND_MESSAGE)
        target.spotanim(BIND_IMPACT_SPOTANIM, height = BIND_IMPACT_HEIGHT)
        target.soundSynth(BIND_IMPACT_SYNTH)
        CombatEffects.freeze(target, BIND_DURATION_TICKS, force = true, notify = false)
        if (fight.chaseStart == null) return
        for (tick in 1..BIND_SYNTH_TICKS) {
            fights.later(fight, tick) { target.soundSynth(BIND_HOLD_SYNTH) }
        }
    }

    /** Strikes as soon as the target is next to her, even in the middle of a volley. */
    fun meleeIfClose(fight: WhispererFight, target: Player, afterMelee: () -> Unit) {
        val now = deps.mapClock.cycle
        if (fight.running != null || fights.enraging(fight) || now < fight.meleeReadyAt) return
        if (!fight.boss.isWithinDistance(target, 1)) return

        val chaseStart = fight.chaseStart
        val lastMoment = chaseStart != null && now - chaseStart >= LATE_MELEE_TICKS
        fights.startAction(fight)
        fight.boss.movementLocked = true
        strikeTwice(fight, target)
        if (lastMoment) leaveMeleeForm(fight.boss)
        val recovery = if (lastMoment) 1 else MELEE_RECOVERY
        fight.meleeReadyAt = now + recovery + 1
        fights.later(fight, recovery) {
            leaveMeleeForm(fight.boss)
            afterMelee()
        }
    }

    fun strikeTwice(fight: WhispererFight, target: Player) {
        val boss = fight.boss
        val damage = deps.random.of(fight.difficulty.meleeHit)
        val penetration = fight.difficulty.meleePenetration
        boss.anim(MELEE_SEQ)
        target.soundSynth(MELEE_SYNTH_1)
        target.soundSynth(MELEE_SYNTH_2, delay = CLIENT_CYCLES_PER_TICK)
        if (target.vars[PROTECT_FROM_MELEE] == 0) fights.spoilPerfectKill(boss)
        target.combatPlayDefendAnim()
        fights.hit(boss, target, HitType.Melee, damage, penetration)
        deps.worldQueues.add(1) {
            if (boss.isSlotAssigned && target.isValidTarget()) {
                fights.hit(boss, target, HitType.Melee, damage, penetration)
            }
        }
    }

    @OptIn(InternalApi::class)
    private fun enterMeleeForm(boss: Npc) {
        boss.transmog(ServerCacheManager.getNpc(MELEE_NPC)!!, Int.MAX_VALUE)
        boss.assignUid()
        boss.apRangeOverride = MELEE_AP_RANGE
    }

    @OptIn(InternalApi::class)
    fun leaveMeleeForm(boss: Npc) {
        if (!boss.isSlotAssigned || boss.visType.id != MELEE_NPC.asRSCM(RSCMType.NPC)) return
        boss.transmog(ServerCacheManager.getNpc(BOSS_NPC)!!, Int.MAX_VALUE)
        boss.assignUid()
        boss.apRangeOverride = null
    }

    companion object {
        const val BOSS_NPC = "npc.whisperer"
        const val MELEE_NPC = "npc.whisperer_melee"
        const val BIND_SEQ = "seq.npc_whisperer_01_summon_leeches_01"

        private const val CLIENT_CYCLES_PER_TICK = 30

        private const val SHOT_START_DELAY = 30
        private const val SHOT_TRAVEL = 60
        private const val SHOT_FLIGHT_TICKS = 3
        private const val SHOT_START_HEIGHT = 350
        private const val SHOT_END_HEIGHT = 100
        private const val SHOT_ANGLE = 254
        private const val SHOT_PROGRESS = 128
        private const val SHOT_IMPACT_HEIGHT = 100
        private const val IMPACT_SLOT = 2
        private const val DEFEND_ANIM_DELAY = 30

        private const val TENTACLE_NPC = "npc.whisperer_tentacle"
        private const val TENTACLE_SPAWN_SEQ = "seq.npc_whisperer_tentacle_01_spawn_01"
        private const val TENTACLE_ATTACK_SEQ = "seq.npc_whisperer_tentacle_01_attack_01"
        private const val TENTACLE_SPAWN_SPOTANIM =
            "spotanim.spotanim_whisperer_tentacle_01_spawn_01"
        private const val TENTACLE_ATTACK_SPOTANIM =
            "spotanim.spotanim_whisperer_tentacle_01_attack_02"
        private const val TENTACLE_SPAWN_SYNTH = "synth.dt2_whisperer_tentacle_spawn_04"
        private val TENTACLE_ATTACK_SYNTHS =
            listOf(
                "synth.dt2_whisperer_tentacle_attack_whoosh_p1_02",
                "synth.dt2_whisperer_tentacle_attack_whoosh_p2_02",
                "synth.dt2_whisperer_tentacle_splash_06",
                "synth.dt2_whisperer_tentacle_ripple_centre_splash_02",
            )
        private const val TENTACLE_SPLASH_SYNTH = "synth.dt2_tentacle_centre_splash_seq_02"
        private const val TENTACLE_HIT_SYNTH = "synth.dt2_whisperer_water_splash_player_impact_05"
        private const val TENTACLE_SIZE = 3
        private const val TENTACLE_LIFETIME = 4
        private const val TENTACLE_ATTACK_DELAY = 1
        private const val TENTACLE_SPLASH_DELAY = 2
        private const val TENTACLE_STRIKE_DELAY = 3
        private const val ENRAGED_TENTACLES_AWAKENED = 3
        private const val WALL_FROM_SPECIALS = 4

        private const val SPLASH_STEPS = 4
        private const val SPLASH_STEP_CYCLES = 5
        private val SPLASH_SPOTANIMS =
            listOf(
                "spotanim.spotanim_water_splash_01",
                "spotanim.spotanim_water_splash_02",
                "spotanim.spotanim_water_splash_03",
                "spotanim.spotanim_water_splash_04",
            )

        private val NORTH = 0 to 4
        private val X = listOf(-4 to -4, -4 to 4, 4 to -4, 4 to 4)
        private val PLUS = listOf(0 to -4, NORTH, -4 to 0, 4 to 0)
        private val RING = X + PLUS
        private val WALL = listOf(-1 to -4, 0 to -4, 1 to -4, -1 to 4, NORTH, 1 to 4)

        private const val BIND_TRAVEL_SPOTANIM = "spotanim.whisperer_entangle_travel"
        private const val BIND_IMPACT_SPOTANIM = "spotanim.whisperer_entangle_impact"
        private const val BIND_CAST_SPOTANIM = "spotanim.entangle_casting"
        private const val BIND_CAST_HEIGHT = 120
        private const val BIND_CAST_SYNTH = "synth.entangle_cast_and_fire"
        private const val BIND_IMPACT_SYNTH = "synth.dt2_whisperer_green_bind_04"
        private const val BIND_HOLD_SYNTH = "synth.paralyze"
        private const val BIND_SYNTH_TICKS = 6
        private const val BIND_MESSAGE = "<col=ff3045>The Whisperer binds you in place!"
        private const val BIND_START_DELAY = 80
        private const val BIND_START_HEIGHT = 580
        private const val BIND_END_HEIGHT = 0
        private const val BIND_ANGLE = 16
        private const val BIND_PROGRESS = 150
        private const val BIND_IMPACT_HEIGHT = 100
        private const val BIND_DURATION_TICKS = 13

        private const val CHASE_TICKS = 15
        private const val FROZEN_CHASE_TICKS = 4
        private const val CHASE_ENDS_BELOW = 100

        private const val MELEE_SEQ = "seq.npc_whisperer_01_attack_melee_01"
        private const val MELEE_SYNTH_1 = "synth.dt2_whisperer_melee_player_impact_01"
        private const val MELEE_SYNTH_2 = "synth.dt2_whisperer_melee_player_impact_02"
        private const val MELEE_AP_RANGE = 1
        private const val MELEE_RECOVERY = 3
        private const val LATE_MELEE_TICKS = 13
        private const val PROTECT_FROM_MELEE = "varbit.prayer_protectfrommelee"
    }
}
