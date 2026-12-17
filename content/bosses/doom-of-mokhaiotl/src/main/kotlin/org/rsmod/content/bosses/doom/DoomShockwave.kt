package org.rsmod.content.bosses.doom

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MoveRestrict
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.IdentityHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.repeatTick
import org.rsmod.api.bosses.runtime.spawnOwnedNpc
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.api.script.onNpcHit
import org.rsmod.api.script.onNpcQueue
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.entity.util.EntityTinting
import org.rsmod.game.hit.HitType
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

internal object DoomShockwave {
    const val VOLATILE_EARTH_EXT = "doom.volatile_earth"
    const val SLAM_EXT = "doom.shockwave_slam"
    const val END_EXT = "doom.shockwave_end"
    const val CHARGE_EXT = "doom.shockwave_charge"

    const val FIGHT_TICKS_TRIGGER = 79
    const val PRE_SHOCKWAVE_ROCK_THROW_DELAY = 5

    private const val CHARGE_DELAY = 15
    private const val CHARGE_LOOP_DELAY = 2
    private const val SLAM_WINDUP = 2
    private const val SLAM_GAP = 2
    private const val SLAM_HIT_DELAY = 2
    private const val END_DELAY = 1

    private const val CHARGE_SEQ = "seq.dom_area_charge"
    private const val CHARGE_LOOP_SEQ = "seq.dom_area_charge_loop"
    private const val SLAM_SEQ = "seq.doom_area_slam"
    private const val SLAM_SPOTANIM = "spotanim.vfx_doom_area_slam"
    private const val RETURN_IDLE_SEQ = "seq.doom_area_slam_return_idle"

    fun volatileEarth(delve: DoomDelve, scriptedRockThrow: AbilityRef): Effect =
        sequence(
            external(VOLATILE_EARTH_EXT, params = delve),
            if (delve.hasBurrow) Effect.NoOp else forceNext(scriptedRockThrow),
            after(CHARGE_DELAY, shockwave(delve)),
        )

    private fun shockwave(delve: DoomDelve): Effect =
        sequence(
            external(CHARGE_EXT),
            anim(CHARGE_SEQ),
            wait(CHARGE_LOOP_DELAY),
            anim(CHARGE_LOOP_SEQ),
            wait(SLAM_WINDUP),
            repeat(
                delve.shockwaveSlams,
                effect =
                    sequence(
                        anim(SLAM_SEQ),
                        spotanim(SLAM_SPOTANIM),
                        after(SLAM_HIT_DELAY, external(SLAM_EXT)),
                        wait(SLAM_GAP),
                    ),
            ),
            anim(RETURN_IDLE_SEQ),
            external(END_EXT),
            wait(END_DELAY),
            if (delve.hasBurrow) {
                sequence(
                    setVarn(DoomVarns.ROTATION_STEP, DoomCar.POST_SHOCKWAVE),
                    setVarn(DoomVarns.STEP_ATTACKS, 0),
                    setVarn(DoomVarns.ROCK_THROWN, 0),
                    nextAttackIn(0),
                )
            } else Effect.NoOp,
        )
}

internal class DoomOrbPair<N : Any> {
    var first: N? = null
        private set

    var second: N? = null
        private set

    var raised = false
        private set

    private var charged = false

    fun commit(orb: N) {
        if (first == null) first = orb else if (orb !== first && second == null) second = orb
    }

    fun charge(): N? {
        charged = true
        return second?.takeIf { !raised }?.also { raised = true }
    }

    // UNVERIFIED: a second orb popped before the area charge; the shield waits for the charge.
    fun popped(orb: N): Boolean {
        if (!charged || raised || orb !== second) return false
        raised = true
        return true
    }
}

internal class DoomShieldCover {
    private var tile: CoordGrid? = null
    private var tick: Int = -1

    fun stoodAt(sw: CoordGrid, tick: Int) {
        this.tile = sw
        this.tick = tick
    }

    fun at(present: CoordGrid?, tick: Int): CoordGrid? = if (this.tick == tick) tile else present

    companion object {
        const val SIZE = 3

        fun covers(sw: CoordGrid, player: CoordGrid): Boolean =
            player.x in sw.x until sw.x + SIZE && player.z in sw.z until sw.z + SIZE
    }
}

