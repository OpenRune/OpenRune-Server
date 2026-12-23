package org.rsmod.content.minigames.gotr

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import kotlin.math.min
import org.rsmod.annotations.InternalApi
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.heal
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.hit.Hitmark
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid

internal enum class Creature(
    val npc: String,
    val attack: String,
    val defend: String,
    val death: String,
    val range: Int,
) {
    PYRAMID(
        npc = "npc.gotr_abyssal_pyramid",
        attack = "seq.gotr_abyssal_pyramid_attack",
        defend = "seq.gotr_abyssal_pyramid_defend",
        death = "seq.gotr_abyssal_pyramid_death",
        range = 10,
    ),
    WALKER(
        npc = "npc.gotr_abyssal_walker",
        attack = "seq.gotr_abyssal_walker_attack",
        defend = "seq.gotr_abyssal_walker_defend",
        death = "seq.gotr_abyssal_walker_death",
        range = 1,
    ),
    LEECH(
        npc = "npc.gotr_abyssal_leech",
        attack = "seq.gotr_abyssal_leech_attack",
        defend = "seq.gotr_abyssal_leech_defend",
        death = "seq.gotr_abyssal_leech_death",
        range = 1,
    ),
}

private sealed class Fighter(val npc: Npc, val defend: String) {
    var nextAttack: Int = 0

    val isAlive: Boolean
        get() = npc.isSlotAssigned && npc.hitpoints > 0

    class Abyssal(npc: Npc, val creature: Creature) : Fighter(npc, creature.defend) {
        var foe: Guardian? = null
    }

    class Guardian(npc: Npc, val ranged: Boolean, defend: String, val route: List<CoordGrid>) :
        Fighter(npc, defend) {
        var leg: Int = 0
    }
}

/** What the creatures attack while no guardian keeps them busy, and how much blows are worth. */
internal interface RiftStronghold {
    /** Ticks between two blows at the stronghold; `null` leaves it to the creature. */
    val assaultTicks: Int?
        get() = null

    fun targetOf(creature: Npc): Npc?

    fun struck(target: Npc, source: Npc, damage: Int)

    fun damage(source: Npc, target: Npc, rolled: Int): Int = rolled
}

class RiftFightDeps
@Inject
constructor(
    internal val npcs: NpcRepository,
    internal val locs: LocRepository,
    internal val world: WorldRepository,
    internal val worldQueues: WorldQueueList,
    internal val random: GameRandom,
)

