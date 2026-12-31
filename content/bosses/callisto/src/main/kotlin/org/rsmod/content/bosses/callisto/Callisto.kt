package org.rsmod.content.bosses.callisto

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.ProjAnimType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.repeatTick
import org.rsmod.api.bosses.runtime.suppressAttacks
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.events.NpcHitEvents
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.api.player.output.Camera
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onEvent
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.hit.HitType
import org.rsmod.game.interact.InteractionPlayer
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.StepValidator

data class BearDen(
    val key: String,
    val bossNpc: String,
    val multi: Boolean,
    val meleeHit: IntRange,
    val rangedMaxHit: Int,
    val magicCooldown: IntRange,
    val roarSpotanim: String,
    val minX: Int,
    val maxX: Int,
    val minZ: Int,
    val maxZ: Int,
    val trapMinX: Int,
    val trapMaxX: Int,
    val trapMinZ: Int,
    val trapMaxZ: Int,
) {
    fun contains(coord: CoordGrid): Boolean =
        coord.level == LEVEL && coord.x in minX..maxX && coord.z in minZ..maxZ

    companion object {
        const val LEVEL = 0
    }
}

val ARTIO_DEN =
    BearDen(
        key = "artio",
        bossNpc = "npc.callisto_singles",
        multi = false,
        meleeHit = 15..35,
        rangedMaxHit = 17,
        magicCooldown = 50..70,
        roarSpotanim = "spotanim.fx_callisto_enrage_small",
        minX = 1739,
        maxX = 1777,
        minZ = 11525,
        maxZ = 11562,
        trapMinX = 1751,
        trapMaxX = 1767,
        trapMinZ = 11533,
        trapMaxZ = 11552,
    )

val CALLISTO_DEN =
    BearDen(
        key = "callisto",
        bossNpc = "npc.callisto",
        multi = true,
        meleeHit = 35..55,
        rangedMaxHit = 31,
        magicCooldown = 30..70,
        roarSpotanim = "spotanim.fx_callisto_enrage",
        minX = 3341,
        maxX = 3377,
        minZ = 10309,
        maxZ = 10347,
        trapMinX = 3351,
        trapMaxX = 3367,
        trapMinZ = 10317,
        trapMaxZ = 10336,
    )

class Artio
@Inject
constructor(deps: BossDeps, locRepo: LocRepository, aiPlayerInteractions: AiPlayerInteractions) :
    WildernessBear(ARTIO_DEN, deps, locRepo, aiPlayerInteractions)

class Callisto
@Inject
constructor(deps: BossDeps, locRepo: LocRepository, aiPlayerInteractions: AiPlayerInteractions) :
    WildernessBear(CALLISTO_DEN, deps, locRepo, aiPlayerInteractions)