@Singleton
internal class DoomShockwaves
@Inject
constructor(
    private val deps: BossDeps,
    private val acid: DoomAcid,
) {
    private val waves: MutableMap<Npc, Wave> = IdentityHashMap()
    private val nodeWaves: MutableMap<Npc, Wave> = IdentityHashMap()
    private val nodeHitTicks: MutableMap<Npc, Int> = IdentityHashMap()

    private val ripples by lazy { RIPPLE_SPOTANIMS.map { SpotanimType(it.asRSCM(RSCMType.SPOTANIM)) } }

    private class Wave(val boss: Npc, val player: Player, val delve: DoomDelve) {
        val nodes: MutableList<Npc> = mutableListOf()
        val orbs = DoomOrbPair<Npc>()
        var shield: Npc? = null
        val shieldSpawned: Boolean
            get() = orbs.raised
        val cover = DoomShieldCover()
    }

    fun register(script: ScriptContext) {
        deps.extensionRegistry.register(DoomShockwave.VOLATILE_EARTH_EXT) { ext ->
            spawnNodes(ext.npc, ext.target, ext.params as DoomDelve)
        }
        deps.extensionRegistry.register(DoomShockwave.SLAM_EXT) { ext -> slam(ext.npc, ext.target) }
        deps.extensionRegistry.register(DoomShockwave.END_EXT) { ext ->
            val wave = waves[ext.npc] ?: return@register
            end(wave)
            deps.worldQueues.add(1) { if (waves[ext.npc] === wave) waves.remove(ext.npc) }
        }

        deps.extensionRegistry.register(DoomShockwave.CHARGE_EXT) { ext ->
            val wave = waves[ext.npc] ?: return@register
            wave.orbs.charge()?.let { raiseShield(wave, it) }
        }

        val nodeType = ServerCacheManager.getNpc(NODE.asRSCM(RSCMType.NPC))!!
        script.onNpcQueue(nodeType, "queue.death") { onNodeDeath(this) }
        script.onModifyNpcHit(nodeType) {
            val attacker = hit.playerAttacker(deps.playerList) ?: return@onModifyNpcHit
            if (hit.isDemonbaneOrEyeOfAyak()) attacker.clearAttackDelay()
            hit.damage = max(attacker.vars[MAX_HIT_VARP], 1)
            if (hit.damage >= npc.hitpoints) nodeWaves[npc]?.orbs?.commit(npc)
        }
        script.onNpcHit(nodeType) { nodeHitTicks[npc] = deps.mapClock.cycle }
        script.onEvent<NpcStateEvents.Delete> {
            waves.remove(npc)
            nodeWaves.remove(npc)
            nodeHitTicks.remove(npc)
        }
    }

    private fun spawnNodes(boss: Npc, player: Player, delve: DoomDelve) {
        val wave = Wave(boss, player, delve)
        val spawn = boss.spawnCoords
        val centre = boss.coords.translate(BOSS_HALF, BOSS_HALF)
        val atHome = boss.coords == spawn
        val reach = if (!atHome && deps.random.of(NODE_WIDE_ONE_IN.last) < NODE_WIDE_ONE_IN.first) NODE_REACH_WIDE else NODE_REACH
        val tiles =
            NODE_OFFSETS.map { (dx, dz) -> spawn.translate(dx, dz) }
                .filter { !underBoss(boss, it) && !deps.collision.isWalkBlocked(it) }
                .filter { centre.chebyshevDistance(it) in NODE_NEAREST..reach }
                .filter { deps.random.of(NODE_CHANCE.last) < NODE_CHANCE.first }
        for (tile in tiles) {
            val node = deps.spawnOwnedNpc(boss, NODE, tile) ?: continue
            node.mode = NpcMode.None
            node.ignoreCombatInteractions = true
            node.vars[DoomVarns.GUARANTEED_HIT] = 1
            node.anim(NODE_SPAWN_SEQ)
            wave.nodes += node
            nodeWaves[node] = wave
        }
        waves[boss] = wave
    }

    private suspend fun onNodeDeath(access: StandardNpcAccess) {
        val node = access.npc
        access.noneMode()
        access.hideAllOps()
        if (nodeHitTicks[node] == deps.mapClock.cycle) access.delay(1)
        val wave = nodeWaves[node]
        if (wave == null) {
            removeNode(node)
            return
        }
        wave.orbs.commit(node)
        val second = wave.orbs.second === node
        if (wave.shieldSpawned && !second) {
            removeNode(node)
            return
        }
        node.anim(NODE_POP_SEQ)
        if (wave.orbs.popped(node)) raiseShield(wave, node)
        access.delay(NODE_REMOVE_DELAY)
        removeNode(node)
    }

    private fun raiseShield(wave: Wave, second: Npc) {
        val first = wave.orbs.first ?: return
        spawnShield(wave, second.coords, first.coords)
        val others = wave.nodes.filter { it !== second && it !== first && it.isSlotAssigned }
        deps.worldQueues.add(1) { others.forEach { it.anim(NODE_DEATH_SEQ) } }
        deps.worldQueues.add(NODE_REMOVE_DELAY) { others.forEach(::removeNode) }
    }

    private fun spawnShield(wave: Wave, centre: CoordGrid, destination: CoordGrid) {
        val shield = deps.spawnOwnedNpc(wave.boss, SHIELD, centre.translate(-SHIELD_HALF, -SHIELD_HALF)) ?: return
        shield.mode = NpcMode.None
        shield.ignoreCombatInteractions = true
        shield.moveRestrict = MoveRestrict.NoClip
        shield.defaultMoveSpeed = if (wave.delve.shieldCrawls) MoveSpeed.Crawl else MoveSpeed.Walk
        shield.anim(SHIELD_SPAWN_SEQ)
        wave.shield = shield
        val target = destination.translate(-SHIELD_HALF, -SHIELD_HALF)
        val stepTicks = if (wave.delve.shieldCrawls) CRAWL_STEP_TICKS else 1
        var ticks = 0
        deps.repeatTick(
            ticks = Int.MAX_VALUE,
            onTick = { _ ->
                if (wave.shield !== shield || !shield.isSlotAssigned) {
                    tintInside(wave.player, inside = false)
                    return@repeatTick false
                }
                wave.cover.stoodAt(shield.coords, deps.mapClock.cycle)
                acid.clear(wave.player, shield.coords.translate(SHIELD_HALF, SHIELD_HALF))
                tintInside(wave.player, insideShield(wave, wave.player))
                if (shield.coords == target) {
                    dissolve(wave)
                    tintInside(wave.player, inside = false)
                    return@repeatTick false
                }
                if (ticks++ % stepTicks == 0) {
                    val next = step(shield, target)
                    acid.quench(wave.player, next.translate(SHIELD_HALF, SHIELD_HALF))
                }
                true
            },
        )
    }

    private fun step(shield: Npc, target: CoordGrid): CoordGrid {
        val from = shield.coords
        val next = from.translate((target.x - from.x).sign, (target.z - from.z).sign)
        shield.walk(next)
        return next
    }

    private fun tintInside(player: Player, inside: Boolean) {
        if (player.isSlotAssigned) player.tint(if (inside) SHIELD_TINT else NO_TINT)
    }

    private fun slam(boss: Npc, target: Player) {
        val centre = boss.coords.translate(BOSS_HALF, BOSS_HALF)
        val spawn = boss.spawnCoords
        for (dx in DoomArena.FLOOR_MIN_X..DoomArena.FLOOR_MAX_X) {
            for (dz in DoomArena.FLOOR_MIN_Z..DoomArena.FLOOR_MAX_Z) {
                val tile = spawn.translate(dx, dz)
                if (deps.collision.isWalkBlocked(tile)) continue
                val distance = max(abs(tile.x - centre.x), abs(tile.z - centre.z))
                deps.worldRepo.spotanimMap(deps.random.pick(ripples), tile, delay = (distance - RIPPLE_LEAD).coerceAtLeast(0))
            }
        }
        if (!target.isValidTarget() || coveredFromWave(waves[boss], target)) return
        target.queueHit(boss, 1, HitType.Typeless, deps.random.of(SLAM_DAMAGE), deps.playerHitModifier)
    }

    private fun coveredFromWave(wave: Wave?, player: Player): Boolean {
        val sw = wave?.cover?.at(wave.shield?.takeIf { it.isSlotAssigned }?.coords, deps.mapClock.cycle) ?: return false
        return DoomShieldCover.covers(sw, player.coords)
    }

    private fun insideShield(wave: Wave?, player: Player): Boolean {
        val shield = wave?.shield ?: return false
        if (!shield.isSlotAssigned) return false
        return DoomShieldCover.covers(shield.coords, player.coords)
    }

    private fun end(wave: Wave) {
        val remaining = wave.nodes.filter { it.isSlotAssigned && it.hitpoints > 0 }
        remaining.forEach { it.anim(NODE_DEATH_SEQ) }
        deps.worldQueues.add(NODE_DESPAWN_DELAY) { remaining.forEach(::removeNode) }
        val shield = wave.shield ?: return
        wave.shield = null
        if (!shield.isSlotAssigned) return
        wave.cover.stoodAt(shield.coords, deps.mapClock.cycle)
        deps.npcRepo.del(shield, Int.MAX_VALUE)
    }

    private fun dissolve(wave: Wave) {
        val shield = wave.shield ?: return
        wave.shield = null
        if (!shield.isSlotAssigned) return
        wave.cover.stoodAt(shield.coords, deps.mapClock.cycle)
        shield.anim(SHIELD_DEATH_SEQ)
        deps.worldQueues.add(1) { if (shield.isSlotAssigned) deps.npcRepo.del(shield, Int.MAX_VALUE) }
    }

    private fun removeNode(node: Npc) {
        nodeWaves.remove(node)
        nodeHitTicks.remove(node)
        if (node.isSlotAssigned) deps.npcRepo.del(node, Int.MAX_VALUE)
    }

    private fun underBoss(boss: Npc, tile: CoordGrid): Boolean =
        tile.x - boss.coords.x in 0 until boss.size && tile.z - boss.coords.z in 0 until boss.size

    private companion object {
        private const val NODE = "npc.dom_shockwave_path_node"
        private const val SHIELD = "npc.dom_shockwave_shield"
        private const val NODE_SPAWN_SEQ = "seq.area_node_spawn"
        private const val NODE_POP_SEQ = "seq.area_node_pop"
        private const val NODE_DEATH_SEQ = "seq.area_node_death"
        private const val SHIELD_SPAWN_SEQ = "seq.shield_spawn"
        private const val SHIELD_DEATH_SEQ = "seq.shield_death"

        private const val NODE_NEAREST = 4
        private const val NODE_REACH = 10
        private const val NODE_REACH_WIDE = 12
        private val NODE_CHANCE = 74..100
        private val NODE_WIDE_ONE_IN = 137..198
        private const val NODE_REMOVE_DELAY = 3
        private const val MAX_HIT_VARP = "varp.com_maxhit"
        private const val NODE_DESPAWN_DELAY = 2
        private const val SHIELD_HALF = DoomShieldCover.SIZE / 2
        private const val CRAWL_STEP_TICKS = 2
        private val SHIELD_TINT = EntityTinting(startCycle = 0, endCycle = 30, hue = 0, saturation = 0, lightness = 106, weight = 112)
        private val NO_TINT = EntityTinting(startCycle = 0, endCycle = 0, hue = -1, saturation = -1, lightness = -1, weight = 0)
        private const val BOSS_HALF = 2

        private val SLAM_DAMAGE = 26..42
        private const val RIPPLE_LEAD = 2
        private val RIPPLE_SPOTANIMS =
            listOf("spotanim.vfx_area_slam_01", "spotanim.vfx_area_slam_02", "spotanim.vfx_area_slam_03")

        private val NODE_OFFSETS =
            listOf(
                -10 to -8, -10 to 7, -9 to 3, -8 to 12, -7 to -6, -7 to -1, -7 to 10, -6 to 5,
                -5 to 2, -4 to -3, -4 to 8, -4 to 12, -3 to -7, -2 to 0, -2 to 4, -1 to 10,
                0 to -4, 0 to 3, 0 to 7, 0 to 14, 1 to -8, 1 to 0, 2 to 5, 2 to 12,
                3 to -3, 3 to 9, 4 to -10, 4 to -6, 4 to 2, 5 to 0, 6 to -8, 6 to 6,
                6 to 13, 7 to -2, 7 to 3, 7 to 9, 8 to -10, 9 to -6, 9 to 1, 10 to -3,
                10 to 7, 10 to 13, 11 to -9, 11 to 0, 11 to 3, 11 to 10, 11 to 14,
            )
    }
}