/** Abyssal creatures against rift guardians, both in the minigame and in the quest before it. */
internal class RiftFight(
    private val deps: RiftFightDeps,
    private val stronghold: RiftStronghold,
) {
    private val creatures = mutableListOf<Fighter.Abyssal>()
    private val guardians = mutableListOf<Fighter.Guardian>()
    private var clock = 0

    val guardianCount: Int
        get() = guardians.size

    val creatureCount: Int
        get() = creatures.size

    fun tick() {
        clock++
        creatures.removeAll { !it.npc.isSlotAssigned }
        guardians.removeAll { !it.npc.isSlotAssigned }
        creatures.filter { it.isAlive }.forEach(::act)
        guardians.filter { it.isAlive }.forEach(::act)
    }

    fun spawn(creature: Creature, tile: CoordGrid) {
        val npc = Npc(creature.npc, tile)
        deps.npcs.add(npc, LIFETIME)
        creatures += Fighter.Abyssal(npc, creature)
    }

    /** A guardian gets up from the pile at [tile] and walks its [route] to the north. */
    fun raise(type: NpcServerType, tile: CoordGrid, isRanged: Boolean, route: List<CoordGrid>) {
        val guardian = station(type, tile, isRanged, route)
        guardian.npc.anim("seq.rift_guardian_spawn")
        guardian.nextAttack = clock + SPAWN_TICKS
        guardian.npc.delay(SPAWN_TICKS)
    }

    fun station(type: NpcServerType, tile: CoordGrid, isRanged: Boolean) {
        station(type, tile, isRanged, emptyList())
    }

    private fun station(
        type: NpcServerType,
        tile: CoordGrid,
        isRanged: Boolean,
        route: List<CoordGrid>,
    ): Fighter.Guardian {
        val npc = Npc(type, tile)
        deps.npcs.add(npc, LIFETIME)
        val defend =
            if (isRanged) "seq.rift_guardian_defend_ranged" else "seq.rift_guardian_defend_melee"
        val guardian = Fighter.Guardian(npc, isRanged, defend, route)
        guardians += guardian
        return guardian
    }

    private fun act(attacker: Fighter.Abyssal) {
        val npc = attacker.npc
        val range = attacker.creature.range
        val foe = attacker.foe?.takeIf { it.isAlive && npc.canReach(it.npc, range) }
        val target = foe?.npc ?: stronghold.targetOf(npc) ?: return
        if (!npc.canReach(target, range)) {
            npc.approach(target)
            return
        }
        npc.abortRoute()
        if (clock < attacker.nextAttack) return

        val damage = swing(attacker, target, attacker.creature.attack)
        val delay = if (attacker.creature == Creature.PYRAMID) shoot(npc, target) else 1
        if (foe == null) {
            stronghold.assaultTicks?.let { attacker.nextAttack = clock + it }
        } else {
            foe.npc.anim(foe.defend)
        }
        deps.worldQueues.add(delay) {
            if (foe != null) hit(foe, npc, damage) else stronghold.struck(target, npc, damage)
        }
    }

    private fun act(guardian: Fighter.Guardian) {
        val npc = guardian.npc
        if (clock < guardian.nextAttack && npc.routeDestination.isNotEmpty()) return
        val sight = if (guardian.leg < guardian.route.size) SIGHT else SIGHT_AT_POST
        val foe =
            creatures
                .filter { it.isAlive && npc.distanceTo(it.npc) <= sight }
                .minByOrNull { npc.distanceTo(it.npc) }
        val range = if (guardian.ranged) GUARDIAN_RANGE else 1
        when {
            foe == null -> npc.follow(guardian)
            npc.canReach(foe.npc, range) -> strike(guardian, foe)
            else -> npc.approach(foe.npc)
        }
    }

    private fun strike(guardian: Fighter.Guardian, foe: Fighter.Abyssal) {
        val npc = guardian.npc
        npc.abortRoute()
        if (clock < guardian.nextAttack) return
        val attack =
            if (guardian.ranged) "seq.rift_guardian_attack_ranged"
            else "seq.rift_guardian_attack_melee"
        val damage = swing(guardian, foe.npc, attack)
        foe.npc.anim(foe.defend)
        foe.foe = guardian
        deps.worldQueues.add(if (guardian.ranged) 2 else 1) { hit(foe, npc, damage) }
    }

    private fun Npc.follow(guardian: Fighter.Guardian) {
        while (guardian.leg < guardian.route.size && coords == guardian.route[guardian.leg]) {
            guardian.leg++
        }
        if (routeDestination.isEmpty() && guardian.leg < guardian.route.size) {
            walk(guardian.route[guardian.leg])
        }
    }

    /** Rolls the damage; `attack` is a percentage and the strength param the random extra. */
    private fun swing(attacker: Fighter, target: Npc, seq: String): Int {
        val npc = attacker.npc
        attacker.nextAttack = clock + npc.type.param(params.attackrate)
        npc.facePathingEntitySquare(target)
        npc.anim(seq)
        if (deps.random.of(100) >= npc.attackLvl) return 0
        return npc.strengthLvl + deps.random.of(0, npc.type.param(params.melee_strength))
    }

    private fun shoot(npc: Npc, target: Npc): Int {
        val travel = SpotanimType("spotanim.pyramid_waterstrike_travel".asRSCM(RSCMType.SPOTANIM))
        deps.world.projAnim(npc, target, travel, "projanim.gotr_abyssal_pyramid")
        deps.world.soundArea(npc.coords, "synth.gotr_abyssal_pyramid_magic_att_02", radius = 8)
        return 2
    }

    fun creaturesAt(target: Npc): List<Npc> =
        creatures.filter { it.isAlive && it.npc.canReach(target, 1) }.map { it.npc }

    fun hitCreature(npc: Npc, source: Npc, damage: Int) {
        creatures.firstOrNull { it.npc === npc }?.let { hit(it, source, damage) }
    }

    private fun hit(target: Fighter, source: Npc, damage: Int) {
        val npc = target.npc
        if (!target.isAlive) return
        npc.takeHit(source, stronghold.damage(source, npc, damage), CREATURE_BAR)
        if (npc.hitpoints > 0) return
        npc.abortRoute()
        deps.worldQueues.add(1) {
            when (target) {
                is Fighter.Abyssal -> npc.dieAs(target.creature)
                is Fighter.Guardian -> npc.crumble()
            }
        }
    }

    private fun Npc.dieAs(creature: Creature) {
        if (!isSlotAssigned) return
        anim(creature.death)
        deps.worldQueues.add(DEATH_TICKS) { remove(this) }
    }

    private fun Npc.crumble() {
        if (!isSlotAssigned) return
        anim("seq.rift_guardian_death")
        deps.worldQueues.add(CRUMBLE_TICKS) {
            if (isSlotAssigned) {
                val angle = deps.random.pick(LocAngle.entries)
                deps.locs.add(
                    coords,
                    "loc.gotr_fallen_guardian",
                    REMAINS_TICKS,
                    angle,
                    LocShape.CentrepieceStraight,
                )
                remove(this)
            }
        }
    }

    private fun remove(npc: Npc) {
        if (npc.isSlotAssigned) deps.npcs.del(npc, Int.MAX_VALUE)
    }

    /** Everything that walks falls as if it was killed. */
    fun end() {
        for (creature in creatures) {
            creature.npc.hitpoints = 0
            creature.npc.abortRoute()
            creature.npc.dieAs(creature.creature)
        }
        for (guardian in guardians) {
            guardian.npc.hitpoints = 0
            guardian.npc.abortRoute()
            guardian.npc.crumble()
        }
        creatures.clear()
        guardians.clear()
    }

    private companion object {
        const val LIFETIME = 6000

        const val SIGHT = 5
        const val SIGHT_AT_POST = 10
        const val GUARDIAN_RANGE = 5

        const val SPAWN_TICKS = 4
        const val DEATH_TICKS = 2
        const val CRUMBLE_TICKS = 4
        const val REMAINS_TICKS = 28
    }
}

