package org.rsmod.content.bosses.spindel

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.min
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.repeatTick
import org.rsmod.api.bosses.runtime.spawnOwnedNpc
import org.rsmod.api.bosses.runtime.suppressAttacks
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.DamageExpr
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.combat.commons.types.MeleeAttackType
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.isAliveInWorld
import org.rsmod.api.npc.queueDeath
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.api.script.onEvent
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.module.PluginModule
import org.rsmod.plugin.scripts.ScriptContext

data class LairConfig(
    val key: String,
    val bossNpc: String,
    val spiderlingNpc: String,
    val level: Int,
    val minX: Int,
    val maxX: Int,
    val minZ: Int,
    val maxZ: Int,
    val meleeMaxHit: Int,
    val rangedMaxHit: Int,
    val magicMaxHit: Int,
    val webRadius: Int,
) {
    fun contains(coord: CoordGrid, margin: Int = 0): Boolean =
        coord.level == level &&
            coord.x in (minX - margin)..(maxX + margin) &&
            coord.z in (minZ - margin)..(maxZ + margin)
}

val SPINDEL_LAIR =
    LairConfig(
        key = "spindel",
        bossNpc = "npc.venenatis_singles",
        spiderlingNpc = "npc.spindel_spiderling",
        level = 2,
        minX = 1610,
        maxX = 1650,
        minZ = 11525,
        maxZ = 11570,
        meleeMaxHit = 14,
        rangedMaxHit = 31,
        magicMaxHit = 24,
        webRadius = 3,
    )

val VENENATIS_LAIR =
    LairConfig(
        key = "venenatis",
        bossNpc = "npc.venenatis",
        spiderlingNpc = "npc.venenatis_spiderling",
        level = 2,
        minX = 3405,
        maxX = 3440,
        minZ = 10180,
        maxZ = 10220,
        meleeMaxHit = 21,
        rangedMaxHit = 35,
        magicMaxHit = 30,
        webRadius = 4,
    )

/** Every living spiderling widens an extra roll that protection prayers do not block. */
internal fun rollVenenatisDamage(
    random: GameRandom,
    maxHit: Int,
    spiderlings: Int,
    praying: Boolean,
): Int {
    val blockable = if (praying) 0 else random.of(0, maxHit)
    val bonus = min(spiderlings * SPIDERLING_DAMAGE_BONUS, MAX_SPIDERLING_DAMAGE_BONUS)
    return blockable + random.of(0, bonus)
}

private const val SPIDERLING_DAMAGE_BONUS = 2
private const val MAX_SPIDERLING_DAMAGE_BONUS = 30

