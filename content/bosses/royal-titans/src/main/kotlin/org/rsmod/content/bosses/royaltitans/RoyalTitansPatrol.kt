package org.rsmod.content.bosses.royaltitans

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.types.MoveRestrict
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.IdentityHashMap
import kotlin.math.abs
import kotlin.math.max
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.route.StepFactory
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionStrategy
import org.rsmod.routefinder.flag.CollisionFlag

@Singleton
class RoyalTitansPatrol
@Inject
constructor(
    private val deps: BossDeps,
    private val aiPlayerInteractions: AiPlayerInteractions,
    private val stepFactory: StepFactory,
) {
    private val logger = InlineLogger()
    private val states: MutableMap<Npc, State> = IdentityHashMap()

    fun start(
        npc: Npc,
        target: Player,
        westStrip: Boolean,
        spawnTick: Int = deps.mapClock.cycle,
    ) {
        val state = State(target, westStrip)
        states[npc] = state
        state.playableZ = measureStrip(npc)
        val origin = npc.spawnCoords
        state.edgeX = origin.x
        state.backX =
            if (westStrip) origin.x - STRIP_HALF_WIDTH else origin.x + STRIP_HALF_WIDTH
        npc.moveRestrict = MoveRestrict.Normal
        lockFacing(npc, state)
        scheduleInitialWalk(npc, state, spawnTick)
        tick(npc)
    }

    fun stop(npc: Npc) {
        states.remove(npc)
    }

    internal fun onAttack(npc: Npc, choice: TitanAttackChoice) {
        val state = states[npc] ?: return
        if (state.mode != Mode.Engaged) return
        val tick = deps.mapClock.cycle
        val spot = spotOf(npc, state)
        if (
            spot == Spot.Edge &&
                choice == TitanAttackChoice.Stomp &&
                deps.random.of(100) < STAY_AFTER_STOMP_PERCENT
        ) {
            return
        }
        val advance = spot == Spot.Back && deps.random.of(100) < ADVANCE_PERCENT
        val x = if (spot == Spot.Edge || !advance) state.backX else state.edgeX
        val here = npc.coords
        val dest =
            if (advance) {
                val aim = state.target.coords.z - 1
                val y = aim.coerceIn(state.playableZ)
                CoordGrid(x, y, here.level)
            } else {
                val candidates = mutableListOf<CoordGrid>()
                for (y in state.playableZ) {
                    val steps = max(abs(x - here.x), abs(y - here.z))
                    if (steps !in WALK_MIN_STEPS..WALK_MAX_STEPS) continue
                    val candidate = CoordGrid(x, y, here.level)
                    if (pathTo(npc, candidate) != null) {
                        candidates += candidate
                    }
                }
                if (candidates.isEmpty()) {
                    return
                }
                candidates[deps.random.of(candidates.size)]
            }
        planWalk(npc, state, dest, advance, tick)
    }

    private fun scheduleInitialWalk(npc: Npc, state: State, spawnTick: Int) {
        val here = npc.coords
        val dest = CoordGrid(state.backX, here.z, here.level)
        val steps = max(abs(dest.x - here.x), abs(dest.z - here.z))
        deps.encounter(npc).nextAttackTick = spawnTick + INITIAL_WALK_DELAY + steps + 1
        if (steps <= 0) return
        val plan =
            WalkPlan(
                startAt = spawnTick + INITIAL_WALK_DELAY,
                dest = dest,
                advance = false,
                steps = steps,
            )
        state.plan = plan
        schedulePlan(npc, state, plan, INITIAL_WALK_DELAY)
    }

    private fun planWalk(
        npc: Npc,
        state: State,
        dest: CoordGrid,
        advance: Boolean,
        tick: Int,
    ): Boolean {
        val here = npc.coords
        val steps = max(abs(dest.x - here.x), abs(dest.z - here.z))
        if (steps <= 0 || pathTo(npc, dest) == null) return false
        val startAt = tick + WALK_DELAY_TICKS
        val plan = WalkPlan(startAt, dest, advance, steps)
        state.plan = plan
        schedulePlan(npc, state, plan, WALK_DELAY_TICKS)
        deps.encounter(npc).nextAttackTick = startAt + steps + 1
        return true
    }

    private fun schedulePlan(npc: Npc, state: State, plan: WalkPlan, delay: Int) {
        deps.worldQueues.add(delay.coerceAtLeast(1)) { beginWalk(npc, state, plan) }
    }

    private fun beginWalk(npc: Npc, state: State, plan: WalkPlan) {
        if (states[npc] !== state || state.mode != Mode.Engaged || state.plan !== plan) return
        state.plan = null
        if (!npc.isSlotAssigned || npc.hitpoints <= 0 || !state.target.isValidTarget()) return
        if (npc.movementLocked) {
            deps.encounter(npc).nextAttackTick = deps.mapClock.cycle
            return
        }
        val path = pathTo(npc, plan.dest)
        if (path.isNullOrEmpty()) {
            deps.encounter(npc).nextAttackTick = deps.mapClock.cycle
            return
        }
        if (plan.advance) {
            TitanElement.of(npc)?.let { element ->
                npc.say(RoyalTitansSpeech.flavor(element, deps.random))
            }
        }
        state.mode = Mode.Walking
        state.since = deps.mapClock.cycle
        state.walkFrom = npc.coords
        state.walkDest = plan.dest
        npc.ignoreCombatInteractions = true
        npc.clearInteraction()
        npc.moveRestrict = MoveRestrict.Blocked
        npc.walk(path) { arrive(npc, state) }
    }

    private fun arrive(npc: Npc, state: State) {
        if (state.mode != Mode.Walking) return
        state.mode = Mode.Engaged
        state.since = deps.mapClock.cycle
        state.plan = null
        npc.abortRoute()
        npc.moveRestrict = MoveRestrict.Normal
        npc.ignoreCombatInteractions = false
        if (
            states[npc] !== state ||
                !npc.isSlotAssigned ||
                npc.hitpoints <= 0 ||
                !state.target.isValidTarget()
        ) {
            return
        }
        lockFacing(npc, state)
        deps.worldQueues.add(SETTLE_TICKS) {
            if (states[npc] !== state || state.mode != Mode.Engaged) return@add
            if (
                !npc.isSlotAssigned || npc.hitpoints <= 0 || !state.target.isValidTarget()
            ) {
                return@add
            }
            if (!npc.isFacingLocked) {
                lockFacing(npc, state)
            }
            state.since = deps.mapClock.cycle
            deps.encounter(npc).nextAttackTick = deps.mapClock.cycle
            npc.apPlayer2(state.target, aiPlayerInteractions)
        }
    }

    private fun measureStrip(npc: Npc): IntRange {
        val level = npc.coords.level
        val baseX = npc.coords.x
        val baseZ = npc.coords.z
        val size = npc.size
        fun fits(z: Int): Boolean {
            for (dz in 0 until size) {
                for (dx in 0 until size) {
                    val flags = deps.collision[baseX + dx, z + dz, level]
                    if (flags and CollisionFlag.BLOCK_WALK == 0) return false
                }
            }
            return true
        }
        var low = baseZ
        while (low > 0 && fits(low - 1)) low--
        var high = baseZ
        while (high < MAX_Z && fits(high + 1)) high++
        return low..high
    }

    private fun tick(npc: Npc) {
        deps.worldQueues.add(1) {
            val state = states[npc] ?: return@add
            if (!npc.isSlotAssigned || npc.hitpoints <= 0 || !state.target.isValidTarget()) {
                states.remove(npc)
                return@add
            }
            runCatching { advance(npc, state) }
                .onFailure {
                    logger.warn(it) {
                        "[royal-titans] patrol failed for ${npc.type.internalName}"
                    }
                    recover(npc, state)
                    states.remove(npc)
                }
            if (states.containsKey(npc)) {
                tick(npc)
            }
        }
    }

    private fun advance(npc: Npc, state: State) {
        val tick = deps.mapClock.cycle
        when (state.mode) {
            Mode.Walking -> {
                when {
                    npc.routeDestination.isEmpty() -> arrive(npc, state)
                    tick - state.since >= MAX_WALK_TICKS -> {
                        logger.warn {
                            "[royal-titans] patrol stuck ${npc.type.internalName} " +
                                "from=(${state.walkFrom.x}, ${state.walkFrom.z}) " +
                                "now=(${npc.coords.x}, ${npc.coords.z}) " +
                                "dest=(${state.walkDest.x}, ${state.walkDest.z}) " +
                                "moveRestrict=${npc.moveRestrict} speed=${npc.moveSpeed}"
                        }
                        arrive(npc, state)
                    }
                }
            }
            Mode.Engaged -> {
                if (!npc.isFacingLocked) {
                    lockFacing(npc, state)
                }
                if (state.plan != null) {
                    return
                }
                if (spotOf(npc, state) != Spot.Edge) {
                    if (state.tracking) {
                        restoreAfterTrack(npc, state)
                    }
                    return
                }
                val due = nextAttackDue(npc)
                val delay = due - tick
                val aim = (state.target.coords.z - 1).coerceIn(state.playableZ)
                val step = (aim - npc.coords.z).coerceIn(-1, 1)
                if (delay > 1 && step != 0 && !npc.movementLocked) {
                    npc.ignoreCombatInteractions = true
                    npc.clearInteraction()
                    npc.moveRestrict = MoveRestrict.Blocked
                    state.tracking = true
                    npc.walk(CoordGrid(npc.coords.x, npc.coords.z + step, npc.coords.level))
                } else if (state.tracking) {
                    restoreAfterTrack(npc, state)
                }
            }
        }
    }

    private fun restoreAfterTrack(npc: Npc, state: State) {
        state.tracking = false
        npc.abortRoute()
        npc.moveRestrict = MoveRestrict.Normal
        npc.ignoreCombatInteractions = false
        if (!npc.isSlotAssigned || npc.hitpoints <= 0 || !state.target.isValidTarget()) return
        lockFacing(npc, state)
        npc.apPlayer2(state.target, aiPlayerInteractions)
    }

    private fun nextAttackDue(npc: Npc): Int {
        val encounter = deps.encounter(npc)
        return encounter.nextAttackTick ?: (encounter.lastAbilityTick + ATTACK_RATE)
    }

    private fun spotOf(npc: Npc, state: State): Spot =
        if (npc.coords.x == state.edgeX) Spot.Edge else Spot.Back

    private fun recover(npc: Npc, state: State) {
        npc.abortRoute()
        npc.ignoreCombatInteractions = false
        npc.moveRestrict = MoveRestrict.Normal
        if (!npc.isSlotAssigned || npc.hitpoints <= 0 || !state.target.isValidTarget()) return
        npc.apPlayer2(state.target, aiPlayerInteractions)
    }

    private fun pathTo(npc: Npc, dest: CoordGrid): List<CoordGrid>? {
        if (dest == npc.coords) return emptyList()
        val selfFlag = npc.blockWalkCollisionFlag
        if (selfFlag != null) {
            npc.removeBlockWalkCollision(deps.collision, npc.coords)
        }
        val path =
            try {
                stepFactory.createPath(
                    source = npc.coords,
                    destination = dest,
                    size = npc.size,
                    extraFlag = 0,
                    collision = CollisionStrategy.Blocked,
                )
            } finally {
                if (selfFlag != null) {
                    npc.addBlockWalkCollision(deps.collision, npc.coords)
                }
            }
        return path.takeIf { it.lastOrNull() == dest }
    }

    private fun lockFacing(npc: Npc, state: State) {
        val offset = if (state.westStrip) FACE_DISTANCE else -FACE_DISTANCE
        val target = CoordGrid(npc.coords.x + offset, npc.coords.z, npc.coords.level)
        npc.lockFacing(target, targetWidth = 1, targetLength = 1)
    }

    private enum class Mode {
        Engaged,
        Walking,
    }

    private enum class Spot {
        Edge,
        Back,
    }

    private class WalkPlan(
        val startAt: Int,
        val dest: CoordGrid,
        val advance: Boolean,
        val steps: Int,
    )

    private class State(var target: Player, val westStrip: Boolean) {
        var mode: Mode = Mode.Engaged
        var since: Int = 0
        var playableZ: IntRange = 0..0
        var edgeX: Int = 0
        var backX: Int = 0
        var walkFrom: CoordGrid = CoordGrid.NULL
        var walkDest: CoordGrid = CoordGrid.NULL
        var plan: WalkPlan? = null
        var tracking: Boolean = false
    }

    private companion object {
        private const val STRIP_HALF_WIDTH = 2
        private const val INITIAL_WALK_DELAY = 5
        private const val WALK_DELAY_TICKS = 9
        private const val WALK_MIN_STEPS = 2
        private const val WALK_MAX_STEPS = 6
        private const val STAY_AFTER_STOMP_PERCENT = 83
        private const val ADVANCE_PERCENT = 45
        private const val SETTLE_TICKS = 2
        private const val ATTACK_RATE = 7
        private const val MAX_WALK_TICKS = 20
        private const val FACE_DISTANCE = 8
        private const val MAX_Z = 16383
    }
}
