package org.rsmod.content.bosses.dukesucellus

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import kotlin.math.abs
import kotlin.math.sign
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.bosses.runtime.repeatTick
import org.rsmod.api.bosses.runtime.spawnOwnedNpc
import org.rsmod.api.config.refs.done.hitmark_groups
import org.rsmod.api.mechanics.toxins.impl.PlayerPoison
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.statSub
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/** The attacks only the awakened Duke has: his bile and the Orbs of Darkness. */
class DukeSucellusAwakened @Inject constructor(private val deps: BossDeps) {
    fun registerExtensions() {
        deps.extensionRegistry.register(BILE) { _, npc, target, _ -> coverInBile(npc, target) }
        deps.extensionRegistry.register(ORBS) { _, npc, _, _ -> castOrb(npc, fromEast = true) }
    }

    private fun coverInBile(npc: Npc, target: Player) {
        if (!target.isValidTarget()) return
        target.mes(BILE_MESSAGE)
        target.soundSynth(BILE_SYNTH)
        deps.bossProjectile(
            spotanim = BILE_PROJECTILE.asRSCM(RSCMType.SPOTANIM),
            src = npc.coords.translate(BILE_SOURCE_DX, BILE_SOURCE_DZ),
            target = target.coords,
            startHeight = BILE_START_HEIGHT,
            endHeight = BILE_END_HEIGHT,
            delay = BILE_DELAY,
            travel = BILE_TRAVEL + BILE_TRAVEL_PER_TILE * npc.distanceTo(target),
            curve = 0,
            progress = BILE_PROGRESS,
            homing = target,
        )
        drip(npc, target)
    }

    /** Leaves a pool on every tile [target] steps on; an older pool underfoot burns each tick. */
    private fun drip(npc: Npc, target: Player) {
        val pools = HashMap<CoordGrid, Int>()
        var previous: CoordGrid? = null
        var elapsed = 0
        deps.repeatTick(
            ticks = DRIP_TICKS + POOL_TICKS,
            onTick = { _ ->
                val reachable = target.isValidTarget() && npc.isWithinDistance(target, ARENA_RANGE)
                if (!npc.isFightingDuke() || !reachable) return@repeatTick false
                val now = elapsed++
                pools.values.removeIf { now - it > POOL_TICKS }
                val current = target.coords
                if (current in pools) burn(npc, target)
                if (now < DRIP_TICKS) {
                    steppedTiles(previous, current)
                        .filter { pools.putIfAbsent(it, now) == null }
                        .forEach(::spawnPool)
                }
                previous = current
                true
            },
        )
    }

    private fun steppedTiles(from: CoordGrid?, to: CoordGrid): List<CoordGrid> {
        if (from == null || from.chebyshevDistance(to) != RUN_STEPS) return listOf(to)
        val dx = to.x - from.x
        val dz = to.z - from.z
        val between =
            from.translate(
                if (abs(dx) == RUN_STEPS) dx.sign else 0,
                if (abs(dz) == RUN_STEPS) dz.sign else 0,
            )
        return listOf(between, to)
    }

    private fun spawnPool(tile: CoordGrid) {
        val angle = LocAngle[deps.random.of(LocAngle.entries.size)]
        // Locs spawned from a world queue are deleted one tick sooner than their duration.
        deps.locRepo.add(tile, POOL_LOC, POOL_TICKS + 1, angle, LocShape.CentrepieceStraight)
    }

    private fun burn(npc: Npc, target: Player) {
        npc.spoilPerfectKill()
        target.queueHit(
            npc,
            1,
            HitType.Typeless,
            deps.random.of(POOL_DAMAGE),
            deps.playerHitModifier,
            hitmark = hitmark_groups.poison_damage,
        )
        PlayerPoison.tryPoison(target, POOL_POISON_SEVERITY, notifyOnRefresh = false)
    }

    private fun castOrb(npc: Npc, fromEast: Boolean) {
        val start = npc.coords.translate(if (fromEast) ORB_EAST_DX else ORB_WEST_DX, -1)
        mapSpot(ORB_SHADOW_SPOTANIM, start)
        deps.worldQueues.add(ORB_RISE_TICKS) {
            if (npc.isFightingDuke()) releaseOrb(npc, start, step = if (fromEast) -1 else 1)
        }
        deps.worldQueues.add(ORB_INTERVAL) {
            if (npc.isFightingDuke()) castOrb(npc, fromEast = deps.random.of(2) == 0)
        }
    }