internal const val CREATURE_BAR = "headbar.health_30"
internal const val BARRIER_BAR = "headbar.health_50"
internal const val BARRIER_BAR_INTERVAL = 5
internal const val NEW_BARRIER_HITPOINTS = 20

internal fun Npc.takeHit(source: Npc?, damage: Int, bar: String) {
    val dealt = min(damage, hitpoints)
    hitpoints -= dealt
    showDamage(source, dealt)
    showHealth(bar)
}

internal fun Npc.showDamage(source: Npc?, damage: Int) {
    val mark = if (damage > 0) "hitmark.regular_damage_tint" else "hitmark.zero_damage_tint"
    val id = mark.asRSCM(RSCMType.HITMARK)
    showHitmark(
        if (source != null) Hitmark.fromNpcSource(id, id, id, damage, 0, source.slotId)
        else Hitmark.fromNoSource(id, id, id, damage, 0)
    )
}

internal fun Npc.showHealth(bar: String) {
    val type = ServerCacheManager.getHealthBar(bar) ?: return
    val fill =
        if (hitpoints <= 0) 0 else (hitpoints * type.segments / baseHitpointsLvl).coerceAtLeast(1)
    showHeadbar(Headbar.fromNoSource(type.id, type.id, fill, fill, 0, 0))
}

/** Turns a barrier into the next better one, which has at least half of its hitpoints. */
@OptIn(InternalApi::class)
internal fun Npc.strengthenBarrier(type: NpcServerType) {
    transmog(type, Int.MAX_VALUE)
    assignUid()
    baseHitpointsLvl = type.hitpoints
    defenceLvl = type.defence
    val healed = heal((type.hitpoints / 2 - hitpoints).coerceAtLeast(0), showHitsplat = true)
    if (healed == 0) showHealth(BARRIER_BAR)
}

/** Creatures know no way around things: they head straight for the side they come from. */
private fun Npc.approach(target: Npc) {
    val x = x.coerceIn(target.x, target.x + target.size - 1)
    val north = target.z + target.size
    val south = target.z - size
    val dest =
        when {
            z >= north -> CoordGrid(x, north)
            z + size <= target.z -> CoordGrid(x, south)
            else -> CoordGrid(x, z)
        }
    if (routeDestination.lastOrNull() != dest) walk(dest)
}

/** Range 1 excludes diagonals. */
private fun Npc.canReach(target: Npc, range: Int): Boolean {
    val dx = gap(x, size, target.x, target.size)
    val dz = gap(z, size, target.z, target.size)
    return if (range == 1) dx + dz <= 1 else maxOf(dx, dz) <= range
}

private fun gap(from: Int, fromSize: Int, to: Int, toSize: Int): Int =
    maxOf(to - (from + fromSize - 1), from - (to + toSize - 1), 0)
