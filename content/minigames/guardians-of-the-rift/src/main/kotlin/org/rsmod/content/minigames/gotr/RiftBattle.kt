package org.rsmod.content.minigames.gotr

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.min
import org.rsmod.annotations.InternalApi
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.heal
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.table.GotrBarrierSiteRow
import org.rsmod.api.table.GotrCellRow
import org.rsmod.api.table.GotrWaveRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.hit.Hitmark
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid

private enum class Creature(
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

internal class Barrier(val site: GotrBarrierSiteRow) {
    var cell: GotrCellRow? = null
    var npc: Npc? = null
    var isTileBroken: Boolean = false
}

/** The fight on the temple floor: abyssal creatures, rift guardians and the cell barriers. */
@Singleton
class RiftBattle
@Inject
constructor(
    private val npcs: NpcRepository,
    private val locs: LocRepository,
    private val world: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val random: GameRandom,
) {
    private val creatures = mutableListOf<Fighter.Abyssal>()
    private val guardians = mutableListOf<Fighter.Guardian>()
    private val waves = GotrWaveRow.all().sortedBy { it.power }
    private var clock = 0

    internal val barriers: List<Barrier> = GotrBarrierSiteRow.all().map(::Barrier)

    internal val guardianCount: Int
        get() = guardians.size

    internal val creatureCount: Int
        get() = creatures.size

    internal fun greatGuardian(): Npc? =
        npcs.findAll(RiftMap.GREAT_GUARDIAN).firstOrNull {
            it.id == "npc.gotr_great_guardian".asRSCM(RSCMType.NPC)
        }

    /** [onGreatGuardianHit] receives the damage of every blow that reaches the Great Guardian. */
    internal fun tick(onGreatGuardianHit: (Int) -> Unit) {
        clock++
        creatures.removeAll { !it.npc.isSlotAssigned }
        guardians.removeAll { !it.npc.isSlotAssigned }
        val great = greatGuardian() ?: return
        creatures.filter { it.isAlive }.forEach { act(it, great, onGreatGuardianHit) }
        guardians.filter { it.isAlive }.forEach(::act)
        if (clock % BARRIER_BAR_INTERVAL == 0) {
            barriers.mapNotNull { it.npc }.forEach { showHealth(it, BARRIER_BAR) }
        }
    }

    internal fun spawnWave(powerPercent: Int, players: Int) {
        val wave = waves.last { it.power <= powerPercent }
        repeat(random.of(wave.pyramids[0], wave.pyramids[1])) { spawn(Creature.PYRAMID) }
        repeat(random.of(wave.walkers[0], wave.walkers[1])) { spawn(Creature.WALKER) }
        repeat(leechCount(wave.leeches, players)) { spawn(Creature.LEECH) }
    }

    private fun spawn(creature: Creature) {
        val tile = CoordGrid(random.of(SPAWN_WEST, SPAWN_EAST), SPAWN_ROW)
        val npc = Npc(npcType(creature.npc), tile)
        npcs.add(npc, LIFETIME)
        creatures += Fighter.Abyssal(npc, creature)
    }

    private fun act(attacker: Fighter.Abyssal, great: Npc, onGreatGuardianHit: (Int) -> Unit) {
        val npc = attacker.npc
        val range = attacker.creature.range
        val foe = attacker.foe?.takeIf { it.isAlive && npc.canReach(it.npc, range) }
        val barrier = if (foe == null) nearestBarrier(npc) else null
        val target = foe?.npc ?: barrier?.npc ?: great
        if (!npc.canReach(target, range)) {
            npc.approach(target)
            return
        }
        npc.abortRoute()
        if (clock < attacker.nextAttack) return

        val damage = swing(attacker, target, attacker.creature.attack)
        val delay = if (attacker.creature == Creature.PYRAMID) shoot(npc, target) else 1
        foe?.let { it.npc.anim(it.defend) }
        worldQueues.add(delay) {
            when {
                foe != null -> hit(foe, npc, damage)
                barrier != null -> hit(barrier, npc, damage)
                else -> onGreatGuardianHit(damage)
            }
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
        worldQueues.add(if (guardian.ranged) 2 else 1) { hit(foe, npc, damage) }
    }

    private fun Npc.follow(guardian: Fighter.Guardian) {
        while (guardian.leg < guardian.route.size && coords == guardian.route[guardian.leg]) {
            guardian.leg++
        }
        if (routeDestination.isEmpty() && guardian.leg < guardian.route.size) {
            walk(guardian.route[guardian.leg])
        }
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

    /** Rolls the damage; `attack` is a percentage and the strength param the random extra. */
    private fun swing(attacker: Fighter, target: Npc, seq: String): Int {
        val npc = attacker.npc
        attacker.nextAttack = clock + npc.type.param(params.attackrate)
        npc.facePathingEntitySquare(target)
        npc.anim(seq)
        if (random.of(100) >= npc.attackLvl) return 0
        return npc.strengthLvl + random.of(0, npc.type.param(params.melee_strength))
    }

    private fun shoot(npc: Npc, target: Npc): Int {
        val travel = SpotanimType("spotanim.pyramid_waterstrike_travel".asRSCM(RSCMType.SPOTANIM))
        world.projAnim(npc, target, travel, "projanim.gotr_abyssal_pyramid")
        world.soundArea(npc.coords, "synth.gotr_abyssal_pyramid_magic_att_02", radius = 8)
        return 2
    }

    internal fun showDamage(damage: Int) {
        val mark =
            if (damage > 0) "hitmark.regular_damage_tint" else "hitmark.zero_damage_tint"
        val id = mark.asRSCM(RSCMType.HITMARK)
        greatGuardian()?.showHitmark(Hitmark.fromNoSource(id, id, id, damage, 0))
    }

    /** The Great Guardian strikes one of the creatures at its feet. */
    internal fun strikeBack() {
        val great = greatGuardian() ?: return
        val target = random.pickOrNull(creatures.filter { it.isAlive && it.npc.canReach(great, 1) })
        great.anim("seq.portal_guardian_siphon")
        if (target == null) return
        target.npc.spotanim("spotanim.hallowed_statue_lightning_strike")
        world.soundArea(target.npc.coords, "synth.hal_sep_lightning_trap_3", radius = 2)
        val damage = if (random.of(100) < great.attackLvl) great.strengthLvl else 0
        worldQueues.add(1) { hit(target, great, damage) }
    }

    private fun hit(target: Fighter, source: Npc, damage: Int) {
        val npc = target.npc
        if (!target.isAlive) return
        npc.takeHit(source, damage, CREATURE_BAR)
        if (npc.hitpoints > 0) return
        npc.abortRoute()
        worldQueues.add(1) {
            when (target) {
                is Fighter.Abyssal -> npc.dieAs(target.creature)
                is Fighter.Guardian -> npc.crumble()
            }
        }
    }

    private fun Npc.dieAs(creature: Creature) {
        if (!isSlotAssigned) return
        anim(creature.death)
        worldQueues.add(DEATH_TICKS) { remove(this) }
    }

    private fun Npc.crumble() {
        if (!isSlotAssigned) return
        anim("seq.rift_guardian_death")
        worldQueues.add(CRUMBLE_TICKS) {
            if (isSlotAssigned) {
                val angle = random.pick(LocAngle.entries)
                locs.add(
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
        if (npc.isSlotAssigned) npcs.del(npc, Int.MAX_VALUE)
    }

    private fun hit(barrier: Barrier, source: Npc?, damage: Int) {
        val npc = barrier.npc ?: return
        npc.takeHit(source, barrierDamage(damage, npc.defenceLvl), BARRIER_BAR)
        if (npc.hitpoints > 0) return
        clear(barrier)
        breakTile(barrier)
        onBarrierDestroyed()
    }

    internal var onBarrierDestroyed: () -> Unit = {}

    /** The surge runs along the barriers from east to west and never brings one down. */
    internal fun surge() {
        var strength = SURGE_DAMAGE
        for (npc in barriers.mapNotNull { it.npc }) {
            strength = min(strength, npc.hitpoints - 1)
            npc.takeHit(null, strength, BARRIER_BAR)
        }
    }

    private fun Npc.takeHit(source: Npc?, damage: Int, bar: String) {
        val dealt = min(damage, hitpoints)
        hitpoints -= dealt
        val mark =
            if (dealt > 0) "hitmark.regular_damage_tint" else "hitmark.zero_damage_tint"
        val id = mark.asRSCM(RSCMType.HITMARK)
        showHitmark(
            if (source != null) Hitmark.fromNpcSource(id, id, id, dealt, 0, source.slotId)
            else Hitmark.fromNoSource(id, id, id, dealt, 0)
        )
        showHealth(this, bar)
    }

    private fun showHealth(npc: Npc, bar: String) {
        val type = ServerCacheManager.getHealthBar(bar) ?: return
        val fill =
            if (npc.hitpoints <= 0) 0
            else (npc.hitpoints * type.segments / npc.baseHitpointsLvl).coerceAtLeast(1)
        npc.showHeadbar(Headbar.fromNoSource(type.id, type.id, fill, fill, 0, 0))
    }

    internal fun barrierAt(tile: CoordGrid): Barrier? = barriers.firstOrNull { it.site.tile == tile }

    /** Every new barrier starts out weak, whatever cell it was built with. */
    internal fun build(barrier: Barrier) {
        val weakest = RiftItems.cells.first()
        val npc = Npc(barrier.npcType(weakest), barrier.site.barrier)
        npcs.add(npc, LIFETIME)
        npc.hitpoints = NEW_BARRIER_HITPOINTS
        barrier.npc = npc
        setTier(barrier, weakest)
        showHealth(npc, BARRIER_BAR)
    }

    @OptIn(InternalApi::class)
    internal fun strengthen(barrier: Barrier) {
        val npc = barrier.npc ?: return
        val next = RiftItems.cells[barrier.cell!!.tier]
        val type = barrier.npcType(next)
        npc.transmog(type, Int.MAX_VALUE)
        npc.assignUid()
        npc.baseHitpointsLvl = type.hitpoints
        npc.defenceLvl = type.defence
        setTier(barrier, next)
        val healed =
            npc.heal((type.hitpoints / 2 - npc.hitpoints).coerceAtLeast(0), showHitsplat = true)
        if (healed == 0) showHealth(npc, BARRIER_BAR)
    }

    internal fun recharge(barrier: Barrier, cell: GotrCellRow) {
        val npc = barrier.npc ?: return
        npc.heal(cell.heal, showHitsplat = true)
    }

    internal fun breakTile(barrier: Barrier) {
        barrier.isTileBroken = true
        setTile(barrier, "loc.gotr_cell_tile_broken_repairable")
    }

    internal fun repairTile(barrier: Barrier) {
        barrier.isTileBroken = false
        setTile(barrier, INACTIVE_TILE)
    }

    private fun setTier(barrier: Barrier, cell: GotrCellRow) {
        barrier.cell = cell
        setTile(barrier, cell.tileGameval)
        val site = barrier.site
        val loc = if (site.large) cell.barrierLargeGameval else cell.barrierGameval
        val angle = LocAngle[site.barrierAngle]
        locs.add(site.barrier, loc, Int.MAX_VALUE, angle, barrier.shape)
    }

    private fun setTile(barrier: Barrier, tile: String) {
        val angle = LocAngle[barrier.site.tileAngle]
        locs.add(barrier.site.tile, tile, Int.MAX_VALUE, angle, LocShape.GroundDecor)
    }

    private fun clear(barrier: Barrier) {
        barrier.npc?.let(::remove)
        barrier.npc = null
        barrier.cell = null
        locs.findExact(barrier.site.barrier, barrier.shape)?.let { locs.del(it, Int.MAX_VALUE) }
    }

    private val Barrier.shape: LocShape
        get() = if (site.large) LocShape.CentrepieceStraight else LocShape.CentrepieceDiagonal

    private fun Barrier.npcType(cell: GotrCellRow): NpcServerType =
        if (site.large) cell.barrierNpcLarge else cell.barrierNpc

    internal fun assemble(cell: GotrCellRow, catalytic: Boolean) {
        val type = if (catalytic) cell.catalyticGuardian else cell.elementalGuardian
        val npc = Npc(type, if (catalytic) CATALYTIC_PILE else ELEMENTAL_PILE)
        npcs.add(npc, LIFETIME)
        npc.anim("seq.rift_guardian_spawn")
        val defend =
            if (catalytic) "seq.rift_guardian_defend_ranged" else "seq.rift_guardian_defend_melee"
        val route = if (catalytic) CATALYTIC_ROUTE else ELEMENTAL_ROUTE
        val guardian = Fighter.Guardian(npc, ranged = catalytic, defend, route)
        guardian.nextAttack = clock + SPAWN_TICKS
        npc.delay(SPAWN_TICKS)
        guardians += guardian
    }

    /** Ends the fight: barriers go at once, everything that walks falls as if it was killed. */
    internal fun end() {
        for (barrier in barriers) {
            clear(barrier)
            barrier.isTileBroken = false
            setTile(barrier, INACTIVE_TILE)
        }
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

    private fun nearestBarrier(npc: Npc): Barrier? =
        barriers
            .filter { barrier -> barrier.npc?.let { npc.distanceTo(it) <= SIGHT } == true }
            .minByOrNull { npc.distanceTo(it.npc!!) }

    /** Range 1 excludes diagonals. */
    private fun Npc.canReach(target: Npc, range: Int): Boolean {
        val dx = gap(x, size, target.x, target.size)
        val dz = gap(z, size, target.z, target.size)
        return if (range == 1) dx + dz <= 1 else maxOf(dx, dz) <= range
    }

    private fun gap(from: Int, fromSize: Int, to: Int, toSize: Int): Int =
        maxOf(to - (from + fromSize - 1), from - (to + toSize - 1), 0)

    private fun npcType(npc: String): NpcServerType =
        checkNotNull(ServerCacheManager.getNpc(npc)) { "Missing npc type: $npc" }

    internal companion object {
        const val MAX_GUARDIANS = 10
        const val INACTIVE_TILE = "loc.gotr_cell_tile_inactive"

        val ELEMENTAL_PILE = CoordGrid(3618, 9490)
        val CATALYTIC_PILE = CoordGrid(3611, 9490)

        private const val CREATURE_BAR = "headbar.health_30"
        private const val BARRIER_BAR = "headbar.health_50"
        private const val BARRIER_BAR_INTERVAL = 5
        private const val NEW_BARRIER_HITPOINTS = 20
        private const val SURGE_DAMAGE = 50

        private const val SPAWN_ROW = 9524
        private const val SPAWN_WEST = 3613
        private const val SPAWN_EAST = 3617
        private const val LIFETIME = 6000

        private const val SIGHT = 5
        private const val SIGHT_AT_POST = 10
        private const val GUARDIAN_RANGE = 5

        private const val SPAWN_TICKS = 4
        private const val DEATH_TICKS = 2
        private const val CRUMBLE_TICKS = 4
        private const val REMAINS_TICKS = 28

        private const val FULL_CROWD = 400
        private const val CROWD_OFFSET = 264

        private val CATALYTIC_ROUTE =
            listOf(
                CoordGrid(3610, 9490),
                CoordGrid(3609, 9491),
                CoordGrid(3608, 9491),
                CoordGrid(3604, 9495),
                CoordGrid(3604, 9497),
                CoordGrid(3603, 9498),
                CoordGrid(3603, 9507),
                CoordGrid(3602, 9508),
                CoordGrid(3609, 9515),
            )

        private val ELEMENTAL_ROUTE =
            listOf(
                CoordGrid(3621, 9490),
                CoordGrid(3626, 9495),
                CoordGrid(3626, 9497),
                CoordGrid(3627, 9498),
                CoordGrid(3627, 9506),
                CoordGrid(3628, 9507),
                CoordGrid(3628, 9509),
                CoordGrid(3623, 9514),
                CoordGrid(3621, 9515),
            )

        /** UNVERIFIED for fewer than 53 players: the smallest crowd that was recorded. */
        fun leechCount(full: Int, players: Int): Int =
            full * min(FULL_CROWD, players + CROWD_OFFSET) / FULL_CROWD

        /** A barrier's defence is the share of the damage that it stops. */
        fun barrierDamage(damage: Int, defence: Int): Int = (damage * (100 - defence) + 99) / 100
    }
}