    private fun releaseOrb(npc: Npc, start: CoordGrid, step: Int) {
        val orb = deps.spawnOwnedNpc(npc, ORB_NPC, start) ?: return
        orb.mode = NpcMode.None
        mapSpot(ORB_BURST_SPOTANIM, start)
        deps.worldRepo.soundArea(start, ORB_RISE_SYNTH, radius = ORB_SYNTH_RADIUS)
        var steps = 0
        deps.repeatTick(
            ticks = Int.MAX_VALUE,
            onTick = { _ ->
                if (!orb.isSlotAssigned) return@repeatTick false
                val fighting = npc.isFightingDuke()
                val struck = if (fighting) playersOn(orb.coords) else emptyList()
                if (fighting && struck.isEmpty() && steps < ORB_STEPS) {
                    steps++
                    orb.teleport(deps.collision, orb.coords.translate(step, 0))
                    return@repeatTick true
                }
                struck.forEach { strikeWithOrb(npc, it) }
                if (fighting) {
                    mapSpot(ORB_BURST_SPOTANIM, orb.coords)
                    deps.worldRepo.soundArea(orb.coords, ORB_BURST_SYNTH, radius = ORB_SYNTH_RADIUS)
                }
                deps.npcRepo.del(orb, Int.MAX_VALUE)
                false
            },
        )
    }

    private fun strikeWithOrb(npc: Npc, target: Player) {
        npc.spoilPerfectKill()
        // UNVERIFIED: the lower bound. The wiki only gives the maximum of 27.
        val damage = deps.random.of(ORB_DAMAGE)
        target.queueHit(npc, 1, HitType.Typeless, damage, deps.playerHitModifier)
        for (stat in ServerCacheManager.getStats().values) {
            if (stat.gameval != "stat.hitpoints") target.statSub(stat.gameval, ORB_STAT_DRAIN, 0)
        }
    }

    private fun playersOn(tile: CoordGrid): List<Player> =
        deps.playerList.filter { it.coords == tile && it.isValidTarget() }

    private fun mapSpot(spot: String, coords: CoordGrid) {
        deps.worldRepo.spotanimMap(SpotanimType(spot.asRSCM(RSCMType.SPOTANIM)), coords)
    }

    companion object {
        internal const val BILE = "duke_sucellus.bile"
        internal const val ORBS = "duke_sucellus.orbs"

        private const val ARENA_RANGE = 25
        private const val RUN_STEPS = 2

        private const val BILE_MESSAGE =
            "<col=ff3045>Duke Sucellus covers you in bile. " +
                "It slowly drips off your body and onto the floor."
        private const val BILE_SYNTH = "synth.bane_tolna_spit"
        private const val BILE_PROJECTILE = "spotanim.olm_acid_spit"
        private const val BILE_SOURCE_DX = 3
        private const val BILE_SOURCE_DZ = 1
        private const val BILE_START_HEIGHT = 32
        private const val BILE_END_HEIGHT = 40
        private const val BILE_DELAY = 32
        private const val BILE_TRAVEL = 14
        private const val BILE_TRAVEL_PER_TILE = 5
        private const val BILE_PROGRESS = 32
        private const val DRIP_TICKS = 15
        private const val POOL_LOC = "loc.olm_acid_pool"
        private const val POOL_TICKS = 9
        private val POOL_DAMAGE = 9..12
        private const val POOL_POISON_SEVERITY = 6

        private const val ORB_NPC = "npc.toa_het_orb"
        private const val ORB_SHADOW_SPOTANIM = "spotanim.shadow_burst_impact"
        private const val ORB_BURST_SPOTANIM = "spotanim.shadow_rush_impact"
        private const val ORB_RISE_SYNTH = "synth.toa_path_of_het_orb_spawn_01"
        private const val ORB_BURST_SYNTH = "synth.shadow_rush_impact"
        private const val ORB_SYNTH_RADIUS = 4
        private const val ORB_EAST_DX = 8
        private const val ORB_WEST_DX = -2
        private const val ORB_STEPS = 10
        private const val ORB_RISE_TICKS = 3
        private const val ORB_INTERVAL = 12
        private val ORB_DAMAGE = 1..27
        private const val ORB_STAT_DRAIN = 8
    }
}

internal fun Npc.isFightingDuke(): Boolean =
    isSlotAssigned && hitpoints > 0 && isVisType("npc.duke_sucellus_awake")

internal fun Npc.isAwakenedDuke(): Boolean = vars["varn.awakened_state"] == 1

/** Avoidable damage costs the bigger loot of a perfect kill, unless Duke is already beaten. */
internal fun Npc.spoilPerfectKill() {
    if (hitpoints > 0) vars["varn.dt2_imperfect_kill"] = 1
}