class Venenatis
@Inject
constructor(
    deps: BossDeps,
    private val routeFactory: RouteFactory,
    private val aiPlayerInteractions: AiPlayerInteractions,
    private val locRepo: LocRepository,
) : BossPluginScript(deps) {

    private val lairsById: Map<Int, LairConfig> by lazy {
        listOf(SPINDEL_LAIR, VENENATIS_LAIR).associateBy { it.bossNpc.asRSCM(RSCMType.NPC) }
    }

    private fun lairFor(npc: Npc): LairConfig = lairsById.getValue(npc.id)

    override val spec =
        boss(SPINDEL_LAIR.bossNpc, VENENATIS_LAIR.bossNpc) {
            stats(attackRate = ATTACK_RATE)

            val melee =
                ability("melee") {
                    anim("seq.npc_venenatis_melee_01")
                    hit {
                        damage(
                            damageRoll("varbit.prayer_protectfrommelee", LairConfig::meleeMaxHit)
                        )
                        type(Melee)
                        penetration(FULL_PENETRATION)
                        target = AllInRadius(radius = 1)
                    }
                    include(external("venenatis.post_attack"))
                }

            val rangedAttack =
                ability("ranged_attack") {
                    anim("seq.npc_venenatis_ranged_01")
                    include(
                        onEach(
                            AllInRadius(radius = ATTACK_RADIUS),
                            Effect.Projectile(
                                spotanim = "spotanim.fx_venenatis_ranged_projectile",
                                config = RANGED_PROJECTILE_CONFIG,
                                hit =
                                    Effect.Hit(
                                        damage =
                                            damageRoll(
                                                "varbit.prayer_protectfrommissiles",
                                                LairConfig::rangedMaxHit,
                                            ),
                                        type = Ranged,
                                        penetration = FULL_PENETRATION,
                                        spotanim = "spotanim.fx_venenatis_ranged_impact",
                                        spotanimHeight = RANGED_IMPACT_HEIGHT,
                                    ),
                            ),
                        )
                    )
                    include(external("venenatis.post_attack"))
                }

            val magicAttack =
                ability("magic_attack") {
                    anim("seq.npc_venenatis_magic_01")
                    include(
                        onEach(
                            AllInRadius(radius = ATTACK_RADIUS),
                            Effect.Projectile(
                                spotanim = "spotanim.fx_venenatis_magic_projectile",
                                config = MAGIC_PROJECTILE_CONFIG,
                                hit =
                                    Effect.Hit(
                                        damage =
                                            damageRoll(
                                                "varbit.prayer_protectfrommagic",
                                                LairConfig::magicMaxHit,
                                            ),
                                        type = Magic,
                                        penetration = FULL_PENETRATION,
                                        spotanim = "spotanim.fx_venenatis_magic_impact",
                                        spotanimHeight = MAGIC_IMPACT_HEIGHT,
                                    ),
                            ),
                        )
                    )
                    include(external("venenatis.post_attack"))
                }

            phase(PHASE_RANGED) {
                weightedSelectorRandom {
                    +random(melee, weight = 1, requires = WithinMeleeRange)
                    +random(rangedAttack, weight = 1, requires = Condition.Not(WithinMeleeRange))
                }
            }
            phase(PHASE_MAGIC) {
                weightedSelectorRandom {
                    +random(melee, weight = 1, requires = WithinMeleeRange)
                    +random(magicAttack, weight = 1, requires = Condition.Not(WithinMeleeRange))
                }
            }
        }

    override fun ScriptContext.startup() {
        BossCombat.register(
            this,
            spec,
            deps,
            onHit = { if (npc.hitpoints <= 0) killSpiderlings(npc) },
        )
        deps.extensionRegistry.register("venenatis.post_attack") { _, npc, target, _ ->
            onAttack(npc, target)
        }
        for (typeId in lairsById.keys) {
            onEvent<NpcStateEvents.Spawn>(typeId) { resetFightState(npc) }
        }
        onEvent<NpcStateEvents.Respawn> {
            if (npc.id !in lairsById) return@onEvent
            resetFightState(npc)
            npc.anim("seq.npc_venenatis_spawn_01")
            deps.suppressAttacks(npc, RESPAWN_ATTACK_DELAY)
        }
    }

    private fun resetFightState(npc: Npc) {
        npc.vars["varn.venenatis_attacks"] = 0
    }

    private fun damageRoll(prayer: String, maxHit: (LairConfig) -> Int): DamageExpr =
        DamageExpr.Accuracy(
            on =
                DamageExpr.Custom { npc, target ->
                    rollVenenatisDamage(
                        deps.random,
                        maxHit(lairFor(npc)),
                        deps.encounter(npc).ownedNpcSnapshot().count { it.isAliveInWorld() },
                        praying = target.vars[prayer] == 1,
                    )
                },
            meleeAttackType = MeleeAttackType.Stab,
        )

    private fun onAttack(npc: Npc, target: Player) {
        val encounter = deps.encounter(npc)
        val ranged = encounter.currentPhaseName == PHASE_RANGED
        val attack = npc.vars["varn.venenatis_attacks"] + 1
        when (attack) {
            SPIDERLING_ATTACK -> if (ranged) summonSpiderlings(npc)
            WEB_ATTACK -> if (!ranged) launchStickyWeb(npc, target)
            MOVE_ATTACK -> moveAcrossArena(npc)
            BLOCK_SIZE -> {
                val nextStyle = if (ranged) PHASE_MAGIC else PHASE_RANGED
                encounter.transitionTo(nextStyle, deps.mapClock.cycle)
                moveAcrossArena(npc)
            }
        }
        npc.vars["varn.venenatis_attacks"] = attack % BLOCK_SIZE
    }

    private fun summonSpiderlings(npc: Npc) {
        repeat(SPIDERLING_COUNT) {
            val tile = randomTile(npc, SPIDERLING_X, ARENA_Z)
            deps.spawnOwnedNpc(npc, lairFor(npc).spiderlingNpc, tile)?.respawns = false
        }
    }

    private fun killSpiderlings(npc: Npc) {
        val encounter = deps.encounter(npc)
        if (encounter.lethalHandled) return
        encounter.lethalHandled = true
        val spiderlings = encounter.ownedNpcSnapshot()
        deps.worldQueues.add(SPIDERLING_DEATH_DELAY) {
            spiderlings.filter { it.isAliveInWorld() }.forEach { it.queueDeath() }
        }
    }

    /** The next attack follows the run, whatever is left of the attack rate. */
    private fun moveAcrossArena(npc: Npc) {
        val dest = randomTile(npc, ROAM_X, ROAM_Z)
        deps.encounter(npc).nextAttackTick =
            deps.mapClock.cycle + npc.coords.chebyshevDistance(dest) / 2 + ARRIVE_ATTACK_DELAY
        npc.ignoreCombatInteractions = true
        npc.resetFaceEntity()
        npc.clearFacingLock()
        npc.walkTo(routeFactory, dest, speed = MoveSpeed.Run) {
            npc.ignoreCombatInteractions = false
            val next = pickArenaTarget(npc)
            if (next != null) {
                npc.apPlayer2(next, aiPlayerInteractions)
            }
        }
    }

    private fun randomTile(npc: Npc, x: IntRange, z: IntRange): CoordGrid =
        npc.spawnCoords.translate(deps.random.of(x), deps.random.of(z))

    private fun pickArenaTarget(npc: Npc): Player? {
        val candidates =
            deps.playerList.filter {
                it.isValidTarget() &&
                    it.coords.level == npc.coords.level &&
                    it.coords.chebyshevDistance(npc.spawnCoords) <= npc.type.maxRange
            }
        if (candidates.isEmpty()) return null
        val inAttackRange =
            candidates.filter { it.coords.chebyshevDistance(npc.coords) <= npc.attackRange }
        val pool = inAttackRange.ifEmpty { candidates }
        return pool[deps.random.of(pool.size)]
    }

    private fun launchStickyWeb(npc: Npc, target: Player) {
        val center = target.coords
        deps.bossProjectile(
            spotanim = "spotanim.fx_venenatis_web_projectile".asRSCM(RSCMType.SPOTANIM),
            src = npc.coords.translate(npc.size / 2, npc.size / 2),
            target = center,
            startHeight = WEB_PROJ_START_HEIGHT,
            endHeight = WEB_PROJ_END_HEIGHT,
            delay = WEB_PROJ_DELAY,
            travel = WEB_PROJ_TRAVEL,
            curve = WEB_PROJ_ANGLE,
        )
        val impact = SpotanimType("spotanim.fx_venenatis_web_impact".asRSCM(RSCMType.SPOTANIM))
        deps.worldRepo.spotanimMap(impact, center, delay = WEB_PROJ_TRAVEL)
        deps.worldQueues.add(WEB_LAND_TICKS) { deployWebZone(npc, center) }
    }

    private fun deployWebZone(npc: Npc, center: CoordGrid) {
        val footprint = webFootprint(npc, center)
        deps.worldRepo.soundArea(center, WEB_LAND_SOUND, radius = WEB_LAND_SOUND_RADIUS)
        for (tile in footprint) {
            locRepo.add(
                tile.coord,
                tile.locName,
                WEB_DURATION_TICKS + 1,
                LocAngle[tile.rotation],
                LocShape.CentrepieceStraight,
            )
        }
        val tiles = footprint.mapTo(mutableSetOf()) { it.coord }
        val warned = mutableSetOf<PlayerUid>()
        deps.repeatTick(
            ticks = WEB_DURATION_TICKS,
            onTick = { _ ->
                if (!npc.isSlotAssigned) return@repeatTick false
                for (player in deps.playerList) {
                    if (player.hitpoints > 0 && player.coords in tiles) {
                        if (warned.add(player.uid)) {
                            player.spam("You feel yourself drained by the webs!")
                        }
                        player.finishNpcHit(
                            npc,
                            1,
                            HitType.Typeless,
                            WEB_TICK_DAMAGE,
                            deps.playerHitModifier,
                        )
                        CombatEffects.statDrain(player, listOf("stat.prayer"), WEB_PRAYER_DRAIN)
                        player.runEnergy =
                            (player.runEnergy - WEB_RUN_ENERGY_DRAIN).coerceAtLeast(0)
                    }
                }
                true
            },
        )
    }

    private data class WebTile(val coord: CoordGrid, val locName: String, val rotation: Int)

    private fun webFootprint(npc: Npc, center: CoordGrid): List<WebTile> {
        val radius = lairFor(npc).webRadius
        val tiles = mutableListOf<WebTile>()
        for (dx in -radius..radius) {
            for (dz in -radius..radius) {
                if (abs(dx) + abs(dz) > radius * 2 - 2) continue
                val coord = center.translate(dx, dz)
                if (coord.x - npc.spawnCoords.x !in ARENA_X) continue
                if (coord.z - npc.spawnCoords.z !in ARENA_Z) continue
                val (locName, rotation) =
                    when {
                        abs(dx) == radius ->
                            "loc.wbr_venenatis_web_edge" to if (dx > 0) ROT_EAST else ROT_WEST
                        abs(dz) == radius ->
                            "loc.wbr_venenatis_web_edge" to if (dz > 0) ROT_NORTH else ROT_SOUTH
                        abs(dx) == radius - 1 && abs(dz) == radius - 1 ->
                            "loc.wbr_venenatis_web_corner" to
                                when {
                                    dx > 0 && dz < 0 -> ROT_EAST
                                    dx < 0 && dz < 0 -> ROT_SOUTH
                                    dx < 0 && dz > 0 -> ROT_WEST
                                    else -> ROT_NORTH
                                }
                        else -> "loc.wbr_venenatis_web_centre" to ROT_EAST
                    }
                tiles += WebTile(coord, locName, rotation)
            }
        }
        return tiles
    }

    private companion object {

        private const val PHASE_RANGED = "ranged_style"
        private const val PHASE_MAGIC = "magic_style"

        private const val ATTACK_RATE = 4
        private const val BLOCK_SIZE = 8
        private const val SPIDERLING_ATTACK = 1
        private const val WEB_ATTACK = 3
        private const val MOVE_ATTACK = 4

        private const val ARRIVE_ATTACK_DELAY = 2
        private const val RESPAWN_ATTACK_DELAY = 7
        private const val ATTACK_RADIUS = 20
        private const val FULL_PENETRATION = 100

        /** Offsets from the boss spawn. */
        private val ARENA_X = -6..10
        private val ARENA_Z = -7..11
        private val ROAM_X = -6..7
        private val ROAM_Z = -7..8
        private val SPIDERLING_X = -6..-1

        private const val SPIDERLING_COUNT = 2
        private const val SPIDERLING_DEATH_DELAY = 5

        private const val RANGED_IMPACT_HEIGHT = 30
        private val RANGED_PROJECTILE_CONFIG =
            ProjectileConfig(
                startHeight = 150,
                endHeight = 90,
                startDelay = 25,
                travelTime = 0,
                angle = 14,
                progress = 48,
                stepMultiplier = 2,
                originDistance = true,
            )

        private const val MAGIC_IMPACT_HEIGHT = 90
        private val MAGIC_PROJECTILE_CONFIG =
            ProjectileConfig(
                startHeight = 150,
                endHeight = 124,
                startDelay = 25,
                travelTime = 0,
                angle = 14,
                progress = 48,
                stepMultiplier = 2,
                originDistance = true,
            )

        private const val ROT_EAST = 0
        private const val ROT_SOUTH = 1
        private const val ROT_WEST = 2
        private const val ROT_NORTH = 3
        private const val WEB_PROJ_START_HEIGHT = 150
        private const val WEB_PROJ_END_HEIGHT = 0
        private const val WEB_PROJ_DELAY = 0
        private const val WEB_PROJ_TRAVEL = 120
        private const val WEB_PROJ_ANGLE = 30
        private const val WEB_LAND_TICKS = 4
        private const val WEB_LAND_SOUND = "synth.wbr_venenatis_spider_web_grid_land_impact_01"
        private const val WEB_LAND_SOUND_RADIUS = 15
        private const val WEB_DURATION_TICKS = 39
        private const val WEB_TICK_DAMAGE = 3
        private const val WEB_PRAYER_DRAIN = 3
        private const val WEB_RUN_ENERGY_DRAIN = 1000
    }
}