abstract class WildernessBear(
    private val den: BearDen,
    deps: BossDeps,
    private val locRepo: LocRepository,
    private val aiPlayerInteractions: AiPlayerInteractions,
) : BossPluginScript(deps) {

    private val postAttackHandler = "${den.key}.post_attack"
    private val magicHandler = "${den.key}.magic"
    private val bossId by lazy { den.bossNpc.asRSCM(RSCMType.NPC) }
    private val traps = mutableMapOf<CoordGrid, LocInfo>()

    private val magicReady = varnExpired(MAGIC_AT_VARN)

    override val spec =
        boss(den.bossNpc) {
            stats(attackRate = RANGED_ATTACK_DELAY)

            val melee =
                ability(MELEE) {
                    attackDelay = MELEE_ATTACK_DELAY
                    anim("seq.npc_callisto_attack_melee01")
                    hit {
                        damage(den.meleeHit).roll()
                        type(Melee)
                        penetration(MELEE_PRAYER_PENETRATION)
                        target =
                            if (den.multi) AllInRadius(radius = 1, of = CurrentTarget)
                            else CurrentTarget
                    }
                    include(external(postAttackHandler))
                }

            val ranged =
                ability(RANGED) {
                    attackDelay = RANGED_ATTACK_DELAY
                    anim("seq.npc_callisto_attack_ranged01")
                    spotanim("spotanim.fx_callisto_ranged_spotanim")
                    include(
                        onEach(
                            AllInRadius(radius = ARENA_RADIUS),
                            Effect.Projectile(
                                spotanim = "spotanim.fx_callisto_ranged_projectile",
                                config = RANGED_PROJECTILE_CONFIG,
                                hit =
                                    Effect.Hit(
                                        damage = Accuracy(Roll(0..den.rangedMaxHit)),
                                        type = Ranged,
                                    ),
                                landing =
                                    landingFx(
                                        "spotanim.fx_callisto_ranged_impact",
                                        synth = "synth.wbr_callisto_boomerrang_impact_02",
                                    ),
                            ),
                        )
                    )
                    include(external(postAttackHandler))
                }

            val magic =
                ability(MAGIC) {
                    attackDelay = MAGIC_ATTACK_DELAY
                    anim("seq.npc_callisto_attack_magic01")
                    include(external(magicHandler))
                    include(external(postAttackHandler))
                }

            phase(PHASE_FIGHT) {
                weightedSelectorRandom {
                    +random(melee, weight = 1, requires = WithinMeleeRange)
                    +random(magic, weight = 1, requires = !WithinMeleeRange and magicReady)
                    +random(ranged, weight = 1, requires = !WithinMeleeRange and !magicReady)
                }
            }
        }

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)
        deps.extensionRegistry.register(postAttackHandler) { _, npc, _, _ -> onAttack(npc) }
        deps.extensionRegistry.register(magicHandler) { _, npc, target, _ ->
            launchMagicOrb(npc, target)
        }
        onEvent<NpcStateEvents.Spawn>(bossId) { resetFight(npc) }
        onEvent<NpcStateEvents.Respawn> {
            if (npc.id != bossId) return@onEvent
            resetFight(npc)
            npc.anim("seq.npc_callisto_spawn01")
            deps.suppressAttacks(npc, RESPAWN_ATTACK_DELAY)
        }
        onEvent<NpcHitEvents.Impact>(bossId) {
            if (npc.hitpoints > 0) checkRoar(npc)
            else deps.worldQueues.add(DEATH_TRAP_SHUT_DELAY) { springAllTraps() }
        }
        onAiTimer(den.bossNpc) {
            checkRoar(npc)
            syncAttackRange(npc)
        }
    }

    private fun resetFight(npc: Npc) {
        npc.vars[ROARS_VARN] = 0
        npc.vars[ROAR_AT_VARN] = 0
        npc.vars[TRAPS_AT_VARN] = 0
        npc.vars[MAGIC_AT_VARN] = deps.mapClock.cycle + roll(FIRST_MAGIC_DELAY)
        npc.vars["varn.freeze_guaranteed"] = 1
        npc.aiTimer(1)
    }

    private fun roll(range: IntRange): Int = deps.random.of(range.first, range.last)

    /** The bear chases its target, but shoots from where it stands whenever an attack is ready. */
    private fun syncAttackRange(npc: Npc) {
        val target = npc.combatTarget() ?: return
        val attackReady = deps.mapClock.cycle >= (deps.encounter(npc).nextAttackTick ?: 0)
        val shoot = CombatEffects.isFrozen(npc) || attackReady
        if (shoot == (npc.mode == NpcMode.ApPlayer2)) return
        if (shoot) {
            npc.apRangeOverride = ARENA_RADIUS
            npc.apPlayer2(target, aiPlayerInteractions)
        } else {
            npc.apRangeOverride = null
            npc.opPlayer2(target, aiPlayerInteractions)
        }
    }

    private fun Npc.combatTarget(): Player? =
        (interaction as? InteractionPlayer)?.uid?.resolve(deps.playerList)

    private fun checkRoar(npc: Npc) {
        if (npc.hitpoints <= 0) return
        val roars = npc.vars[ROARS_VARN]
        val threshold = ROAR_THRESHOLDS.getOrNull(roars) ?: return
        if (npc.hitpoints * 100 >= npc.baseHitpointsLvl * threshold) return
        val clock = deps.mapClock.cycle
        if (clock < npc.vars[ROAR_AT_VARN]) return

        npc.vars[ROARS_VARN] = roars + 1
        npc.vars[ROAR_AT_VARN] = clock + ROAR_TICKS
        npc.anim("seq.npc_callisto_enraged01")
        npc.spotanim(den.roarSpotanim)
        CombatEffects.unfreeze(npc)
        npc.movementLocked = true
        deps.worldQueues.add(ROAR_TICKS) { npc.movementLocked = false }
        deps.encounter(npc).nextAttackTick = clock + ROAR_ATTACK_DELAY
        scheduleTraps(npc, maxOf(clock + 1, npc.vars[TRAPS_AT_VARN]))
    }

    private fun onAttack(npc: Npc) {
        val clock = deps.mapClock.cycle
        npc.vars[ROAR_AT_VARN] = clock + ROAR_AFTER_ATTACK_DELAY
        if (npc.vars[ROARS_VARN] == 0) return
        val trapsAt = npc.vars[TRAPS_AT_VARN]
        if (clock + 1 >= trapsAt) scheduleTraps(npc, maxOf(clock, trapsAt))
    }

    private fun scheduleTraps(npc: Npc, tick: Int) {
        npc.vars[TRAPS_AT_VARN] = tick + TRAP_INTERVAL
        val delay = tick - deps.mapClock.cycle
        if (delay <= 0) deployTraps(npc)
        else deps.worldQueues.add(delay) { if (npc.isValidTarget()) deployTraps(npc) }
    }

    private fun deployTraps(npc: Npc) {
        val tiles = pickTrapTiles(npc)
        if (tiles.isEmpty()) return
        val telegraph = SpotanimType("spotanim.fx_callisto_trap".asRSCM(RSCMType.SPOTANIM))
        for (tile in tiles) {
            deps.worldRepo.spotanimMap(telegraph, tile)
            deps.worldRepo.soundArea(tile, TRAP_SPAWN_SOUND, radius = TRAP_SPAWN_SOUND_RADIUS)
        }
        deps.worldQueues.add(1) {
            if (!npc.isValidTarget()) return@add
            val placed = tiles.filter { it !in traps }
            for (tile in placed) {
                traps[tile] =
                    locRepo.add(
                        tile,
                        TRAP_LOC,
                        TRAP_DURATION,
                        LocAngle.West,
                        LocShape.CentrepieceStraight,
                        onDespawn = { traps.remove(tile) },
                    )
            }
            watchTraps(npc, placed.toSet())
        }
    }

    private fun pickTrapTiles(npc: Npc): Set<CoordGrid> {
        val players = deps.playerList.count { den.contains(it.coords) }
        val count = (players * TRAPS_PER_PLAYER).coerceIn(TRAPS_PER_PLAYER, MAX_TRAPS_PER_BATCH)
        val tiles = mutableSetOf<CoordGrid>()
        var attempts = 0
        while (tiles.size < count && attempts++ < TRAP_TILE_ATTEMPTS) {
            val x = den.trapMinX + deps.random.of(den.trapMaxX - den.trapMinX + 1)
            val z = den.trapMinZ + deps.random.of(den.trapMaxZ - den.trapMinZ + 1)
            val tile = CoordGrid(x, z, BearDen.LEVEL)
            if (tile in traps || deps.collision.isWalkBlocked(tile)) continue
            if (npc.isWithinDistance(tile, 0)) continue
            tiles += tile
        }
        return tiles
    }

    private fun watchTraps(npc: Npc, batch: Set<CoordGrid>) {
        val armed = batch.toMutableSet()
        deps.repeatTick(
            ticks = TRAP_DURATION,
            onTick = { _ ->
                armed.retainAll(traps.keys)
                if (armed.isEmpty()) return@repeatTick false
                for (player in deps.playerList) {
                    val tile = player.coords
                    if (tile !in armed || player.hitpoints <= 0) continue
                    armed -= tile
                    springTrap(npc, player, tile)
                }
                true
            },
        )
    }

    private fun springTrap(
        npc: Npc,
        player: Player,
        tile: CoordGrid,
        hitDelay: Int = TRAP_HIT_DELAY,
    ) {
        val loc = traps.remove(tile) ?: return
        deps.worldRepo.locAnim(loc, TRAP_ACTIVATE_SEQ)
        deps.worldRepo.soundArea(tile, TRAP_HIT_SOUND, radius = TRAP_SHUT_SOUND_RADIUS)
        deps.worldQueues.add(1) { locRepo.del(loc, Int.MAX_VALUE) }
        player.mes(TRAP_MESSAGE)
        bind(player, TRAP_BIND_TICKS)
        player.queueHit(
            npc,
            hitDelay,
            HitType.Melee,
            roll(TRAP_DAMAGE),
            deps.playerHitModifier,
            penetration = MELEE_PRAYER_PENETRATION,
        )
    }

    private fun bind(player: Player, ticks: Int) {
        val lockTicks = max(ticks, CombatEffects.frozenTicks(player))
        player.frozen = true
        player.routeDestination.clear()
        player.timer("timer.combat_freeze", lockTicks)
    }

    private fun springAllTraps() {
        val sprung = traps.values.toList()
        traps.clear()
        for (loc in sprung) {
            deps.worldRepo.locAnim(loc, TRAP_ACTIVATE_SEQ)
            deps.worldRepo.soundArea(loc.coords, TRAP_SHUT_SOUND, radius = TRAP_SHUT_SOUND_RADIUS)
        }
        deps.worldQueues.add(1) { sprung.forEach { locRepo.del(it, Int.MAX_VALUE) } }
    }

    private fun launchMagicOrb(npc: Npc, target: Player) {
        npc.vars[MAGIC_AT_VARN] = deps.mapClock.cycle + roll(den.magicCooldown)
        val spotanim = "spotanim.windblast_travel".asRSCM(RSCMType.SPOTANIM)
        val proj = ProjAnim.fromNpcToPlayer(npc, target, spotanim, MAGIC_PROJECTILE)
        deps.worldRepo.projAnim(proj)
        val offset = npc.size / 2 + KNOCKBACK_ORIGIN_OFFSET
        val origin = npc.coords.translate(offset, offset)
        deps.worldQueues.add(proj.serverCycles - 1) { orbImpact(npc, target, origin) }
    }

    private fun orbImpact(npc: Npc, target: Player, origin: CoordGrid) {
        if (!npc.isValidTarget() || !target.isValidTarget() || !den.contains(target.coords)) return
        val centre = target.coords
        orbHit(npc, target, origin)
        if (!den.multi) return
        for (other in deps.playerList) {
            if (other === target || !other.isValidTarget()) continue
            if (other.coords.level != centre.level) continue
            if (other.coords.chebyshevDistance(centre) <= 1) orbHit(npc, other, origin)
        }
    }

    private fun orbHit(npc: Npc, player: Player, origin: CoordGrid) {
        if (player.vars[PROTECT_FROM_MAGIC] == 1) {
            player.queueHit(npc, BLOCKED_ORB_HIT_DELAY, HitType.Magic, 0, deps.playerHitModifier)
            return
        }
        val damage = knockBack(npc, player, origin)
        player.queueHit(npc, KNOCKBACK_HIT_DELAY, HitType.Magic, damage, deps.playerHitModifier)
    }

    /**
     * Throws [player] up to 3 tiles away from [origin] and returns the damage, which grows with every
     * tile a wall cuts off. A bear trap in the way also ends the flight, but only springs.
     */
    private fun knockBack(npc: Npc, player: Player, origin: CoordGrid): Int {
        val start = player.coords
        val (dx, dz) = knockBackDirection(start.x - origin.x, start.z - origin.z)

        val steps = StepValidator(deps.collision)
        var dest = start
        var moved = 0
        while (moved < KNOCKBACK_TILES && (moved == 0 || dest !in traps)) {
            if (!steps.canTravel(dest.level, dest.x, dest.z, dx, dz)) break
            dest = dest.translate(dx, dz)
            moved++
        }
        val trapped = moved > 0 && dest in traps

        PathingEntityCommon.exactMove(
            player,
            start,
            dest,
            EXACTMOVE_DELAY1,
            EXACTMOVE_DELAY2,
            knockBackAngle(dx, dz),
            deps.collision,
        )
        player.anim(FLYBACK_SEQ, delay = FLYBACK_SEQ_DELAY)
        player.soundSynth("synth.wbr_callisto_white_proj_impact_02")
        player.soundSynth("synth.wbr_callisto_player_throw_back_01")
        Camera.camShake(player, CamShakeAxis.FORWARDS_BACKWARDS, random = 2, amplitude = 10, rate = 10)
        bind(player, KNOCKBACK_BIND_TICKS)
        deps.worldQueues.add(CAM_SHAKE_TICKS) {
            if (player.isSlotAssigned) Camera.camReset(player)
        }
        if (trapped) springTrap(npc, player, dest, hitDelay = KNOCKBACK_HIT_DELAY)
        return if (trapped) KNOCKBACK_DAMAGE.last() else KNOCKBACK_DAMAGE[moved]
    }

    private companion object {
        private const val PHASE_FIGHT = "fight"
        private const val MELEE = "melee"
        private const val RANGED = "ranged"
        private const val MAGIC = "magic"

        private const val ROARS_VARN = "varn.callisto_roars"
        private const val MAGIC_AT_VARN = "varn.callisto_magic_at"
        private const val TRAPS_AT_VARN = "varn.callisto_traps_at"
        private const val ROAR_AT_VARN = "varn.callisto_roar_at"

        private const val ARENA_RADIUS = 20
        private const val MELEE_PRAYER_PENETRATION = 50
        private const val RANGED_ATTACK_DELAY = 5
        private const val MELEE_ATTACK_DELAY = 6
        private const val MAGIC_ATTACK_DELAY = 8
        private const val RESPAWN_ATTACK_DELAY = 7
        private val FIRST_MAGIC_DELAY = 5..15

        private const val ROAR_TICKS = 4
        private const val ROAR_ATTACK_DELAY = 6
        private const val ROAR_AFTER_ATTACK_DELAY = 2
        private val ROAR_THRESHOLDS = listOf(66, 33)

        private const val TRAP_LOC = "loc.callisto_trap_loc"
        private const val TRAP_ACTIVATE_SEQ = "seq.trap_bear01_activate"
        private const val TRAP_MESSAGE = "<col=ef1020>The bear trap immobilizes you.</col>"
        private const val TRAP_SPAWN_SOUND = "synth.wbr_callisto_bear_trap_spawn_01"
        private const val TRAP_HIT_SOUND = "synth.wbr_callisto_bear_trap_impact_01"
        private const val TRAP_SHUT_SOUND = "synth.wbr_callisto_bear_trap_shut_no_player_01"
        private const val TRAP_SPAWN_SOUND_RADIUS = 15
        private const val TRAP_SHUT_SOUND_RADIUS = 3
        private const val TRAPS_PER_PLAYER = 5
        private const val MAX_TRAPS_PER_BATCH = 10
        private const val TRAP_INTERVAL = 6
        private val TRAP_DAMAGE = 10..15
        private const val TRAP_TILE_ATTEMPTS = 50
        private const val TRAP_DURATION = 50
        private const val TRAP_BIND_TICKS = 4
        private const val TRAP_HIT_DELAY = 2
        private const val DEATH_TRAP_SHUT_DELAY = 5

        private const val PROTECT_FROM_MAGIC = "varbit.prayer_protectfrommagic"
        private const val KNOCKBACK_TILES = 3
        private const val KNOCKBACK_ORIGIN_OFFSET = 2
        private const val KNOCKBACK_HIT_DELAY = 4
        private const val BLOCKED_ORB_HIT_DELAY = 2
        private val KNOCKBACK_DAMAGE = intArrayOf(50, 35, 20, 5)
        private const val FLYBACK_SEQ = "seq.human_troll_flyback_withsound"
        private const val FLYBACK_SEQ_DELAY = 20
        private const val EXACTMOVE_DELAY1 = 10
        private const val EXACTMOVE_DELAY2 = 30
        private const val KNOCKBACK_BIND_TICKS = 5
        private const val CAM_SHAKE_TICKS = 3

        private val RANGED_PROJECTILE_CONFIG =
            ProjectileConfig(
                startHeight = 0,
                endHeight = 40,
                startDelay = 30,
                travelTime = 12,
                angle = 10,
                progress = 50,
                stepMultiplier = 6,
            )

        private val MAGIC_PROJECTILE =
            ProjAnimType(
                startHeight = 40,
                endHeight = 40,
                delay = 60,
                angle = 10,
                lengthAdjustment = 12,
                progress = 50,
                stepMultiplier = 12,
            )
    }
}

/** Diagonal once the shorter axis is more than half the longer one, otherwise along the longer. */
internal fun knockBackDirection(dx: Int, dz: Int): Pair<Int, Int> {
    val shorter = min(abs(dx), abs(dz))
    val longer = max(abs(dx), abs(dz))
    return when {
        longer == 0 -> 0 to 1
        shorter * 2 > longer -> dx.sign to dz.sign
        abs(dx) > abs(dz) -> dx.sign to 0
        else -> 0 to dz.sign
    }
}

private fun knockBackAngle(dx: Int, dz: Int): Int =
    when {
        dz > 0 && dx >= 0 -> ANGLE_SOUTH
        dx > 0 -> ANGLE_WEST
        dz < 0 -> ANGLE_NORTH
        else -> ANGLE_EAST
    }

private const val ANGLE_SOUTH = 0
private const val ANGLE_WEST = 512
private const val ANGLE_NORTH = 1024
private const val ANGLE_EAST = 1536