class VenenatisSpiderling
@Inject
constructor(deps: BossDeps) : BossPluginScript(deps) {
    private val lastDrainMessage = Collections.synchronizedMap(WeakHashMap<Player, Int>())

    override val spec =
        boss(SPINDEL_LAIR.spiderlingNpc, VENENATIS_LAIR.spiderlingNpc) {
            stats(attackRate = 4)
            val bite =
                ability("bite") {
                    anim("seq.small_spider_update_attack")
                    hit {
                        damage(DamageExpr.Accuracy(DamageExpr.Roll(0..MAX_HIT)))
                        type(Melee)
                    }
                    statDrain("stat.prayer", amount = 1)
                    include(external(DRAIN_MESSAGE_EXT))
                }
            phase("combat") { weightedSelectorRandom { +random(bite, weight = 1) } }
        }

    override fun ScriptContext.startup() {
        BossCombat.register(
            this,
            spec,
            deps,
            onModifyHit = { if (hit.isFromPlayer) hit.damage = npc.hitpoints },
        )
        deps.extensionRegistry.register(DRAIN_MESSAGE_EXT) { _, _, target, _ ->
            sendDrainMessage(target)
        }
    }

    private fun sendDrainMessage(target: Player) {
        val now = deps.mapClock.cycle
        val last = lastDrainMessage[target]
        if (last != null && now - last < DRAIN_MESSAGE_INTERVAL) return
        lastDrainMessage[target] = now
        target.spam("You feel yourself drained by the spiderling.")
    }

    private companion object {
        private const val MAX_HIT = 3
        private const val DRAIN_MESSAGE_INTERVAL = 4
        private const val DRAIN_MESSAGE_EXT = "venenatis.spiderling_drain"
    }
}

class VenenatisModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackValidateHook>(SpindelAttackValidateHook::class.java)
    }
}

internal class SpindelAttackValidateHook @Inject constructor() : NpcAttackValidateHook {
    private val spindelId by lazy { SPINDEL_LAIR.bossNpc.asRSCM(RSCMType.NPC) }

    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult =
        if (npc.id == spindelId) {
            NpcAttackValidateResult.BypassSingleWayPvnRestriction
        } else {
            NpcAttackValidateResult.Pass
        }
}
